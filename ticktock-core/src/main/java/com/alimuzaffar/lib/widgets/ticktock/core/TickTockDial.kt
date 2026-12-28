package com.alimuzaffar.lib.widgets.ticktock.core

import androidx.annotation.RestrictTo
import kotlin.math.PI

/**
 * Where the ring of a TickTock widget stands for a remaining time, and when it has to be updated.
 *
 * All times are in milliseconds, all angles in degrees clockwise from the top.
 *
 * @param totalTime the time one turn takes, or null for one turn every minute
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class TickTockDial(totalTime: Long?, private val isCounterClockwise: Boolean) {
    private val isMinute = totalTime == null
    private val turn = totalTime?.coerceAtLeast(1) ?: 60_000L

    private fun remainingTurn(remaining: Long): Float {
        val time = if (isMinute) remaining % turn else remaining.coerceIn(0, turn)
        return (time.toDouble() / turn).toFloat()
    }

    public fun dotAngle(remaining: Long): Float =
        360 * remainingTurn(remaining) * if (isCounterClockwise) 1 else -1

    /** The filled part of the ring, which goes clockwise from the dot to the top. */
    public fun sweep(remaining: Long): Float =
        360 * if (isCounterClockwise) 1 - remainingTurn(remaining) else remainingTurn(remaining)

    /**
     * How long it takes the dot to move visibly.
     *
     * @param radius of the ring, in pixels
     * @param isSmooth false when the user turned animations off, the ring then moves once a second
     */
    public fun visibleStep(radius: Float, isSmooth: Boolean): Long {
        val step = (turn * VISIBLE_PIXELS / (2 * PI * radius.coerceAtLeast(1f))).toLong()
        return step.coerceAtLeast(if (isSmooth) 1 else 1000)
    }

    /** How long to wait before the next update, 0 for the next frame. */
    public fun nextUpdate(remaining: Long, visibleStep: Long): Long {
        val delay = minOf(visibleStep, remaining % TEXT_STEP + 1)
        return if (visibleStep < SMOOTH_STEP) 0 else delay
    }

    private companion object {
        /** Movement below this can not be seen. */
        const val VISIBLE_PIXELS = 0.25

        /** The text is updated at least this often, exactly when the remaining time gets there. */
        const val TEXT_STEP = 100L

        /** Two frames at 60 Hz. Waiting for less than this would skip frames unevenly. */
        const val SMOOTH_STEP = 32L
    }
}
