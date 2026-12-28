package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.ticktock.R
import java.io.File
import java.time.Duration
import java.util.Calendar
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

private const val SIZE = 400
private const val FRAME = 16L
private const val NOW = 1_000_000_000_000L

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("DEPRECATION") // buildAttributeSet, which has no simple replacement.
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class TickTockViewTest {
    private class CountingView(context: Context, attrs: AttributeSet?) : TickTockView(context, attrs) {
        var invalidations = 0
        var contentChanges = 0

        override fun invalidate() {
            super.invalidate()
            invalidations++
        }

        override fun sendAccessibilityEventUnchecked(event: AccessibilityEvent) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) contentChanges++
            super.sendAccessibilityEventUnchecked(event)
        }
    }

    private lateinit var controller: ActivityController<Activity>
    private lateinit var parent: FrameLayout
    private val asked = mutableListOf<Long>()

    @Before
    fun setUp() {
        // Otherwise idle() runs all frames, and time with them, until the countdown ends.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME))
        controller = Robolectric.buildActivity(Activity::class.java).setup()
        parent = FrameLayout(controller.get())
        controller.get().setContentView(parent)
        idle()
    }

    /** Runs one frame, which lays out what changed. */
    private fun idle() = advance(FRAME)

    private fun advance(millis: Long) {
        var left = millis
        while (left > 0) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(minOf(left, FRAME)))
            left -= FRAME
        }
    }

    private fun create(vararg attributes: Pair<Int, String>): CountingView {
        val attrs = Robolectric.buildAttributeSet()
        attributes.forEach { (id, value) -> attrs.addAttribute(id, value) }
        return CountingView(controller.get(), attrs.build()).apply { wallClock = { NOW } }
    }

    private fun show(view: View) {
        parent.addView(view, LayoutParams(SIZE, SIZE))
        idle()
    }

    private fun shown(vararg attributes: Pair<Int, String>) = create(*attributes).also { show(it) }

    private fun calendar(fromNow: Long) =
        Calendar.getInstance().apply { timeInMillis = NOW + fromNow }

    private fun TickTockView.showSeconds() = setOnTickListener {
        asked += it
        "%02dm %02ds".format(it / 60_000, it / 1000 % 60)
    }

    private fun frame(view: View): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(Color.LTGRAY)
            view.draw(canvas)
        }

    private fun save(name: String, frames: List<Bitmap>) {
        val strip = Bitmap.createBitmap(
            frames.sumOf { it.width }, frames.maxOf { it.height }, Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(strip)
        var x = 0f
        for (frame in frames) {
            canvas.drawBitmap(frame, x, 0f, null)
            x += frame.width
        }
        File("build/frames").apply { mkdirs() }.resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The color of the ring at an angle clockwise from the top. */
    private fun Bitmap.ringColor(degrees: Double): Int {
        val radius = SIZE / 2 - 12 - 3
        val radians = Math.toRadians(degrees)
        return getPixel(
            (SIZE / 2 + radius * Math.sin(radians)).toInt(),
            (SIZE / 2 - radius * Math.cos(radians)).toInt(),
        )
    }

    @Test
    fun `empties clockwise in a minute`() {
        val view = shown()
        view.showSeconds()
        view.start(calendar(60_000))
        val frames = List(6) { if (it > 0) advance(10_000); frame(view) }
        save("minute", frames)
        // 30 seconds left: the left half is filled.
        assertEquals(Color.WHITE, frames[3].ringColor(90.0))
        assertEquals(Color.BLUE, frames[3].ringColor(270.0))
    }

    @Test
    fun `fills counterclockwise`() {
        val view = shown(
            R.attr.tickMoveCounterClockwise to "true",
            R.attr.tickMiddleColor to "#333333",
            R.attr.tickTextColor to "#CCCCCC",
            R.attr.tickRingThickness to "10dp",
            R.attr.tickDotRadius to "10dp",
        )
        view.showSeconds()
        view.start(calendar(60_000))
        val frames = List(6) { if (it > 0) advance(10_000); frame(view) }
        save("counterclockwise", frames)
        assertEquals(Color.parseColor("#333333"), frames[3].getPixel(SIZE / 2, SIZE / 4))
    }

    @Test
    fun `takes the total time for one turn`() {
        val view = shown(R.attr.tickCircleDuration to "total_time")
        view.showSeconds()
        view.start(calendar(-60_000), calendar(180_000))
        val frames = List(5) { if (it > 0) advance(45_000); frame(view) }
        save("total", frames)
        // 180 of 240 seconds left, then 90.
        assertEquals(Color.WHITE, frames[0].ringColor(45.0))
        assertEquals(Color.BLUE, frames[0].ringColor(135.0))
        assertEquals(Color.WHITE, frames[2].ringColor(210.0))
        assertEquals(Color.WHITE, frames[4].ringColor(300.0))
    }

    @Test
    fun `asks for the text soon after every tenth of a second`() {
        val view = shown(R.attr.tickCircleDuration to "total_time")
        view.showSeconds()
        view.start(calendar(0), calendar(24 * 3_600_000))
        asked.clear()
        advance(10_000)
        assertTrue("${asked.size}", asked.size in 90..110)
        // Within two frames.
        assertTrue(asked.all { it % 100 >= 100 - 2 * FRAME })
    }

    @Test
    fun `only draws again when something changed`() {
        val view = shown(R.attr.tickCircleDuration to "total_time")
        view.showSeconds()
        view.start(calendar(0), calendar(24 * 3_600_000))
        view.invalidations = 0
        advance(10_000)
        assertTrue("${view.invalidations}", view.invalidations in 10..11)
    }

    @Test
    fun `does nothing while not visible and then shows the right time`() {
        val view = shown()
        view.showSeconds()
        view.start(calendar(600_000))
        fun assertIdle() {
            asked.clear()
            advance(5_000)
            assertEquals(0, asked.size)
        }

        view.visibility = View.INVISIBLE
        assertIdle()
        view.visibility = View.VISIBLE
        assertTrue("${asked.first()}", asked.first() in 594_900..595_000)

        parent.visibility = View.GONE
        assertIdle()
        parent.visibility = View.VISIBLE
        idle()
        assertTrue("${asked.first()}", asked.first() in 589_900..590_000)

        // What Android does to the window when the activity stops and starts.
        controller.get().window.decorView.visibility = View.INVISIBLE
        assertIdle()
        controller.get().window.decorView.visibility = View.VISIBLE
        idle()
        assertTrue(asked.isNotEmpty())

        parent.removeView(view)
        assertIdle()
        parent.addView(view)
        idle()
        assertTrue(asked.first() in 579_800..580_000)

        view.stop()
        assertIdle()
    }

    @Test
    fun `changing the clock does not change the countdown`() {
        val view = shown()
        view.showSeconds()
        view.start(calendar(60_000))
        view.wallClock = { NOW + 3_600_000 }
        asked.clear()
        advance(1_000)
        assertTrue(asked.last() in 58_900..59_100)
    }

    @Test
    fun `ends at zero and can be restarted by the listener`() {
        val view = shown()
        var restarts = 0
        view.setOnTickListener {
            asked += it
            if (it == 0L && restarts++ == 0) view.start(calendar(1_000))
            "$it"
        }
        view.start(calendar(1_000))
        advance(1_100)
        assertEquals(1, asked.count { it == 0L })
        advance(2_000)
        assertEquals(2, asked.count { it == 0L })
        val size = asked.size
        advance(2_000)
        assertEquals(size, asked.size)
        assertEquals(Color.WHITE, frame(view).ringColor(350.0))
    }

    @Test
    fun `stop leaves the ring as it is`() {
        val view = shown(R.attr.tickCircleDuration to "total_time")
        view.showSeconds()
        view.start(calendar(-60_000), calendar(180_000))
        val before = frame(view)
        view.stop()
        advance(5_000)
        assertTrue(before.sameAs(frame(view)))
    }

    @Test
    fun `text looks the same whether it came before or after the layout`() {
        val early = create()
        early.setOnTickListener { "12:34" }
        early.start(calendar(60_000))
        show(early)
        val late = shown()
        late.setOnTickListener { "12:34" }
        late.start(calendar(60_000))
        early.stop()
        late.stop()
        val frames = listOf(frame(early), frame(late))
        save("early-late", frames)
        assertEquals(textRadius(frames[0]), textRadius(frames[1]), 1.0)
    }

    /** The distance from the center to the pixel of the text that is furthest from it. */
    private fun textRadius(bitmap: Bitmap): Double {
        var furthest = 0.0
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val distance = hypot(x + 0.5 - SIZE / 2, y + 0.5 - SIZE / 2)
            if (distance < SIZE / 2 - 30 && Color.red(bitmap.getPixel(x, y)) < 100) {
                furthest = maxOf(furthest, distance)
            }
        }
        return furthest
    }

    @Test
    fun `text of any length stays inside the ring`() {
        val view = shown()
        var text = ""
        view.setOnTickListener { text }
        view.start(calendar(600_000))
        val space = SIZE / 2 - 12 - 6 - 26
        val frames = listOf("5", "10", "1:00", "10:00", "3 days 10:00:00", "7").map {
            text = it
            advance(200)
            frame(view)
        }
        save("lengths", frames)
        for (frame in frames) {
            val radius = textRadius(frame)
            assertTrue("$radius of $space", radius in space * 0.75..space + 2.0)
        }
    }

    @Test
    fun `keeps to its padding and centers in any shape`() {
        val view = create(R.attr.tickText to "Text")
        view.setPadding(100, 20, 20, 20)
        parent.addView(view, LayoutParams(600, 300))
        idle()
        val frame = frame(view)
        save("padding", listOf(frame))
        val colors = { xs: IntRange, ys: IntRange ->
            xs.flatMap { x -> ys.map { y -> frame.getPixel(x, y) } }.toSet()
        }
        assertEquals(setOf(Color.LTGRAY), colors(0..209, 0..299))
        assertEquals(setOf(Color.LTGRAY), colors(470..599, 0..299))
        assertTrue(colors(210..230, 0..299).size > 1)
        assertTrue(colors(450..469, 0..299).size > 1)
    }

    @Test
    fun `measures as a square unless told otherwise`() {
        val view = create()
        fun size(width: Int, height: Int): Pair<Int, Int> {
            view.measure(width, height)
            return view.measuredWidth to view.measuredHeight
        }
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        fun atMost(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.AT_MOST)

        assertEquals(424 to 424, size(any, any))
        assertEquals(424 to 424, size(atMost(1000), atMost(2000)))
        assertEquals(300 to 300, size(atMost(1000), atMost(300)))
        assertEquals(700 to 700, size(exactly(700), any))
        assertEquals(700 to 500, size(exactly(700), atMost(500)))
        assertEquals(700 to 300, size(exactly(700), exactly(300)))
        view.setPadding(10, 0, 0, 30)
        assertEquals(434 to 454, size(any, any))
        assertEquals(700 to 720, size(exactly(700), any))
    }

    @Test
    fun `moves once a second when animations are off`() {
        Settings.Global.putFloat(
            controller.get().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f,
        )
        val view = shown()
        view.start(calendar(60_000))
        view.invalidations = 0
        advance(10_000)
        assertTrue("${view.invalidations}", view.invalidations in 9..10)
    }

    @Test
    fun `screen readers get the time without an announcement`() {
        val manager = controller.get()
            .getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        shadowOf(manager).setEnabled(true)
        val view = shown()
        fun spoken() = view.createAccessibilityNodeInfo().text.toString()

        assertTrue(view.isImportantForAccessibility)
        assertEquals("", spoken())
        view.start(calendar(65_000))
        assertEquals("01:05", spoken())
        view.showSeconds()
        view.contentChanges = 0
        advance(5_050)
        assertEquals("00m 59s", spoken())
        assertTrue("${view.contentChanges}", view.contentChanges in 5..6)
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_NONE, view.accessibilityLiveRegion)

        val static = shown(R.attr.tickText to "Boarding")
        assertEquals("Boarding", static.createAccessibilityNodeInfo().text.toString())
        static.start(calendar(65_000))
        assertEquals("Boarding, 01:05", static.createAccessibilityNodeInfo().text.toString())
    }

    @Test
    fun `rejects times in the wrong order`() {
        val view = create()
        assertThrows(IllegalArgumentException::class.java) { view.start(calendar(-1)) }
        assertThrows(IllegalArgumentException::class.java) {
            view.start(calendar(20), calendar(10))
        }
        assertFalse(view.isShown)
    }
}
