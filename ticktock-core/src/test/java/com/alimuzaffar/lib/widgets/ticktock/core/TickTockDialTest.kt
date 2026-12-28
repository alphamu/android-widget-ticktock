package com.alimuzaffar.lib.widgets.ticktock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TickTockDialTest {
    private val minute = TickTockDial(null, isCounterClockwise = false)

    @Test
    fun `turns once every minute`() {
        assertEquals(-90f, minute.dotAngle(15_000), 0.01f)
        assertEquals(-90f, minute.dotAngle(75_000), 0.01f)
        assertEquals(90f, minute.sweep(15_000), 0.01f)
        assertEquals(0f, minute.sweep(0), 0f)
    }

    @Test
    fun `counterclockwise fills instead of empties`() {
        val dial = TickTockDial(null, isCounterClockwise = true)
        assertEquals(90f, dial.dotAngle(15_000), 0.01f)
        assertEquals(270f, dial.sweep(15_000), 0.01f)
        assertEquals(360f, dial.sweep(0), 0f)
    }

    @Test
    fun `turns once in the total time`() {
        val dial = TickTockDial(200_000, isCounterClockwise = false)
        assertEquals(90f, dial.sweep(50_000), 0.01f)
        assertEquals(360f, dial.sweep(200_000), 0f)
        // The start time is still to come.
        assertEquals(360f, dial.sweep(300_000), 0f)
        assertEquals(0f, TickTockDial(0, false).sweep(0), 0f)
    }

    @Test
    fun `updates every frame while the ring moves visibly`() {
        val step = minute.visibleStep(radius = 200f, isSmooth = true)
        assertEquals(0, minute.nextUpdate(30_000, step))
    }

    @Test
    fun `updates a slow ring when the text may change`() {
        val dial = TickTockDial(24 * 3_600_000L, isCounterClockwise = false)
        val step = dial.visibleStep(radius = 200f, isSmooth = true)
        assertTrue(step > 10_000)
        // Right after the remaining time passes 29.9 seconds.
        assertEquals(51, dial.nextUpdate(29_950, step))
        assertEquals(1, dial.nextUpdate(30_000, step))
    }

    @Test
    fun `moves once a second without animations`() {
        assertEquals(1000, minute.visibleStep(radius = 200f, isSmooth = false))
    }
}
