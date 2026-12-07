package ly.anoma.hex.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import ly.anoma.hex.R
import ly.anoma.hex.keyboard.DotScopeView
import ly.anoma.hex.keyboard.KeyboardMetrics
import ly.anoma.hex.speech.SpeechPhase
import ly.anoma.hex.useInter
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The floating dictation controls, drawn like the Hex keyboard's recording bar: the Hex key while idle, then
 * ✕, the dot waveform in its well and ✓ (a spinner while transcribing) in one solid bar. */
internal class FloatingPanel(
    context: Context,
    start: () -> Unit,
    cancel: () -> Unit,
    finish: () -> Unit,
    copy: () -> Unit,
    /** The finger's travel since it went down, and whether it has just lifted. */
    private val drag: (dx: Int, dy: Int, done: Boolean) -> Unit,
) : LinearLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private val ink = context.getColor(R.color.ink)
    private val pill = px(KeyboardMetrics.PILL)

    private val startKey = FrameLayout(context).apply {
        background = bar(dp(26).toFloat())
        elevation = dp(6).toFloat()
        contentDescription = context.getString(R.string.floating_start)
        isFocusable = true
        addView(View(context).apply { isDuplicateParentStateEnabled = true; background = round(R.color.key) },
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
        addView(icon(R.drawable.hex_mark), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        setOnClickListener { start() }
    }
    private val copyKey = TextView(context).apply {
        useInter(500)
        text = context.getString(R.string.floating_copy)
        textSize = 14f
        setTextColor(ink)
        gravity = Gravity.CENTER
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(18), 0, dp(18), 0)
        background = bar(dp(26).toFloat())
        elevation = dp(6).toFloat()
        isFocusable = true
        setOnClickListener { copy() }
    }
    private val scope = DotScopeView(context)
    private val check = icon(R.drawable.ic_check)
    private val spinner = ProgressBar(context, null, 0, android.R.style.Widget_Material_ProgressBar_Small).apply {
        indeterminateTintList = ColorStateList.valueOf(ink)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }
    private val doneKey = FrameLayout(context).apply {
        contentDescription = context.getString(R.string.floating_finish)
        isFocusable = true
        addView(View(context).apply { isDuplicateParentStateEnabled = true; background = round(R.color.key) },
            FrameLayout.LayoutParams(pill, pill, Gravity.CENTER))
        addView(check, FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
        addView(spinner, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        setOnClickListener { finish() }
    }
    private val cancelKey = FrameLayout(context).apply {
        contentDescription = context.getString(R.string.floating_cancel)
        isFocusable = true
        addView(View(context).apply { isDuplicateParentStateEnabled = true; background = round(R.color.modifier) },
            FrameLayout.LayoutParams(pill, pill, Gravity.CENTER))
        addView(icon(R.drawable.ic_cancel), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
        setOnClickListener { cancel() }
    }
    private val recording = LinearLayout(context).apply {
        orientation = HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(7), dp(7), dp(7), dp(7))
        background = bar((pill + dp(14)) / 2f)
        elevation = dp(6).toFloat()
        val well = FrameLayout(context).apply {
            background = GradientDrawable().apply { setColor(context.getColor(R.color.sheet)); cornerRadius = pill / 2f }
            clipToOutline = true
            setPadding(dp(12), 0, dp(12), 0)
            addView(scope, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        addView(cancelKey, LayoutParams(pill, pill))
        addView(well, LayoutParams(dp(150), pill).apply { marginStart = dp(8); marginEnd = dp(8) })
        addView(doneKey, LayoutParams(pill, pill))
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
        // Room for the shadows.
        setPadding(dp(6), dp(6), dp(6), dp(10))
        addView(startKey, LayoutParams(dp(52), dp(52)))
        addView(copyKey, LayoutParams(LayoutParams.WRAP_CONTENT, dp(52)))
        addView(recording, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        scope.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        idle(false)
    }

    fun idle(copyAvailable: Boolean) {
        recording.visibility = GONE
        scope.clear()
        startKey.visibility = if (copyAvailable) GONE else VISIBLE
        copyKey.visibility = if (copyAvailable) VISIBLE else GONE
    }

    fun recording(phase: SpeechPhase) {
        val processing = phase == SpeechPhase.Transcribing
        startKey.visibility = GONE
        copyKey.visibility = GONE
        recording.visibility = VISIBLE
        doneKey.isEnabled = !processing
        check.visibility = if (processing) GONE else VISIBLE
        spinner.visibility = if (processing) VISIBLE else GONE
        scope.contentDescription = context.getString(if (processing) R.string.floating_transcribing else R.string.floating_listening)
        if (processing) scope.clear()
    }

    fun level(value: Float) = scope.push(value)

    // A tap still reaches the keys; once the finger travels past the touch slop the panel takes the
    // gesture (the key gets a cancel) and follows the finger.
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return true
    }

    private fun track(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (!dragging && hypot(dx, dy) > slop) dragging = true
                if (dragging) drag(dx.roundToInt(), dy.roundToInt(), false)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) drag((event.rawX - downX).roundToInt(), (event.rawY - downY).roundToInt(), true)
                dragging = false
            }
        }
    }

    private fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()
    private fun px(value: Float) = (resources.displayMetrics.density * value).roundToInt()

    private fun icon(res: Int) = ImageView(context).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(ink) }

    /** The keyboard's own background, solid, with a hairline so it stands apart from a dark app. */
    private fun bar(radius: Float) = GradientDrawable().apply {
        setColor(context.getColor(R.color.keyboard))
        setStroke(dp(1), context.getColor(R.color.modifier))
        cornerRadius = radius
    }

    private fun round(fill: Int) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(context.getColor(R.color.pressed)) })
        addState(intArrayOf(), GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(context.getColor(fill)) })
    }
}
