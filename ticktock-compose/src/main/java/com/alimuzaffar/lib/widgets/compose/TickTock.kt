package com.alimuzaffar.lib.widgets.compose

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockDial
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockTextFit
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Replaced in tests. */
internal val LocalTickTockWallClock = staticCompositionLocalOf { { System.currentTimeMillis() } }

/**
 * A ring that empties, or fills, until [endTime], with text in the middle.
 *
 * The time left is worked out when the countdown starts. Changing the clock of the device after
 * that does not affect it. In UI tests the ring only moves while `mainClock.autoAdvance` is false,
 * as with any endless animation.
 *
 * @param endTime when the countdown ends, in the milliseconds of [System.currentTimeMillis]
 * @param startTime makes the ring take the time from here to [endTime] for one turn. If null, it
 * turns once every minute.
 * @param isRunning false to stop at the time then remaining. Time does not stop: when this becomes
 * true again, the countdown continues with the time that is left until [endTime].
 * @param isCounterClockwise whether the dot moves counterclockwise and the ring fills, instead of
 * moving clockwise while the ring empties
 * @param text returns the text for the remaining milliseconds. It is called several times a second,
 * up to once per frame, but nothing is measured or drawn again until it returns another text.
 * @param textStyle the color is [fillRingColor] if not set, the font size is not used if
 * [isTextFitted]
 * @param isTextFitted whether to make the text as large as fits in the ring
 */
@Composable
public fun TickTock(
    endTime: Long,
    modifier: Modifier = Modifier,
    startTime: Long? = null,
    isRunning: Boolean = true,
    isCounterClockwise: Boolean = false,
    text: (remainingMillis: Long) -> String = { "" },
    textStyle: TextStyle = TextStyle.Default,
    isTextFitted: Boolean = true,
    fillRingColor: Color = Color.Blue,
    emptyRingColor: Color = Color.White,
    middleColor: Color = Color.Transparent,
    ringThickness: Dp = 3.dp,
    dotRadius: Dp = 6.dp,
) {
    val wallClock = LocalTickTockWallClock.current
    val dial = remember(startTime, endTime, isCounterClockwise) {
        TickTockDial(startTime?.let { endTime - it }, isCounterClockwise)
    }
    val currentText by rememberUpdatedState(text)
    val state = remember(endTime) { TickTockState(endTime - wallClock()) { currentText(it) } }
    if (isRunning) {
        LaunchedEffect(state, dial) { state.run(dial, endTime - wallClock()) }
    }

    val measurer = rememberTextMeasurer()
    val textFit = remember(textStyle) { TickTockTextFit() }
    Layout(
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(
                    state.text.ifEmpty { DateUtils.formatElapsedTime(state.seconds) },
                )
            }
            .drawWithCache {
                val center = size.center
                val stroke = Stroke(ringThickness.toPx())
                val radius = (size.minDimension / 2 - dotRadius.toPx() - stroke.width / 2)
                    .coerceAtLeast(0f)
                state.ringRadius = radius
                val ringTopLeft = Offset(center.x - radius, center.y - radius)
                val ringSize = Size(radius * 2, radius * 2)

                val space = 2 * radius - stroke.width - 2 * TickTockTextFit.PADDING.dp.toPx()
                val layout = when {
                    state.text.isEmpty() -> null
                    isTextFitted -> measurer.fit(state.text, textStyle, textFit, space, this)
                    else -> measurer.measure(state.text, textStyle, softWrap = false)
                }
                val textColor = if (textStyle.color.isSpecified) textStyle.color else fillRingColor
                val textTopLeft = layout?.let {
                    val fontSize = it.layoutInput.style.fontSize
                    val textSize = if (fontSize.isSp) fontSize.toPx() else DefaultFontSize.toPx()
                    val baseline = center.y + TickTockTextFit.baseline(textSize)
                    Offset(center.x - it.size.width / 2f, baseline - it.firstBaseline)
                }

                onDrawBehind {
                    if (radius == 0f) return@onDrawBehind
                    // Reaches a pixel under the ring, so that nothing shines through where they
                    // meet.
                    drawCircle(middleColor, radius - stroke.width / 2 + 1)

                    val remaining = state.ringRemaining
                    val dotAngle = dial.dotAngle(remaining)
                    val sweep = dial.sweep(remaining)
                    // Not a full circle, its color would show along the edges of the filled part.
                    // It reaches half a degree under both ends of that, so that there is no gap.
                    drawArc(
                        emptyRingColor, -90.5f, 361 - sweep, useCenter = false,
                        topLeft = ringTopLeft, size = ringSize, style = stroke,
                    )
                    drawArc(
                        fillRingColor, dotAngle - 90, sweep, useCenter = false,
                        topLeft = ringTopLeft, size = ringSize, style = stroke,
                    )
                    val radians = Math.toRadians(dotAngle.toDouble())
                    val dot = Offset(sin(radians).toFloat(), -cos(radians).toFloat())
                    drawCircle(fillRingColor, dotRadius.toPx(), center + dot * radius)

                    if (layout != null && textTopLeft != null) {
                        drawText(layout, textColor, textTopLeft)
                    }
                }
            },
    ) { _, constraints ->
        val available = min(constraints.maxWidth, constraints.maxHeight)
        val isFixed = constraints.hasFixedWidth || constraints.hasFixedHeight
        val natural = ((100.dp + dotRadius) * 2).roundToPx()
        val diameter = if (isFixed) available else min(natural, available)
        layout(constraints.constrainWidth(diameter), constraints.constrainHeight(diameter)) {}
    }
}

private fun TextMeasurer.fit(
    text: String,
    style: TextStyle,
    textFit: TickTockTextFit,
    diameter: Float,
    density: Density,
): TextLayoutResult = with(density) {
    val measuringSize = TickTockTextFit.MEASURING_SIZE
    val measured = measure(text, style.copy(fontSize = measuringSize.toSp()), softWrap = false)
    val textSize = textFit.fit(text.length, measured.size.width / measuringSize, diameter)
    measure(text, style.copy(fontSize = textSize.toSp()), softWrap = false)
}
