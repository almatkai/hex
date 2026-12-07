package ly.anoma.hex.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import ly.anoma.hex.R
import ly.anoma.hex.speech.SpeechPhase
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
    // Solid and a step lighter than most dark apps, with an outline, so the panel never reads as see-through.
    private val surface = 0xff2c3440.toInt()
    private val outline = 0xff4a5564.toInt()
    private val ink = 0xffe7eef5.toInt()
    private val accent = 0xff8ae2cb.toInt()
    private val startButton = Wave(context, accent).apply {
        background = background(surface)
        elevation = dp(4).toFloat()
        contentDescription = context.getString(R.string.floating_start)
        isFocusable = true
        setOnClickListener { start() }
    }
    private val cancelButton = button("×", R.string.floating_cancel, surface, ink, cancel)
    private val finishButton = button("✓", R.string.floating_finish, accent, 0xff122820.toInt(), finish)
    private val recording = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), dp(4), dp(4), dp(4))
        background = background(surface)
        elevation = dp(5).toFloat()
    }
    private val waveform = Wave(context, accent)
    private val copyButton = button(context.getString(R.string.floating_copy), R.string.floating_copy, surface, ink, copy)

    init {
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
        setPadding(dp(2), dp(5), dp(6), dp(7))
        addView(startButton, LayoutParams(dp(48), dp(48)))
        addView(copyButton, LayoutParams(dp(144), dp(48)))
        recording.addView(cancelButton, LayoutParams(dp(44), dp(44)))
        recording.addView(waveform, LayoutParams(dp(92), dp(44)))
        recording.addView(finishButton, LayoutParams(dp(44), dp(44)))
        addView(recording, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        idle(false)
    }

    fun idle(copyAvailable: Boolean) {
        recording.visibility = GONE
        startButton.visibility = if (copyAvailable) GONE else VISIBLE
        copyButton.visibility = if (copyAvailable) VISIBLE else GONE
    }

    fun recording(phase: SpeechPhase) {
        val processing = phase == SpeechPhase.Transcribing
        startButton.visibility = GONE
        copyButton.visibility = GONE
        recording.visibility = VISIBLE
        finishButton.isEnabled = !processing
        finishButton.alpha = if (processing) .42f else 1f
        waveform.contentDescription = context.getString(if (processing) R.string.floating_transcribing else R.string.floating_listening)
        if (processing) waveform.level(0f)
    }

    fun level(value: Float) = waveform.level(value)

    // A tap still reaches the buttons; once the finger travels past the touch slop the panel takes the
    // gesture (the button gets a cancel) and follows the finger.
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

    private fun button(label: String, description: Int, fill: Int, color: Int, action: () -> Unit) =
        TextView(context).apply {
            gravity = Gravity.CENTER
            text = label
            textSize = if (label.length == 1) 24f else 14f
            setTextColor(color)
            contentDescription = context.getString(description)
            background = background(fill)
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()

    private fun background(fill: Int): RippleDrawable {
        val shape = GradientDrawable().apply {
            setColor(fill)
            if (fill == surface) setStroke(dp(1), outline)
            cornerRadius = dp(17).toFloat()
        }
        return RippleDrawable(ColorStateList.valueOf(0x28ffffff), shape, null)
    }
}

private class Wave(context: Context, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val bars = floatArrayOf(.23f, .52f, .8f, 1f, .68f, .43f, .24f)
    private var amplitude = 0f

    fun level(value: Float) {
        amplitude = amplitude * .4f + sqrt((value * 3f).coerceIn(0f, 1f)) * .6f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val gap = 4.5f * density
        val halfStroke = 1.15f * density
        val center = height * .5f
        bars.forEachIndexed { index, bar ->
            val x = width * .5f + (index - bars.lastIndex * .5f) * gap
            val h = density * (2.3f + (3.8f + 9f * amplitude) * bar)
            canvas.drawRoundRect(x - halfStroke, center - h, x + halfStroke, center + h, halfStroke, halfStroke, paint)
        }
    }
}
