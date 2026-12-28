package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import java.time.Duration
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class TickTockOldestAndroidTest {
    @Test
    fun `counts down and stops`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = object : TickTockView(activity) {
            // Robolectric wrongly says the window is gone.
            override fun getWindowVisibility() = VISIBLE
        }
        activity.setContentView(view)
        val asked = mutableListOf<Long>()
        view.setOnTickListener { asked += it; "$it" }
        view.start(Calendar.getInstance().apply { add(Calendar.SECOND, 2) })
        val canvas = Canvas(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888))
        repeat(5) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            view.draw(canvas)
        }
        assertEquals(0L, asked.last())
        view.createAccessibilityNodeInfo()
        view.stop()
    }
}
