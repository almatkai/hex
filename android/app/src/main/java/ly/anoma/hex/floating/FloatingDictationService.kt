package ly.anoma.hex.floating

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import ly.anoma.hex.R
import ly.anoma.hex.keyboard.speechNote
import ly.anoma.hex.speech.DictationPlace
import ly.anoma.hex.speech.LocalSpeech
import ly.anoma.hex.speech.MIC_MUTED_NOTE
import ly.anoma.hex.speech.MIC_UNAVAILABLE_NOTE
import ly.anoma.hex.speech.MicCapture
import ly.anoma.hex.speech.SeenKeyboard
import ly.anoma.hex.speech.SpeechPhase
import ly.anoma.hex.speech.SpeechPreferences
import kotlin.math.roundToInt

class FloatingDictationService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(WindowManager::class.java) }
    private val prefs by lazy { getSharedPreferences(PREFERENCES, MODE_PRIVATE) }
    private val speech by lazy { SpeechPreferences(this) }
    private var panel: FloatingPanel? = null
    /** The tab while it sinks out of sight, taken away once it is gone unless the keyboard comes back first. */
    private var leaving: FloatingPanel? = null
    private var menu: FloatingMenu? = null
    private var session: Session? = null
    private var uncopied: String? = null
    private var nextSession = 0
    /** Where the keyboard is on screen, while one is up. */
    private val keyboard = Rect()
    /** Recording from the service failed since it connected, so dictations go through the activity. */
    private var directBlocked = false
    private val refreshWindow = Runnable { refresh() }
    private val forgetTranscript = Runnable { uncopied = null; refresh() }
    private val preferences = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    private class Session(val id: Int, val target: AccessibilityNodeInfo) {
        var activity: FloatingMicActivity? = null
        var capture: MicCapture? = null
    }

    override fun onServiceConnected() {
        current = this
        prefs.registerOnSharedPreferenceChangeListener(preferences)
        refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!main.hasCallbacks(refreshWindow)) main.post(refreshWindow)
    }

    override fun onInterrupt() = end()

    override fun onDestroy() {
        if (current === this) current = null
        prefs.unregisterOnSharedPreferenceChangeListener(preferences)
        main.removeCallbacksAndMessages(null)
        end()
        hide(animate = false)
        super.onDestroy()
    }

    private fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()

    private fun allowed() = prefs.getBoolean(ENABLED, false) && Settings.canDrawOverlays(this)

    private fun editor(): AccessibilityNodeInfo? {
        val target = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
            ?.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        return target.takeIf { it.isEditable && it.isFocused && !it.isPassword && !isPasswordType(it.inputType) }
    }

    private fun refresh() {
        if (!allowed()) {
            if (session != null) end()
            uncopied = null
            hide()
            return
        }
        val active = session
        if (active != null) {
            // Starting the microphone hides the keyboard on many phones (OnePlus among them), so while
            // recording the panel stays put and only leaving the text field's app ends the session.
            if (!stillThere(active.target)) end()
            return
        }
        val ime = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        val bounds = Rect()
        ime?.getBoundsInScreen(bounds)
        val target = if (bounds.isEmpty) null else editor()
        if (target == null) { hide(); return }
        keyboard.set(bounds)
        if (panel == null) show()
        menu?.let { placeMenu(it) }
        panel?.idle(uncopied != null, menu != null)
    }

    /** The text field's app still has a window on screen and the field itself still exists. */
    private fun stillThere(target: AccessibilityNodeInfo): Boolean {
        val app = target.packageName ?: return false
        return target.refresh() && windows.any { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName == app }
    }

    /** An overlay over the whole screen, system bars included, with no inset of its own. */
    private fun overlay(width: Int, height: Int) = WindowManager.LayoutParams(width, height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT).apply {
        fitInsetsTypes = 0
        title = getString(R.string.floating_title)
    }

    /** The tab rises out of the screen's bottom edge, centred between the keyboard's own ⌄ and ⌨ unless it was
     * slid elsewhere along the edge. */
    private fun show() {
        leaving?.let { view ->
            // Still sinking: it comes straight back up from where it is.
            leaving = null
            panel = view
            view.slideIn()
            return
        }
        val view = FloatingPanel(this, ::start, { end() }, { session?.capture?.finish() }, ::copy, ::toggleMenu,
            ::slide, { prefs.edit().putInt(OFFSET, (panel?.layoutParams as? WindowManager.LayoutParams)?.x ?: 0).apply() })
        val layout = overlay(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = prefs.getInt(OFFSET, 0)
        }
        // Recording widens the tab; it stays whole on screen however far to the side it was moved.
        view.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) slide(0)
        }
        runCatching { manager.addView(view, layout) }.onSuccess { panel = view; view.slideIn() }
        // Hex Remote: the button is on screen, so the PC is asked now and the next dictation finds it at once.
        ly.anoma.hex.speech.RemoteLink.touch(this)
    }

    /** Moves the tab [by] pixels along the bottom edge, never past either side of the screen. */
    private fun slide(by: Int) {
        val view = panel ?: return
        val layout = view.layoutParams as? WindowManager.LayoutParams ?: return
        val room = maxOf(0, (manager.currentWindowMetrics.bounds.width() - view.width) / 2)
        val x = (layout.x + by).coerceIn(-room, room)
        if (x == layout.x) return
        layout.x = x
        runCatching { manager.updateViewLayout(view, layout) }
    }

    private fun toggleMenu() =if (menu != null) closeMenu() else openMenu()

    /** Follow keyboard: reads the language off the keys of a keyboard that doesn't tell Android (Yandex's "mul"), while
     * it is still up, for the dictation or menu about to start. Only with Follow keyboard chosen. */
    private fun readKeyboard() {
        if (!speech.followKeyboard) return
        val ime = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } ?: return
        val language = runCatching { KeyboardLabel.read(ime) }.getOrNull()
        SeenKeyboard.remember(Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD), language)
    }

    /** The Hex menu over the keyboard's keys, above the tab; the keyboard stays up under it. */
    private fun openMenu() {
        if (session != null || keyboard.isEmpty) return
        readKeyboard()
        val view = FloatingMenu(this) { closeMenu() }
        val layout = overlay(WindowManager.LayoutParams.MATCH_PARENT, 1).apply { gravity = Gravity.TOP or Gravity.LEFT }
        runCatching { manager.addView(view, layout) }.onSuccess { menu = view; placeMenu(view) }
        panel?.idle(uncopied != null, menu != null)
    }

    private fun placeMenu(view: FloatingMenu) {
        val layout = view.layoutParams as? WindowManager.LayoutParams ?: return
        val tab = panel?.height?.takeIf { it > 0 } ?: dp(34)
        val height = maxOf(dp(120), keyboard.bottom - keyboard.top - tab)
        if (layout.y == keyboard.top && layout.height == height) return
        layout.y = keyboard.top
        layout.height = height
        runCatching { manager.updateViewLayout(view, layout) }
    }

    private fun closeMenu() {
        menu?.let { runCatching { manager.removeViewImmediate(it) } }
        menu = null
        panel?.idle(uncopied != null, false)
    }

    /** Sinks the tab into the bottom edge and then takes it away; [animate] false takes it at once. */
    private fun hide(animate: Boolean = true) {
        closeMenu()
        val view = panel
        panel = null
        if (!animate) {
            leaving?.let { runCatching { manager.removeViewImmediate(it) } }
            leaving = null
        }
        if (view == null) return
        if (!animate) { runCatching { manager.removeViewImmediate(view) }; return }
        leaving = view
        view.slideOut {
            if (leaving === view) {
                leaving = null
                runCatching { manager.removeViewImmediate(view) }
            }
        }
    }

    private fun start() {
        if (!allowed() || session != null) return
        val node = editor() ?: return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            notify(R.string.floating_mic_required)
            return
        }
        uncopied = null
        closeMenu()
        readKeyboard()
        val request = Session(++nextSession, node)
        session = request
        panel?.recording(SpeechPhase.Opening)
        // Recording from the service itself opens no window, so the text field keeps its focus and its keyboard.
        if (!directBlocked && !prefs.getBoolean(DIRECT_BLOCKED, false)) listen(request, direct = true)
        else openMicrophone(request)
    }

    /** The older way to the microphone, for a phone that gives an accessibility service only silence: an invisible
     * activity keeps Hex in front while it records. Opening it takes the field's focus, so its keyboard hides. */
    private fun openMicrophone(request: Session) {
        try {
            startActivity(Intent(this, FloatingMicActivity::class.java).putExtra("session", request.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            main.postDelayed({
                if (session === request && request.capture == null) { end(); notify(R.string.floating_start_failed) }
            }, 3500)
        } catch (_: RuntimeException) {
            end()
            notify(R.string.floating_start_failed)
        }
    }

    internal fun microphoneVisible(activity: FloatingMicActivity, id: Int) {
        val request = session
        if (request == null || request.id != id || !allowed() || !stillThere(request.target)) {
            activity.finish()
            return
        }
        if (request.capture != null) return
        request.activity = activity
        listen(request, direct = false)
    }

    /** Records and transcribes [request]. [direct]: from this service, with no activity in front; when the phone
     * hands it silence or no microphone at all, the same dictation starts over through the activity, and later ones
     * go there straight away. */
    private fun listen(request: Session, direct: Boolean) {
        var mine: MicCapture? = null
        val capture = MicCapture(this, LocalSpeech(this), DictationPlace.Floating, update = { phase, note ->
            if (session === request && request.capture === mine) {
                when {
                    phase != SpeechPhase.Idle -> panel?.recording(phase)
                    direct && (note == MIC_MUTED_NOTE || note == MIC_UNAVAILABLE_NOTE) -> {
                        directBlocked = true
                        // Silence is the phone's rule and stays; a microphone that wouldn't open may only be busy.
                        if (note == MIC_MUTED_NOTE) prefs.edit().putBoolean(DIRECT_BLOCKED, true).apply()
                        request.capture = null
                        mine?.close()
                        panel?.recording(SpeechPhase.Opening)
                        openMicrophone(request)
                    }
                    else -> {
                        end()
                        speechNote(note)?.let { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
                    }
                }
            }
        }, meter = { panel?.level(it) }, insert = { text, _, _, _ ->
            if (session === request && !insert(request.target, text)) {
                uncopied = text
                main.removeCallbacks(forgetTranscript)
                main.postDelayed(forgetTranscript, 60_000)
            }
        }, source = if (direct) MediaRecorder.AudioSource.VOICE_RECOGNITION else MediaRecorder.AudioSource.MIC)
        mine = capture
        request.capture = capture
        capture.start(speech.options(null))
    }

    internal fun microphoneClosed(activity: FloatingMicActivity, id: Int) {
        val request = session ?: return
        if (request.id == id && (request.activity == null || request.activity === activity)) end()
    }

    private fun end() {
        val request = session
        session = null
        request?.capture?.close()
        request?.activity?.finish()
        refresh()
    }

    private fun insert(original: AccessibilityNodeInfo, text: String): Boolean {
        // With the keyboard hidden by the microphone, the field may no longer report input focus.
        val target = editor()?.takeIf { it == original }
            ?: original.takeIf { it.refresh() && it.isEditable && !it.isPassword } ?: return false
        if (Build.VERSION.SDK_INT >= 33) {
            val input = inputMethod
            val connection = input?.currentInputConnection
            if (connection != null && input.currentInputEditorInfo?.packageName == target.packageName) {
                connection.commitText(text, 1, null)
                return true
            }
        }
        if (!target.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT)) return false
        val currentText = target.text?.toString().orEmpty()
        if (currentText.length > 100_000) return false
        val start = if (currentText.isEmpty()) 0 else target.textSelectionStart
        val end = if (currentText.isEmpty()) 0 else target.textSelectionEnd
        if (start !in 0..currentText.length || end !in 0..currentText.length) return false
        val first = minOf(start, end)
        val last = maxOf(start, end)
        if (!target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, currentText.replaceRange(first, last, text))
        })) return false
        target.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, first + text.length)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, first + text.length)
        })
        return true
    }

    private fun copy() {
        val text = uncopied ?: return
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        uncopied = null
        refresh()
    }

    private fun notify(resource: Int) = Toast.makeText(this, resource, Toast.LENGTH_SHORT).show()

    companion object {
        internal const val PREFERENCES = "floating-dictation"
        internal const val ENABLED = "enabled"
        /** This phone gave the service only silence, so it records through the activity. */
        private const val DIRECT_BLOCKED = "direct-mic-blocked"
        /** How far, in pixels, the tab was slid from the middle of the bottom edge; negative is to the left. */
        private const val OFFSET = "tab-offset"
        internal var current: FloatingDictationService? = null
            private set
    }
}

private fun isPasswordType(input: Int): Boolean {
    val variation = input and InputType.TYPE_MASK_VARIATION
    return when (input and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}
