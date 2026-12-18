package com.silentinterval.timer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    val context = LocalContext.current

    // Android 13+ needs permission to show the timer notification.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (TimerState.running) {
        val plan = TimerState.plan
        val index = TimerState.currentIndex
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Interval ${index + 1} of ${plan.size}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(16.dp))
            Text(formatTime(TimerState.remaining), fontSize = 72.sp)
            Spacer(Modifier.height(16.dp))
            if (index + 1 < plan.size) {
                Text("Next: ${formatTime(plan[index + 1])}")
            }
            Spacer(Modifier.height(32.dp))
            OutlinedButton(onClick = {
                context.startService(
                    Intent(context, TimerService::class.java).setAction(TimerService.ACTION_STOP)
                )
            }) { Text("Stop") }
        }
        } else {
        val focusManager = LocalFocusManager.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Text("Silent Interval", style = MaterialTheme.typography.headlineMedium)
            if (TimerState.finished) {
                Spacer(Modifier.height(8.dp))
                Text("All intervals done.")
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = TimerState.useSeconds,
                    onCheckedChange = { TimerState.useSeconds = it }
                )
                Spacer(Modifier.width(8.dp))
                Text("Seconds instead of minutes (for testing)")
            }
            Spacer(Modifier.height(8.dp))

            TimerState.durations.forEachIndexed { index, value ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = {
                            TimerState.durations[index] = it.filter(Char::isDigit).take(4)
                        },
                        label = {
                            Text(
                                "Interval ${index + 1} (${if (TimerState.useSeconds) "sec" else "min"})"
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { TimerState.durations.removeAt(index) },
                        enabled = TimerState.durations.size > 1
                    ) { Text("Remove") }
                }
            }
            TextButton(onClick = { TimerState.durations.add("10") }) { Text("+ Add interval") }
            TextButton(onClick = { ChimePlayer.play() }) { Text("Test chime") }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val unit = if (TimerState.useSeconds) 1 else 60
                    val plan = TimerState.durations
                        .mapNotNull { it.toIntOrNull() }
                        .filter { it > 0 }
                        .map { it * unit }
                    if (plan.isNotEmpty()) {
                        val intent = Intent(context, TimerService::class.java)
                            .setAction(TimerService.ACTION_START)
                            .putExtra(TimerService.EXTRA_PLAN, plan.toIntArray())
                        ContextCompat.startForegroundService(context, intent)
                    }
                },
                enabled = TimerState.durations.any { (it.toIntOrNull() ?: 0) > 0 },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start") }
        }
    }
}
