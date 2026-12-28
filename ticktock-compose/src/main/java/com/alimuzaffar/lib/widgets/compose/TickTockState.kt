package com.alimuzaffar.lib.widgets.compose

import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.unit.sp
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockDial
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.delay

/** What Compose uses for text without a font size. */
internal val DefaultFontSize = 14.sp

/** Keeps the time of a [TickTock]. What reads it is only updated when the result changes. */
internal class TickTockState(timeLeft: Long, currentText: (Long) -> String) {
    private var remaining by mutableLongStateOf(timeLeft.coerceAtLeast(0))

    /** The remaining time that the ring shows, which only follows [remaining] in visible steps. */
    var ringRemaining by mutableLongStateOf(remaining)
        private set

    val text by derivedStateOf { currentText(remaining) }
    val seconds by derivedStateOf { remaining / 1000 }

    var ringRadius = 0f

    suspend fun run(dial: TickTockDial, timeLeft: Long) {
        val deadline = SystemClock.elapsedRealtime() + timeLeft
        val isSmooth = coroutineContext[MotionDurationScale]?.scaleFactor != 0f
        do {
            val step = dial.visibleStep(ringRadius, isSmooth)
            // Waits while the window is not visible.
            awaitFrame()
            remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            if (remaining == 0L || abs(ringRemaining - remaining) >= step) ringRemaining = remaining
            delay(dial.nextUpdate(remaining, step))
        } while (remaining > 0)
    }

    /** Lets UI tests treat this as an endless animation, or they would wait for the countdown. */
    private suspend fun awaitFrame() {
        val policy = coroutineContext[InfiniteAnimationPolicy]
        if (policy == null) withFrameNanos {} else policy.onInfiniteOperation { withFrameNanos {} }
    }
}
