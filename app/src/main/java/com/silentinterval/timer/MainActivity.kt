package com.silentinterval.timer

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Temporary: keeps the screen on while we test. Will be replaced by a background service.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen()
                }
            }
        }
    }
}

fun formatTime(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%02d:%02d".format(m, s)
}

@Composable
fun HomeScreen() {
    val durations = remember { mutableStateListOf("10", "30", "10") }
    var useSeconds by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf(listOf<Int>()) } // seconds per interval
    var currentIndex by remember { mutableIntStateOf(0) }
    var remaining by remember { mutableIntStateOf(0) }

    // The timer: runs through all intervals after a single press of Start.
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        for (i in plan.indices) {
            currentIndex = i
            val end = SystemClock.elapsedRealtime() + plan[i] * 1000L
            while (true) {
                val left = ((end - SystemClock.elapsedRealtime() + 999) / 1000).toInt()
                remaining = left.coerceAtLeast(0)
                if (left <= 0) break
                delay(200)
            }
        ChimePlayer.play()
        }
        running = false
        finished = true
    }

    if (running) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Interval ${currentIndex + 1} of ${plan.size}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(16.dp))
            Text(formatTime(remaining), fontSize = 72.sp)
            Spacer(Modifier.height(16.dp))
            if (currentIndex + 1 < plan.size) {
                Text("Next: ${formatTime(plan[currentIndex + 1])}")
            }
            Spacer(Modifier.height(32.dp))
            OutlinedButton(onClick = { running = false }) { Text("Stop") }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            Text("Silent Interval", style = MaterialTheme.typography.headlineMedium)
            if (finished) {
                Spacer(Modifier.height(8.dp))
                Text("All intervals done.")
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = useSeconds, onCheckedChange = { useSeconds = it })
                Spacer(Modifier.width(8.dp))
                Text("Seconds instead of minutes (for testing)")
            }
            Spacer(Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                durations.forEachIndexed { index, value ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { durations[index] = it.filter(Char::isDigit).take(4) },
                            label = {
                                Text("Interval ${index + 1} (${if (useSeconds) "sec" else "min"})")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { durations.removeAt(index) },
                            enabled = durations.size > 1
                        ) { Text("Remove") }
                    }
                }
                TextButton(onClick = { durations.add("10") }) { Text("+ Add interval") }
                TextButton(onClick = { ChimePlayer.play() }) { Text("Test chime") }
            }

            Button(
                onClick = {
                    val unit = if (useSeconds) 1 else 60
                    plan = durations
                        .mapNotNull { it.toIntOrNull() }
                        .filter { it > 0 }
                        .map { it * unit }
                    if (plan.isNotEmpty()) {
                        finished = false
                        running = true
                    }
                },
                enabled = durations.any { (it.toIntOrNull() ?: 0) > 0 },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start") }
        }
    }
}
