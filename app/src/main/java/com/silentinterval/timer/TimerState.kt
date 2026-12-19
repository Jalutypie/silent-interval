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

    // Keypad editing state
    var selected by mutableIntStateOf(0)
    var replaceNext by mutableStateOf(true) // next digit replaces the old value

    fun select(index: Int) {
        selected = index
        replaceNext = true
    }

    fun pressDigit(digit: String) {
        val i = selected.coerceIn(0, durations.lastIndex)
        val old = if (replaceNext) "" else durations[i]
        durations[i] = (old + digit).trimStart('0').take(4)
        replaceNext = false
    }

    fun pressDelete() {
        val i = selected.coerceIn(0, durations.lastIndex)
        durations[i] = durations[i].dropLast(1)
        replaceNext = false
    }

    fun pressNext() {
        if (selected < durations.lastIndex) select(selected + 1)
    }

    fun addInterval() {
        durations.add("10")
        select(durations.lastIndex)
    }

    fun remove(index: Int) {
        if (durations.size > 1) {
            durations.removeAt(index)
            select(selected.coerceIn(0, durations.lastIndex))
        }
    }
}
