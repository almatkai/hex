package ly.anoma.hex.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import ly.anoma.hex.R
import ly.anoma.hex.keyboard.DotScopeView
import ly.anoma.hex.speech.SpeechPhase
import ly.anoma.hex.useInter
import kotlin.math.abs
import kotlin.math.roundToInt

/** The floating dictation controls: a tab that grows out of the screen's bottom edge, between the keyboard's own
 * ⌄ and ⌨, with soft shoulders that flow into the edge. Idle it holds the microphone and the Hex menu; while
 * recording it stretches into ✕, the dot waveform and ✓ (a spinner while transcribing); with the menu open, ✕. */
internal class FloatingPanel(
    context: Context,
    start: () -> Unit,
    cancel: () -> Unit,
    finish: () -> Unit,
    copy: () -> Unit,
    menu: () -> Unit,
    /** The finger moved the tab this many pixels sideways along the bottom edge. */
    private val dragged: (Int) -> Unit,
    /** The finger let go of the tab after moving it. */
    private val dropped: () -> Unit,
) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var dragging = false
    private val ink = context.getColor(R.color.ink)
    private val shoulder = dp(14).toFloat()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.keyboard) }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.modifier); style = Paint.Style.STROKE; strokeWidth = dp(1).toFloat()
    }
    private val outline = Path()
    private val area = Path()

    private val micKey = key(R.drawable.ic_mic, R.string.floating_start, start)
    private val menuKey = key(R.drawable.ic_menu, R.string.floating_menu, menu)
    private val closeKey = key(R.drawable.ic_cancel, R.string.floating_menu_close, menu)
    private val divider = View(context).apply { setBackgroundColor(context.getColor(R.color.modifier)) }
    private val copyKey = TextView(context).apply {
        useInter(500)
        text = context.getString(R.string.floating_copy)
        textSize = 14f
        setTextColor(ink)
        gravity = Gravity.CENTER
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(10), 0, dp(10), 0)
        background = pressable(dp(14).toFloat())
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
            LayoutParams(dp(26), dp(26), Gravity.CENTER))
        addView(check, LayoutParams(dp(15), dp(15), Gravity.CENTER))
        addView(spinner, LayoutParams(dp(15), dp(15), Gravity.CENTER))
        setOnClickListener { finish() }
    }
    private val cancelKey = FrameLayout(context).apply {
        contentDescription = context.getString(R.string.floating_cancel)
        isFocusable = true
        addView(View(context).apply { isDuplicateParentStateEnabled = true; background = round(R.color.modifier) },
            LayoutParams(dp(26), dp(26), Gravity.CENTER))
        addView(icon(R.drawable.ic_cancel), LayoutParams(dp(15), dp(15), Gravity.CENTER))
        setOnClickListener { cancel() }
    }
    private val well = FrameLayout(context).apply {
        background = GradientDrawable().apply { setColor(context.getColor(R.color.sheet)); cornerRadius = dp(11).toFloat() }
        clipToOutline = true
        setPadding(dp(8), 0, dp(8), 0)
        addView(scope, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }
    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        gravity = Gravity.CENTER_VERTICAL
        addView(micKey, LinearLayout.LayoutParams(dp(44), dp(30)))
        addView(copyKey, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)))
        addView(divider, LinearLayout.LayoutParams(dp(1), dp(16)).apply { marginStart = dp(2); marginEnd = dp(2) })
        addView(menuKey, LinearLayout.LayoutParams(dp(44), dp(30)))
        addView(closeKey, LinearLayout.LayoutParams(dp(44), dp(30)))
        addView(cancelKey, LinearLayout.LayoutParams(dp(32), dp(30)))
        addView(well, LinearLayout.LayoutParams(dp(112), dp(22)).apply { marginStart = dp(4); marginEnd = dp(4) })
        addView(doneKey, LinearLayout.LayoutParams(dp(32), dp(30)))
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
        // The shoulders on both sides, and the content just above the bottom edge: 34dp in all, lower than the
        // navigation bar it sits on.
        setPadding(shoulder.roundToInt() + dp(4), dp(3), shoulder.roundToInt() + dp(4), dp(1))
        addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL or Gravity.TOP))
        scope.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        idle(copyAvailable = false, menuOpen = false)
        // Starts below the bottom edge, out of sight, for slideIn to bring it up.
        translationY = hidden()
    }

    private fun show(vararg visible: View) {
        for (child in listOf(micKey, copyKey, divider, menuKey, closeKey, cancelKey, well, doneKey))
            child.visibility = if (child in visible) VISIBLE else GONE
    }

    fun idle(copyAvailable: Boolean, menuOpen: Boolean) {
        scope.clear()
        when {
            menuOpen -> show(closeKey)
            copyAvailable -> show(copyKey, divider, menuKey)
            else -> show(micKey, divider, menuKey)
        }
    }

    fun recording(phase: SpeechPhase) {
        val processing = phase == SpeechPhase.Transcribing
        show(cancelKey, well, doneKey)
        doneKey.isEnabled = !processing
        check.visibility = if (processing) GONE else VISIBLE
        spinner.visibility = if (processing) VISIBLE else GONE
        scope.contentDescription = context.getString(if (processing) R.string.floating_transcribing else R.string.floating_listening)
        if (processing) scope.clear()
    }

    fun level(value: Float) = scope.push(value)

    /** Rises out of the bottom edge. The window clips the tab, so below its bottom it is out of sight. */
    fun slideIn() {
        animate().cancel()
        animate().translationY(0f).alpha(1f).setDuration(260).setInterpolator(DecelerateInterpolator(2f)).withEndAction(null).start()
    }

    /** Sinks back into the bottom edge, then [gone]. */
    fun slideOut(gone: () -> Unit) {
        animate().cancel()
        animate().translationY(hidden()).alpha(.6f).setDuration(180).setInterpolator(AccelerateInterpolator(1.5f))
            .withEndAction(gone).start()
    }

    private fun hidden() = maxOf(height, dp(40)).toFloat()

    // A sideways slide anywhere on the tab, buttons included, moves it; a tap still presses the button under it.
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = track(event)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return true
    }

    private fun track(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX; downY = event.rawY; lastX = downX; dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && abs(event.rawX - downX) > slop && abs(event.rawX - downX) > abs(event.rawY - downY)) {
                    dragging = true
                    lastX = event.rawX
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) {
                    val step = (event.rawX - lastX).roundToInt()
                    if (step != 0) { lastX += step; dragged(step) }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) dropped()
                dragging = false
            }
        }
        return dragging
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val top = edge.strokeWidth / 2
        val width = w.toFloat()
        val height = h.toFloat()
        val s = shoulder
        outline.reset()
        outline.moveTo(0f, height)
        outline.cubicTo(s * .55f, height, s * .6f, top, s + dp(8), top)
        outline.lineTo(width - s - dp(8), top)
        outline.cubicTo(width - s * .6f, top, width - s * .55f, height, width, height)
        area.reset()
        area.addPath(outline)
        area.close()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(area, fill)
        canvas.drawPath(outline, edge)
    }

    private fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()

    private fun icon(res: Int) = ImageView(context).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(ink) }

    private fun key(res: Int, description: Int, click: () -> Unit) = FrameLayout(context).apply {
        contentDescription = context.getString(description)
        isFocusable = true
        background = pressable(dp(14).toFloat())
        addView(icon(res), LayoutParams(dp(18), dp(18), Gravity.CENTER))
        setOnClickListener { click() }
    }

    private fun pressable(radius: Float) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply {
            setColor(context.getColor(R.color.pressed)); cornerRadius = radius
        })
    }

    private fun round(fill: Int) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(context.getColor(R.color.pressed)) })
        addState(intArrayOf(), GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(context.getColor(fill)) })
    }
}
