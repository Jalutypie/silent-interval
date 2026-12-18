package com.silentinterval.timer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Shared state: the screen reads it, the service writes it. Survives rotation. */
object TimerState {
    val durations = mutableStateListOf("10", "30", "10")
    var useSeconds by mutableStateOf(false)

    var running by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var plan by mutableStateOf(listOf<Int>()) // seconds per interval
    var currentIndex by mutableIntStateOf(0)
    var remaining by mutableIntStateOf(0)
}
