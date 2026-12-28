package com.alimuzaffar.sample.ticktock

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.TickTockView
import com.alimuzaffar.lib.widgets.compose.TickTock
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MINUTE = 60_000L

class SampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    var now by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val restart = { now = System.currentTimeMillis() }
    val start = now - MINUTE
    val end = now + 4 * MINUTE + 5_000
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFCCCCCC))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText("Tap a countdown to start it again.")
        Title("Compose")
        ComposeTickTocks(start, end, restart)
        Title("Views")
        ViewTickTocks(start, end, restart)
    }
}

/** A countdown that takes one turn in all, and a clock with one turn every minute. */
@Composable
private fun ComposeTickTocks(start: Long, end: Long, onRestart: () -> Unit) {
    val clock = remember { DateFormat.getTimeInstance() }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        TickTock(
            endTime = end,
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .clickable(onClickLabel = "Restart", onClick = onRestart),
            startTime = start,
            text = ::formatRemaining,
        )
        TickTock(
            endTime = nextHour(end),
            modifier = Modifier.weight(1f),
            isCounterClockwise = true,
            text = { clock.format(Date()) },
            textStyle = TextStyle(color = Color(0xFFCCCCCC)),
            fillRingColor = colorResource(R.color.colorPrimary),
            middleColor = Color(0xFF333333),
        )
    }
}

/** The same from an XML layout, for apps that do not use Compose. */
@Composable
private fun ViewTickTocks(start: Long, end: Long, onRestart: () -> Unit) {
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            val clock = DateFormat.getTimeInstance()
            val parent = LayoutInflater.from(context).inflate(R.layout.view_ticktocks, null)
            parent.findViewById<TickTockView>(R.id.view_ticktock_countdown).apply {
                setOnTickListener(::formatRemaining)
                setOnClickListener { onRestart() }
            }
            parent.findViewById<TickTockView>(R.id.view_ticktock_countup).apply {
                setOnTickListener { clock.format(Date()) }
                start(calendar(nextHour(end)))
            }
            parent
        },
        update = { parent ->
            // The activity may be recreated after the end.
            if (end > System.currentTimeMillis()) {
                parent.findViewById<TickTockView>(R.id.view_ticktock_countdown)
                    .start(calendar(start), calendar(end))
            }
        },
    )
}

private fun formatRemaining(millis: Long): String {
    val seconds = millis / 1000
    return String.format(Locale.getDefault(), "%02dm %02ds", seconds / 60, seconds % 60)
}

/** A full hour in the future, so that the ring is at the top when a minute starts. */
private fun nextHour(time: Long): Long =
    calendar(maxOf(time, System.currentTimeMillis())).apply {
        add(Calendar.HOUR, 2)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun calendar(time: Long) = Calendar.getInstance().apply { timeInMillis = time }

@Composable
private fun Title(text: String) {
    BasicText(text, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold))
}
