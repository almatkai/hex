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
import ly.anoma.hex.speech.MicCapture
import ly.anoma.hex.speech.SpeechPhase
import ly.anoma.hex.speech.SpeechPreferences
import kotlin.math.roundToInt

class FloatingDictationService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(WindowManager::class.java) }
    private val prefs by lazy { getSharedPreferences(PREFERENCES, MODE_PRIVATE) }
    private val speech by lazy { SpeechPreferences(this) }
    private var panel: FloatingPanel? = null
    private var position: WindowManager.LayoutParams? = null
    private var session: Session? = null
    private var uncopied: String? = null
    private var nextSession = 0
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
        hide()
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
        val ime = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        val bounds = Rect()
        ime?.getBoundsInScreen(bounds)
        val target = if (bounds.isEmpty) null else editor()
        if (active != null && target != active.target) { end(); return }
        if (target == null) { hide(); return }
        if (panel == null && !bounds.isEmpty) show(bounds)
        val layout = position
        val view = panel
        if (view != null && layout != null) {
            if (!bounds.isEmpty) {
                val top = (bounds.top - dp(76)).coerceAtLeast(dp(12))
                if (layout.y != top) {
                    layout.y = top
                    runCatching { manager.updateViewLayout(view, layout) }.onFailure { hide() }
                }
            }
            if (active == null) view.idle(uncopied != null)
        }
    }

    private fun show(ime: Rect) {
        val view = FloatingPanel(this, ::start, { end() }, { session?.capture?.finish() }, ::copy)
        val layout = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = dp(16)
            y = (ime.top - dp(76)).coerceAtLeast(dp(12))
            title = getString(R.string.floating_title)
        }
        runCatching { manager.addView(view, layout) }.onSuccess { panel = view; position = layout }
    }

    private fun hide() {
        panel?.let { runCatching { manager.removeViewImmediate(it) } }
        panel = null
        position = null
    }

    private fun start() {
        if (!allowed() || session != null) return
        val node = editor() ?: return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            notify(R.string.floating_mic_required)
            return
        }
        uncopied = null
        val request = Session(++nextSession, node)
        session = request
        panel?.recording(SpeechPhase.Opening)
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
        if (request == null || request.id != id || !allowed() || editor() != request.target) {
            activity.finish()
            return
        }
        if (request.capture != null) return
        request.activity = activity
        val capture = MicCapture(this, LocalSpeech(this), DictationPlace.Floating, update = { phase, note ->
            if (session === request) {
                if (phase == SpeechPhase.Idle) {
                    end()
                    speechNote(note)?.let { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
                } else panel?.recording(phase)
            }
        }, meter = { panel?.level(it) }, insert = { text, _, _, _ ->
            if (session === request && !insert(request.target, text)) {
                uncopied = text
                main.removeCallbacks(forgetTranscript)
                main.postDelayed(forgetTranscript, 60_000)
            }
        })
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
        val target = editor()?.takeIf { it == original } ?: return false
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
