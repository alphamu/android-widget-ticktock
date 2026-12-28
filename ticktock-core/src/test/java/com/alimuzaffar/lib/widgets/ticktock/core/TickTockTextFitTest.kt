package com.alimuzaffar.lib.widgets.ticktock.core

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TickTockTextFitTest {
    private val fit = TickTockTextFit()

    @Test
    fun `the corners of the text touch the circle`() {
        val size = fit.fit(length = 1, width = 0.5f, diameter = 100f)
        assertEquals(100f, hypot(size * 0.5f, size * 0.71f), 0.01f)
    }

    @Test
    fun `keeps its size for text of the same length that fits`() {
        val size = fit.fit(5, 2.5f, 100f)
        assertEquals(size, fit.fit(5, 2.2f, 100f), 0f)
        assertTrue(fit.fit(5, 2.8f, 100f) < size)
    }

    @Test
    fun `fits again when the length or the ring changes`() {
        val size = fit.fit(5, 2.5f, 100f)
        assertTrue(fit.fit(4, 2f, 100f) > size)
        assertTrue(fit.fit(4, 2f, 200f) > 1.9 * size)
        assertEquals(0f, fit.fit(4, 2f, -10f), 0f)
    }
}
