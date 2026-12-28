package ly.anoma.hex.floating

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import ly.anoma.hex.BuildConfig
import ly.anoma.hex.MainActivity
import ly.anoma.hex.R
import ly.anoma.hex.label
import ly.anoma.hex.speech.DictationLanguage
import ly.anoma.hex.speech.ON_PHONE
import ly.anoma.hex.speech.RemoteDevices
import ly.anoma.hex.speech.RemoteLink
import ly.anoma.hex.speech.RemoteProblem
import ly.anoma.hex.speech.RemoteStatus
import ly.anoma.hex.speech.SpeechPreferences
import ly.anoma.hex.speech.phoneModelChoices
import ly.anoma.hex.speech.phoneModelName
import ly.anoma.hex.speech.pickPhoneModel
import ly.anoma.hex.speech.Style
import ly.anoma.hex.speech.keyboardLanguage
import ly.anoma.hex.useInter
import kotlin.math.roundToInt

/** The Hex menu for the floating controls, drawn over whatever keyboard is up, which stays up: the dictation language,
 * where it is transcribed and whether the PC answers, the PC's model for the language, and the style. The same choices
 * as the Hex keyboard's menu, saved in the same places. */
internal class FloatingMenu(context: Context, private val close: () -> Unit) : LinearLayout(context) {
    private enum class Page { Home, Language, Where, PcModel, PhoneModel, Style }

    private val prefs = SpeechPreferences(context)
    private val remote = RemoteDevices(context)
    private var page = Page.Home
    private val title = text("", 14f, 500, R.color.quiet)
    private val body = LinearLayout(context).apply { orientation = VERTICAL }
    private val answered = { if (isAttachedToWindow) show(page) }

    init {
        orientation = VERTICAL
        setBackgroundColor(context.getColor(R.color.keyboard))
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(8), dp(4))
            addView(title, LayoutParams(0, -2, 1f))
            addView(text(s(R.string.keyboard_menu_done), 15f, 600, R.color.ink).apply {
                setPadding(dp(12), dp(8), dp(12), dp(8)); isFocusable = true; setOnClickListener { back(all = true) }
            })
        }
        addView(header, LayoutParams(-1, -2))
        addView(ScrollView(context).apply { isFillViewport = true; addView(body) }, LayoutParams(-1, 0, 1f))
        show(Page.Home)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); RemoteLink.listen(answered); RemoteLink.touch(context) }
    override fun onDetachedFromWindow() { RemoteLink.forget(answered); super.onDetachedFromWindow() }

    /** Back a page, or out of the menu from its first page or with [all]. */
    fun back(all: Boolean = false) {
        if (all || page == Page.Home) close()
        else show(Page.Home)
    }

    private val linked get() = BuildConfig.REMOTE_DICTATION && remote.enabled && remote.hasDevices
    private val chosen get() = s(R.string.keyboard_menu_chosen)
    private fun more(value: String) = context.getString(R.string.keyboard_menu_more_value, value)
    private fun languageName(language: DictationLanguage?) =
        language?.label ?: (s(R.string.keyboard_menu_automatic) + " · " + prefs.automaticLanguage.label)
    /** Follow keyboard with the language it dictates in now: the keyboard's, or the last one picked when it can't be read. */
    private fun followName() = s(R.string.floating_follow_keyboard) + " · " + (keyboardLanguage(context) ?: prefs.followFallback).label

    private fun show(next: Page) {
        page = next
        title.text = when (next) {
            Page.Home -> s(R.string.keyboard_menu)
            Page.Language -> s(R.string.keyboard_menu_language)
            Page.Where -> s(R.string.remote_menu_where)
            Page.PcModel -> context.getString(R.string.remote_model_for, prefs.spoken.label)
            Page.PhoneModel -> s(R.string.phone_model)
            Page.Style -> s(R.string.keyboard_menu_style)
        }
        body.removeAllViews()
        val status = if (linked && !remote.phoneOnly) RemoteLink.status else null
        when (next) {
            Page.Home -> {
                row(s(R.string.keyboard_menu_language), more(if (prefs.followKeyboard) followName() else languageName(prefs.language))) {
                    show(Page.Language)
                }
                if (BuildConfig.REMOTE_DICTATION) {
                    val where = when {
                        !linked -> s(R.string.remote_menu_unlinked)
                        remote.phoneOnly -> more(s(R.string.remote_menu_phone))
                        else -> more(s(when (status) {
                            is RemoteStatus.Online -> R.string.remote_menu_connected
                            is RemoteStatus.Offline -> R.string.remote_menu_offline
                            null -> if (RemoteLink.checking) R.string.remote_menu_checking else R.string.remote_menu_offline
                        }))
                    }
                    row(s(R.string.remote_menu_where), where) {
                        if (linked) show(Page.Where)
                        else {
                            close()
                            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    // The PC model for the dictation language, on its own row under the language it names.
                    if (status is RemoteStatus.Online && status.switchable) {
                        val picked = remote.model(prefs.spoken.code)
                        val model = if (picked == ON_PHONE) s(R.string.remote_where_phone)
                            else status.models.firstOrNull { it.id == picked }?.name ?: s(R.string.remote_model_pc_choice)
                        row(context.getString(R.string.remote_model_for, prefs.spoken.label), more(model)) { show(Page.PcModel) }
                    }
                    // Dictation stays on this phone: the model it uses, and the page that picks another.
                    if (!linked || remote.phoneOnly || remote.model(prefs.spoken.code) == ON_PHONE)
                        row(s(R.string.phone_model), more(phoneModelName(context, prefs))) { show(Page.PhoneModel) }
                }
                row(s(R.string.keyboard_menu_style), more(s(prefs.style.label))) { show(Page.Style) }
            }
            Page.Language -> {
                val follow = prefs.followKeyboard
                row(languageName(null), if (!follow && prefs.language == null) chosen else "") { prefs.language = null; show(Page.Home) }
                // The keyboard's language at each dictation, and the PC model picked for that language.
                row(followName(), if (follow) chosen else "") { prefs.followKeyboard = true; show(Page.Home) }
                if (follow && keyboardLanguage(context) == null) {
                    note(context.getString(R.string.floating_follow_unread, prefs.followFallback.label))
                }
                DictationLanguage.entries.forEach { value ->
                    row(languageName(value), if (prefs.language == value) chosen else "") { prefs.language = value; show(Page.Home) }
                }
            }
            Page.Style -> Style.entries.forEach { value ->
                row(s(value.label), if (prefs.style == value) chosen else "") { prefs.style = value; show(Page.Home) }
            }
            Page.Where -> {
                val name = when (status) {
                    is RemoteStatus.Online -> status.device
                    is RemoteStatus.Offline -> status.device
                    null -> s(R.string.remote_menu_pc)
                }
                row(name, if (!remote.phoneOnly) chosen else "") { remote.phoneOnly = false; RemoteLink.touch(context, force = true); show(next) }
                if (!remote.phoneOnly) note(statusLine(status))
                row(s(R.string.remote_where_phone), if (remote.phoneOnly) chosen else "") { remote.phoneOnly = true; show(next) }
                if (!remote.phoneOnly && status is RemoteStatus.Online && !status.switchable) note(s(R.string.remote_model_update))
                row(s(R.string.remote_check_again), "") { RemoteLink.touch(context, force = true); show(next) }
            }
            Page.PhoneModel -> phoneModelChoices(context, prefs, chosen).forEach { (model, mark) ->
                row(model?.title ?: s(R.string.keyboard_menu_automatic), mark) { pickPhoneModel(context, prefs, model); show(Page.Home) }
            }
            Page.PcModel -> {
                val language = prefs.spoken
                val models = (status as? RemoteStatus.Online)?.models.orEmpty().filter { language.code in it.languages }
                val picked = remote.model(language.code)
                row(s(R.string.remote_model_pc_choice), if (picked != ON_PHONE && models.none { it.id == picked }) chosen else "") {
                    remote.setModel(language.code, null); show(Page.Home)
                }
                models.forEach { model ->
                    row(model.name, if (picked == model.id) chosen else "") { remote.setModel(language.code, model.id); show(Page.Home) }
                }
                row(s(R.string.remote_where_phone), if (picked == ON_PHONE) chosen else "") {
                    remote.setModel(language.code, ON_PHONE); show(Page.Home)
                }
                if (models.isEmpty()) note(context.getString(R.string.remote_model_none, language.label))
            }
        }
    }

    private fun statusLine(status: RemoteStatus?) = when (status) {
        null -> s(if (RemoteLink.checking) R.string.remote_status_checking else R.string.remote_status_unreachable)
        is RemoteStatus.Online -> status.modelName?.let { context.getString(R.string.remote_status_model, it) }
            ?: s(R.string.remote_status_connected)
        is RemoteStatus.Offline -> s(when (status.problem) {
            RemoteProblem.NoTailscale -> R.string.remote_status_tailscale
            RemoteProblem.Unreachable -> R.string.remote_status_unreachable
            RemoteProblem.Unpaired -> R.string.remote_status_unpaired
            RemoteProblem.NoModel, RemoteProblem.Failed -> R.string.remote_status_failed
        })
    }

    private fun note(value: String) {
        body.addView(text(value, 13f, 450, R.color.quiet).apply { setPadding(dp(16), 0, dp(16), dp(10)) })
    }

    private fun row(label: String, value: String, click: () -> Unit) {
        val line = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(4), dp(16), dp(4))
            minimumHeight = dp(46); isFocusable = true
            contentDescription = if (value.isEmpty()) label else label + ", " + value.trimEnd(' ', '›')
            setOnClickListener { click() }
        }
        line.addView(text(label, 15f, 500, R.color.ink).apply { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO },
            LayoutParams(0, -2, 1f))
        line.addView(text(value, 14f, 450, R.color.quiet).apply { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO })
        body.addView(line)
    }

    private fun text(value: String, size: Float, weight: Int, color: Int) = TextView(context).apply {
        text = value; setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); useInter(weight); includeFontPadding = false
        setTextColor(context.getColor(color))
    }

    private fun s(id: Int) = context.getString(id)
    private fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()
}
