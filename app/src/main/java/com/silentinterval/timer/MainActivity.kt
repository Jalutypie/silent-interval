
package com.silentinterval.timer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class IntervalItem(
    val id: Int,
    val minutes: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                SilentIntervalScreen()
            }
        }
    }
}

@Composable
fun SilentIntervalScreen() {

    val intervals = remember {
        mutableStateListOf(
            IntervalItem(1, "10"),
            IntervalItem(2, "30"),
            IntervalItem(3, "10")
        )
    }

    var nextId by remember { mutableIntStateOf(4) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var hasStarted by remember { mutableStateOf(false) }

    val validIntervals = intervals.mapNotNull {
        it.minutes.toIntOrNull()?.takeIf { value -> value > 0 }
    }

    val canStart = validIntervals.size == intervals.size &&
            intervals.isNotEmpty()

    LaunchedEffect(isRunning) {
        while (isRunning) {
            delay(1000L)

            if (remainingSeconds > 1) {
                remainingSeconds--
            } else {
                if (currentIndex < intervals.lastIndex) {
                    currentIndex++
                    remainingSeconds =
                        (intervals[currentIndex].minutes.toIntOrNull() ?: 1) * 60
                } else {
                    remainingSeconds = 0
                    isRunning = false
                    hasStarted = false
                }
            }
        }
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "Silent Interval",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text("Your personal interval timer")

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = if (hasStarted)
                "Interval ${currentIndex + 1} of ${intervals.size}"
            else "Ready",
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "%02d:%02d".format(minutes, seconds),
            fontSize = 64.sp,
            fontWeight = FontWeight.Light
        )

        Spacer(modifier = Modifier.height(24.dp))

        HorizontalDivider()

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your intervals",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(
                intervals,
                key = { _, item -> item.id }
            ) { index, item ->

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        text = "${index + 1}.",
                        modifier = Modifier.width(35.dp),
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = item.minutes,
                        onValueChange = { newValue ->
                            if (!hasStarted &&
                                newValue.all { it.isDigit() } &&
                                newValue.length <= 4
                            ) {
                                intervals[index] =
                                    item.copy(minutes = newValue)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        enabled = !hasStarted
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = {
                            intervals.removeAt(index)
                        },
                        enabled = !hasStarted && intervals.size > 1
                    ) {
                        Text("−")
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                intervals.add(
                    IntervalItem(nextId++, "5")
                )
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !hasStarted
        ) {
            Text("+ Add interval")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!hasStarted) {
            Button(
                onClick = {
                    currentIndex = 0
                    remainingSeconds =
                        validIntervals.first() * 60
                    hasStarted = true
                    isRunning = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = canStart
            ) {
                Text("START", fontSize = 18.sp)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Button(
                    onClick = {
                        isRunning = !isRunning
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isRunning) "PAUSE" else "RESUME")
                }

                OutlinedButton(
                    onClick = {
                        isRunning = false
                        hasStarted = false
                        currentIndex = 0
                        remainingSeconds = 0
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("STOP")
                }
            }
        }
    }
}

