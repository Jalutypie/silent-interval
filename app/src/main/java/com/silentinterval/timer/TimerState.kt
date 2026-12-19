package com.silentinterval.timer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** A saved set of every setting. */
data class Preset(
    val name: String,
    val durations: List<String>,
    val useSeconds: Boolean,
    val darkMode: Boolean,
    val loud: Boolean,
    val loop: Boolean
)

/** Shared state: the screen reads it, the service writes it. Survives rotation. */
object TimerState {
    // Current settings
    val durations = mutableStateListOf("10", "30", "10")
    var useSeconds by mutableStateOf(false)
    var darkMode by mutableStateOf(false)
    var loud by mutableStateOf(false)
    var loop by mutableStateOf(false)
    var keepAwake by mutableStateOf(true)
    var inMiniWindow by mutableStateOf(false)

    // Presets
    val presets = mutableStateListOf<Preset>()
    var selectedPreset by mutableStateOf<String?>(null)

    // Running state
    var running by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var plan by mutableStateOf(listOf<Int>()) // seconds per interval
    var currentIndex by mutableIntStateOf(0)
    var remaining by mutableIntStateOf(0)
    var round by mutableIntStateOf(1)

    // Keypad editing state
    var selected by mutableIntStateOf(0)
    var replaceNext by mutableStateOf(true) // next digit replaces the old value

    private var appContext: Context? = null
    private var loaded = false

    // ---------- saving and loading ----------

    fun load(context: Context, systemIsDark: Boolean) {
        appContext = context.applicationContext
        if (loaded) return
        loaded = true

        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        darkMode = p.getBoolean("dark", systemIsDark)
        loud = p.getBoolean("loud", false)
        loop = p.getBoolean("loop", false)
        useSeconds = p.getBoolean("seconds", false)
        keepAwake = p.getBoolean("awake", true)

        p.getString("durations", null)?.let { saved ->
            durations.clear()
            durations.addAll(saved.split(","))
        }

        presets.clear()
        presets.addAll(presetsFromJson(p.getString("presets", "[]") ?: "[]"))

        val sel = p.getString("selectedPreset", "") ?: ""
        selectedPreset = sel.takeIf { n -> presets.any { it.name == n } }
    }

    /** Writes everything to the phone. Called after every change. */
    fun persist() {
        val ctx = appContext ?: return
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putBoolean("dark", darkMode)
            .putBoolean("loud", loud)
            .putBoolean("loop", loop)
            .putBoolean("seconds", useSeconds)
            .putBoolean("awake", keepAwake)
            .putString("durations", durations.joinToString(","))
            .putString("presets", presetsToJson())
            .putString("selectedPreset", selectedPreset ?: "")
            .apply()
    }

    private fun presetsToJson(): String {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("durations", JSONArray(p.durations))
                    put("seconds", p.useSeconds)
                    put("dark", p.darkMode)
                    put("loud", p.loud)
                    put("loop", p.loop)
                }
            )
        }
        return arr.toString()
    }

    private fun presetsFromJson(text: String): List<Preset> {
        val out = mutableListOf<Preset>()
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val d = o.getJSONArray("durations")
                out.add(
                    Preset(
                        name = o.getString("name"),
                        durations = List(d.length()) { d.getString(it) },
                        useSeconds = o.optBoolean("seconds", false),
                        darkMode = o.optBoolean("dark", false),
                        loud = o.optBoolean("loud", false),
                        loop = o.optBoolean("loop", false)
                    )
                )
            }
        } catch (e: Exception) {
            // A damaged preset list is ignored rather than crashing the app.
        }
        return out
    }

    // ---------- presets ----------

    fun snapshot(name: String) =
        Preset(name, durations.toList(), useSeconds, darkMode, loud, loop)

    /** True when the current settings differ from the selected preset. */
    fun isModified(): Boolean {
        val sel = presets.find { it.name == selectedPreset } ?: return false
        return snapshot(sel.name) != sel
    }

    fun applyPreset(p: Preset) {
        durations.clear()
        durations.addAll(if (p.durations.isEmpty()) listOf("10") else p.durations)
        useSeconds = p.useSeconds
        darkMode = p.darkMode
        loud = p.loud
        loop = p.loop
        selectedPreset = p.name
        select(0)
        persist()
    }

    fun saveToSelected() {
        val name = selectedPreset ?: return
        val i = presets.indexOfFirst { it.name == name }
        if (i >= 0) {
            presets[i] = snapshot(name)
            persist()
        }
    }

    fun saveAsNew(rawName: String) {
        val name = rawName.trim().ifEmpty { nextPresetName() }
        val p = snapshot(name)
        val i = presets.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (i >= 0) presets[i] = p else presets.add(p)
        selectedPreset = name
        persist()
    }

    fun deleteSelected() {
        val name = selectedPreset ?: return
        presets.removeAll { it.name == name }
        selectedPreset = null
        persist()
    }

    fun nextPresetName(): String {
        var n = presets.size + 1
        while (presets.any { it.name.equals("Preset $n", ignoreCase = true) }) n++
        return "Preset $n"
    }

    // ---------- keypad ----------

    fun select(index: Int) {
        selected = index
        replaceNext = true
    }

    fun pressDigit(digit: String) {
        val i = selected.coerceIn(0, durations.lastIndex)
        val old = if (replaceNext) "" else durations[i]
        durations[i] = (old + digit).trimStart('0').take(4)
        replaceNext = false
        persist()
    }

    fun pressDelete() {
        val i = selected.coerceIn(0, durations.lastIndex)
        durations[i] = durations[i].dropLast(1)
        replaceNext = false
        persist()
    }

    fun pressNext() {
        if (selected < durations.lastIndex) select(selected + 1)
    }

    fun addInterval() {
        durations.add("10")
        select(durations.lastIndex)
        persist()
    }

    fun remove(index: Int) {
        if (durations.size > 1) {
            durations.removeAt(index)
            select(selected.coerceIn(0, durations.lastIndex))
            persist()
        }
    }
}
