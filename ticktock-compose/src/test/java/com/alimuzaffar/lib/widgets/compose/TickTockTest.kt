package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.TickTockView
import com.alimuzaffar.lib.widgets.ticktock.core.TickTockDial
import java.io.File
import java.time.Duration
import java.util.Calendar
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

private const val SIZE = 400
private const val NOW = 1_000_000_000_000L

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class TickTockTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var elapsed = 0L
    private val asked = mutableListOf<Long>()
    private val seconds = { time: Long ->
        asked += time
        "%02dm %02ds".format(time / 60_000, time / 1000 % 60)
    }

    @Before
    fun setUp() {
        rule.mainClock.autoAdvance = false
    }

    private fun setContent(
        constraints: Constraints = Constraints.fixed(SIZE, SIZE),
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalTickTockWallClock provides { NOW + elapsed }) {
                Layout(content) { measurables, _ ->
                    val placeables = measurables.map { it.measure(constraints) }
                    layout(placeables[0].width, placeables[0].height) {
                        placeables.forEach { it.place(0, 0) }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    /** Moves the clock of the device along with the one of Compose. */
    private fun advance(millis: Long) {
        Snapshot.sendApplyNotifications()
        var left = millis
        while (left > 0) {
            val step = minOf(left, 16)
            ShadowSystemClock.advanceBy(Duration.ofMillis(step))
            elapsed += step
            rule.mainClock.advanceTimeBy(step, ignoreFrameDuration = true)
            left -= step
        }
    }

    private fun picture(): Bitmap {
        val bounds = rule.onNodeWithTag("ticktock").fetchSemanticsNode().boundsInWindow
        return rule.runOnUiThread {
            val width = bounds.width.toInt()
            val height = bounds.height.toInt()
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.drawColor(android.graphics.Color.LTGRAY)
                canvas.translate(-bounds.left, -bounds.top)
                rule.activity.findViewById<android.view.View>(android.R.id.content).draw(canvas)
            }
        }
    }

    private fun save(name: String, frames: List<Bitmap>) {
        val strip = Bitmap.createBitmap(
            frames.sumOf { it.width }, frames.maxOf { it.height }, Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(strip)
        frames.forEachIndexed { i, it -> canvas.drawBitmap(it, i * it.width.toFloat(), 0f, null) }
        File("build/frames").apply { mkdirs() }.resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun Bitmap.differingPixels(other: Bitmap): Int = (0 until width).sumOf { x ->
        (0 until height).count { y ->
            val a = getPixel(x, y)
            val b = other.getPixel(x, y)
            listOf(16, 8, 0).any { abs((a shr it and 255) - (b shr it and 255)) > 64 }
        }
    }

    private val tag = Modifier.testTag("ticktock")
    private fun spoken() = rule.onNodeWithTag("ticktock").fetchSemanticsNode()
        .config[SemanticsProperties.Text].joinToString()

    @Test
    fun `looks like the view`() {
        setContent { TickTock(NOW + 32_500, tag, isRunning = false, text = seconds) }
        val compose = picture()
        val view = rule.runOnUiThread {
            val view = TickTockView(rule.activity)
            rule.activity.addContentView(view, LayoutParams(SIZE, SIZE))
            view.setOnTickListener { seconds(it) }
            view.start(Calendar.getInstance().apply { timeInMillis += 32_500 })
            view.stop()
            val spec = MeasureSpec.makeMeasureSpec(SIZE, MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(0, 0, SIZE, SIZE)
            Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.drawColor(android.graphics.Color.LTGRAY)
                view.draw(canvas)
            }
        }
        save("view-compose", listOf(view, compose))
        // The edges of the text, which does not start at the same fraction of a pixel.
        assertTrue("${view.differingPixels(compose)}", view.differingPixels(compose) < 1_000)
    }

    @Test
    fun `empties clockwise in a minute`() {
        setContent { TickTock(NOW + 60_000, tag, text = seconds) }
        val frames = List(6) { if (it > 0) advance(10_000); picture() }
        save("minute", frames)
        assertFalse(frames[1].sameAs(frames[2]))
    }

    @Test
    fun `fills counterclockwise over the total time`() {
        setContent {
            TickTock(
                NOW + 60_000, tag, startTime = NOW, isCounterClockwise = true, text = seconds,
                textStyle = TextStyle(color = Color.LightGray), middleColor = Color.DarkGray,
                ringThickness = 10.dp, dotRadius = 10.dp,
            )
        }
        save("counterclockwise", List(6) { if (it > 0) advance(10_000); picture() })
    }

    @Test
    fun `ends at zero`() {
        setContent { TickTock(NOW + 1_000, tag, text = seconds) }
        advance(1_200)
        assertEquals(0L, asked.last())
        val size = asked.size
        advance(1_000)
        assertEquals(size, asked.size)
        assertEquals("00m 00s", spoken())
    }

    @Test
    fun `an end time in the past shows zero`() {
        setContent { TickTock(NOW - 1_000, tag, text = seconds) }
        advance(100)
        assertEquals("00m 00s", spoken())
    }

    @Test
    fun `stops and continues with the time that is left`() {
        var isRunning by mutableStateOf(true)
        setContent { TickTock(NOW + 60_000, tag, isRunning = isRunning, text = seconds) }
        advance(5_000)
        isRunning = false
        advance(100)
        val stopped = picture()
        val text = spoken()
        advance(5_000)
        assertTrue(stopped.sameAs(picture()))
        assertEquals(text, spoken())
        isRunning = true
        advance(100)
        assertEquals("00m 49s", spoken())
        assertFalse(stopped.sameAs(picture()))
    }

    @Test
    fun `changing the clock does not change the countdown`() {
        setContent { TickTock(NOW + 60_000, tag, text = seconds) }
        advance(100)
        elapsed += 3_600_000
        advance(1_000)
        assertEquals("00m 58s", spoken())
    }

    @Test
    fun `what is drawn only changes when it looks different`() {
        val day = 24 * 3_600_000L
        val dial = TickTockDial(day, isCounterClockwise = false)
        val state = TickTockState(day, seconds).apply { ringRadius = SIZE / 2f }
        var changes = 0
        rule.setContent {
            LaunchedEffect(Unit) { state.run(dial, day) }
            LaunchedEffect(Unit) {
                snapshotFlow { state.text to state.ringRemaining }.collect { changes++ }
            }
        }
        advance(100)
        asked.clear()
        changes = 0
        advance(10_000)
        // The text, and nothing else, changes once a second.
        assertTrue("${asked.size}", asked.size in 80..130)
        assertTrue("$changes", changes in 10..11)
    }

    @Test
    fun `shows a new text function at once`() {
        var unit by mutableStateOf("s")
        setContent { TickTock(NOW - 1, tag, text = { "$it$unit" }) }
        assertEquals("0s", spoken())
        unit = "x"
        advance(50)
        assertEquals("0x", spoken())
    }

    @Test
    fun `screen readers get the time when there is no text`() {
        setContent { TickTock(NOW + 65_000, tag) }
        advance(500)
        assertEquals("01:04", spoken())
    }

    @Test
    fun `has the natural size of the view`() {
        setContent(Constraints(maxWidth = 1000)) { TickTock(NOW, tag) }
        val size = rule.onNodeWithTag("ticktock").fetchSemanticsNode().size
        assertEquals(424 to 424, size.width to size.height)
    }

    @Test
    fun `is as high as it is wide`() {
        setContent(Constraints(minWidth = 700, maxWidth = 700)) { TickTock(NOW, tag) }
        val size = rule.onNodeWithTag("ticktock").fetchSemanticsNode().size
        assertEquals(700 to 700, size.width to size.height)
    }
}
