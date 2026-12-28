package com.alimuzaffar.lib.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.util.AttributeSet
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import com.alimuzaffar.lib.widgets.ticktock.R
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockDial
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockTextFit
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A ring that empties, or fills, until a given time, with text in the middle.
 *
 * Created by Ali Muzaffar on 10/03/2016.
 */
public open class TickTockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : View(context, attrs, defStyleAttr, defStyleRes) {

    /** Supplies the text to show, see [setOnTickListener]. */
    public fun interface OnTickListener {
        /** Returns the text to show, or null or an empty text to keep the current one. */
        public fun getText(timeRemainingInMillis: Long): String?
    }

    private val density = resources.displayMetrics.density
    private val emptyRingColor: Int
    private val fillRingColor: Int
    private val middleColor: Int
    private val ringThickness: Float
    private val dotRadius: Float
    private val isTextFitted: Boolean
    private val isCounterClockwise: Boolean
    private val isTotalTime: Boolean

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val textFit = TickTockTextFit()

    /** Bounds of the middle of the ring's line. */
    private val ring = RectF()
    private var text: String

    private var listener: OnTickListener? = null
    private var dial: TickTockDial
    private var isRunning = false

    /** When the countdown ends, in [SystemClock.elapsedRealtime]. Null before the first start. */
    private var deadline: Long? = null
    private var remaining = 0L

    /** The remaining time that the ring shows, which only follows [remaining] in visible steps. */
    private var ringRemaining = 0L
    private var isSmooth = true
    private val tick = Runnable { onTick() }

    internal var wallClock: () -> Long = System::currentTimeMillis

    init {
        val ta = context.obtainStyledAttributes(
            attrs, R.styleable.TickTockView, defStyleAttr, defStyleRes,
        )
        try {
            emptyRingColor = ta.getColor(R.styleable.TickTockView_tickEmptyRingColor, Color.WHITE)
            fillRingColor = ta.getColor(R.styleable.TickTockView_tickFillRingColor, Color.BLUE)
            middleColor = ta.getColor(R.styleable.TickTockView_tickMiddleColor, Color.TRANSPARENT)
            ringThickness = ta.getDimension(R.styleable.TickTockView_tickRingThickness, 3 * density)
            dotRadius = ta.getDimension(R.styleable.TickTockView_tickDotRadius, 6 * density)
            text = ta.getText(R.styleable.TickTockView_tickText)?.toString().orEmpty()
            textPaint.color = ta.getColor(R.styleable.TickTockView_tickTextColor, Color.BLUE)
            textPaint.textSize = ta.getDimension(R.styleable.TickTockView_tickTextSize, 80f)
            isTextFitted = ta.getBoolean(R.styleable.TickTockView_tickAutoFitText, true)
            isCounterClockwise =
                ta.getBoolean(R.styleable.TickTockView_tickMoveCounterClockwise, false)
            // The values are those of the tickCircleDuration attribute.
            isTotalTime = ta.getInt(R.styleable.TickTockView_tickCircleDuration, 0) == 1
        } finally {
            ta.recycle()
        }
        ringPaint.strokeWidth = ringThickness
        textPaint.textAlign = Paint.Align.CENTER
        dial = TickTockDial(null, isCounterClockwise)
        if (isInEditMode) ringRemaining = 45_000
        if (importantForAccessibility == IMPORTANT_FOR_ACCESSIBILITY_AUTO) {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        }
    }

    // region Time

    /**
     * Counts down to [endTime], with one turn of the ring every minute.
     *
     * The time left is worked out once, here. Changing the clock of the device does not affect it.
     */
    public fun start(endTime: Calendar) {
        start(endTime.timeInMillis, null)
    }

    /**
     * Counts down to [endTime]. If `tickCircleDuration` is `total_time`, the ring takes the time
     * between [startTime] and [endTime] for one turn.
     */
    public fun start(startTime: Calendar, endTime: Calendar) {
        require(startTime <= endTime) { "startTime must be before endTime" }
        val totalTime = endTime.timeInMillis - startTime.timeInMillis
        start(endTime.timeInMillis, totalTime.takeIf { isTotalTime })
    }

    private fun start(endTime: Long, turn: Long?) {
        val timeLeft = endTime - wallClock()
        require(timeLeft >= 0) { "endTime must be in the future" }
        dial = TickTockDial(turn, isCounterClockwise)
        deadline = SystemClock.elapsedRealtime() + timeLeft
        remaining = timeLeft
        ringRemaining = timeLeft
        isRunning = true
        invalidate()
        updateTicking()
    }

    /** Stops the countdown, the ring and the text stay as they are. */
    public fun stop() {
        isRunning = false
        updateTicking()
    }

    /**
     * Sets what supplies the text. It is called several times a second, up to once per frame, but
     * only while the countdown is running and the view is visible, and once when the time is up.
     */
    public fun setOnTickListener(l: OnTickListener?) {
        listener = l
    }

    /** Also called while the superclass constructor runs, when nothing is running yet. */
    private fun updateTicking() {
        removeCallbacks(tick)
        if (isRunning && isAttachedToWindow && windowVisibility == VISIBLE && isShown) onTick()
    }

    private fun onTick() {
        val deadline = deadline ?: return
        val previousSecond = remaining / 1000
        remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        val step = dial.visibleStep(ring.width() / 2, isSmooth)
        if (remaining == 0L || abs(ringRemaining - remaining) >= step) {
            ringRemaining = remaining
            invalidate()
        }
        if (remaining == 0L) {
            isRunning = false
        } else {
            postOnAnimationDelayed(tick, dial.nextUpdate(remaining, step))
        }
        // After everything above, because the listener may call start or stop.
        updateText(listener?.getText(remaining))
        if (remaining / 1000 != previousSecond) notifyAccessibility()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isSmooth = Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) != 0f
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(tick)
    }

    // Also called when the view is attached.
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateTicking()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateTicking()
    }

    // endregion

    // region Size and drawing

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val horizontal = paddingLeft + paddingRight
        val vertical = paddingTop + paddingBottom
        val available = min(
            available(widthMeasureSpec, horizontal), available(heightMeasureSpec, vertical),
        )
        val isExact = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY ||
            MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
        val natural = (2 * (100 * density + dotRadius)).toInt()
        val diameter = if (isExact) available else min(natural, available)
        setMeasuredDimension(
            resolveSize(maxOf(diameter + horizontal, suggestedMinimumWidth), widthMeasureSpec),
            resolveSize(maxOf(diameter + vertical, suggestedMinimumHeight), heightMeasureSpec),
        )
    }

    private fun available(spec: Int, padding: Int) =
        if (MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE
        else MeasureSpec.getSize(spec) - padding

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val contentWidth = width - paddingLeft - paddingRight
        val contentHeight = height - paddingTop - paddingBottom
        val centerX = paddingLeft + contentWidth / 2f
        val centerY = paddingTop + contentHeight / 2f
        val radius = (min(contentWidth, contentHeight) / 2f - dotRadius - ringThickness / 2)
            .coerceAtLeast(0f)
        ring.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        fitText()
        invalidate()
    }

    private fun updateText(newText: String?) {
        if (newText.isNullOrEmpty() || newText == text) return
        text = newText
        fitText()
        invalidate()
    }

    private fun fitText() {
        if (!isTextFitted || text.isEmpty()) return
        textPaint.textSize = TickTockTextFit.MEASURING_SIZE
        textPaint.textSize = textFit.fit(
            length = text.length,
            width = textPaint.measureText(text) / TickTockTextFit.MEASURING_SIZE,
            diameter = ring.width() - ringThickness - 2 * TickTockTextFit.PADDING * density,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = ring.width() / 2
        if (radius == 0f) return
        val centerX = ring.centerX()
        val centerY = ring.centerY()

        fillPaint.color = middleColor
        // Reaches a pixel under the ring, so that nothing shines through where they meet.
        canvas.drawCircle(centerX, centerY, radius - ringThickness / 2 + 1, fillPaint)

        val dotAngle = dial.dotAngle(ringRemaining)
        val sweep = dial.sweep(ringRemaining)
        ringPaint.color = emptyRingColor
        // Not a full circle, its color would show along the edges of the filled part. It reaches
        // half a degree under both ends of that, so that there is no gap.
        canvas.drawArc(ring, -90.5f, 361 - sweep, false, ringPaint)
        ringPaint.color = fillRingColor
        canvas.drawArc(ring, dotAngle - 90, sweep, false, ringPaint)

        val radians = Math.toRadians(dotAngle.toDouble())
        fillPaint.color = fillRingColor
        canvas.drawCircle(
            centerX + radius * sin(radians).toFloat(),
            centerY - radius * cos(radians).toFloat(),
            dotRadius,
            fillPaint,
        )

        if (text.isNotEmpty()) {
            val baseline = centerY + TickTockTextFit.baseline(textPaint.textSize)
            canvas.drawText(text, centerX, baseline, textPaint)
        }
    }

    // endregion

    // region Accessibility

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val isTimeInText = listener != null && text.isNotEmpty()
        val time = if (deadline == null || isTimeInText) "" else {
            DateUtils.formatElapsedTime(remaining / 1000)
        }
        info.text = listOf(text, time).filter { it.isNotEmpty() }.joinToString()
    }

    /**
     * Tells accessibility services to read the text again when they next need it. Like that of a
     * Chronometer it is not announced, because this is not a live region.
     */
    private fun notifyAccessibility() {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (!manager.isEnabled) return
        @Suppress("DEPRECATION") // The replacement needs API 30.
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        event.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
        sendAccessibilityEventUnchecked(event)
    }

    // endregion
}
