package com.silentinterval.timer

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val systemIsDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        TimerState.load(this, systemIsDark)

        addOnPictureInPictureModeChangedListener { info ->
            TimerState.inMiniWindow = info.isInPictureInPictureMode
        }

        setContent {
            val dark = TimerState.darkMode
            val keepOn = TimerState.running && TimerState.keepAwake
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            MaterialTheme(colorScheme = if (dark) SilentDark else SilentLight) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen()
                }
            }
        }
    }

    /** Shrinks the app into a small floating window (picture-in-picture). */
    fun enterMiniWindow() {
        if (!TimerState.running) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, "Mini window is not supported on this phone", Toast.LENGTH_SHORT)
                .show()
            return
        }
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(1, 1))
                    .build()
            )
        } catch (e: IllegalStateException) {
            Toast.makeText(this, "Mini window is switched off for this app", Toast.LENGTH_LONG)
                .show()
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

    when {
        TimerState.inMiniWindow -> MiniScreen()
        TimerState.running -> RunningScreen()
        else -> SetupScreen()
    }
}

@Composable
fun MiniScreen() {
    val plan = TimerState.plan
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (TimerState.running) {
            Text(formatTime(TimerState.remaining), fontSize = 40.sp)
            val position = "${TimerState.currentIndex + 1}/${plan.size}"
            Text(
                if (TimerState.loop) "R${TimerState.round} · $position" else position,
                style = MaterialTheme.typography.labelLarge
            )
        } else {
            Text(
                if (TimerState.finished) "Done" else "Stopped",
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}

@Composable
fun RunningScreen() {
    val context = LocalContext.current
    val plan = TimerState.plan
    val index = TimerState.currentIndex
    val next: Int? = when {
        index + 1 < plan.size -> plan[index + 1]
        TimerState.loop && plan.isNotEmpty() -> plan[0]
        else -> null
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val heading = if (TimerState.loop) {
            "Round ${TimerState.round} · Interval ${index + 1} of ${plan.size}"
        } else {
            "Interval ${index + 1} of ${plan.size}"
        }
        Text(heading, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        Text(formatTime(TimerState.remaining), fontSize = 72.sp)
        Spacer(Modifier.height(16.dp))
        if (next != null) {
            Text("Next: ${formatTime(next)}")
        }
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OptionToggle(
                if (TimerState.keepAwake) "Stay on" else "Auto-off",
                TimerState.keepAwake
            ) {
                TimerState.keepAwake = !TimerState.keepAwake
                TimerState.persist()
            }
            OutlinedButton(
                onClick = { (context as? MainActivity)?.enterMiniWindow() },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                contentPadding = PaddingValues(0.dp)
            ) { Text("Mini") }
            OutlinedButton(
                onClick = {
                    context.startService(
                        Intent(context, TimerService::class.java)
                            .setAction(TimerService.ACTION_STOP)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                contentPadding = PaddingValues(0.dp)
            ) { Text("Stop") }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (TimerState.keepAwake) "Screen stays on while the timer runs"
            else "Screen may turn off; the timer keeps running",
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
fun SetupScreen() {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (landscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IntervalList(Modifier.weight(1f).fillMaxHeight())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
            ) {
                Keypad()
                Spacer(Modifier.height(8.dp))
                StartButton()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            IntervalList(Modifier.weight(1f).fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Keypad()
            Spacer(Modifier.height(8.dp))
            StartButton()
        }
    }
}

@Composable
fun IntervalList(modifier: Modifier) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Text("Silent Interval", style = MaterialTheme.typography.headlineMedium)
        if (TimerState.finished) {
            Spacer(Modifier.height(8.dp))
            Text("All intervals done.")
        }
        Spacer(Modifier.height(12.dp))
        PresetBar()
        Spacer(Modifier.height(8.dp))
        OptionsRow()
        if (TimerState.loop) {
            Spacer(Modifier.height(4.dp))
            Text("Repeats until you press Stop", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = TimerState.useSeconds,
                onCheckedChange = {
                    TimerState.useSeconds = it
                    TimerState.persist()
                }
            )
            Spacer(Modifier.width(8.dp))
            Text("Seconds instead of minutes (for testing)")
        }
        Spacer(Modifier.height(8.dp))

        TimerState.durations.indices.forEach { index -> IntervalRow(index) }

        TextButton(onClick = { TimerState.addInterval() }) { Text("+ Add interval") }
    }
}

@Composable
fun PresetBar() {
    var menuOpen by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val selected = TimerState.presets.find { it.name == TimerState.selectedPreset }
    val label = when {
        selected == null -> "Presets"
        TimerState.isModified() -> "${selected.name} *"
        else -> selected.name
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { menuOpen = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("▾")
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (TimerState.presets.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No presets saved yet") },
                    onClick = {},
                    enabled = false
                )
            }
            TimerState.presets.forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.name) },
                    onClick = {
                        TimerState.applyPreset(p)
                        menuOpen = false
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Save as new preset…") },
                onClick = {
                    menuOpen = false
                    showNameDialog = true
                }
            )
            if (selected != null) {
                DropdownMenuItem(
                    text = { Text("Save changes to \"${selected.name}\"") },
                    onClick = {
                        TimerState.saveToSelected()
                        menuOpen = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete \"${selected.name}\"") },
                    onClick = {
                        menuOpen = false
                        showDeleteDialog = true
                    }
                )
            }
        }
    }

    if (showNameDialog) {
        var name by remember { mutableStateOf(TimerState.nextPresetName()) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Save preset") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    TimerState.saveAsNew(name)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog && selected != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete preset?") },
            text = { Text("\"${selected.name}\" will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    TimerState.deleteSelected()
                    showDeleteDialog = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun OptionsRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OptionToggle(if (TimerState.darkMode) "Dark" else "Light", TimerState.darkMode) {
            TimerState.darkMode = !TimerState.darkMode
            TimerState.persist()
        }
        OptionToggle(if (TimerState.loud) "Loud" else "Quiet", TimerState.loud) {
            TimerState.loud = !TimerState.loud
            TimerState.persist()
            ChimePlayer.play(TimerState.loud) // preview of the sound you just chose
        }
        OptionToggle(if (TimerState.loop) "Loop" else "Once", TimerState.loop) {
            TimerState.loop = !TimerState.loop
            TimerState.persist()
        }
    }
}

@Composable
fun RowScope.OptionToggle(label: String, on: Boolean, onClick: () -> Unit) {
    val mod = Modifier
        .weight(1f)
        .height(40.dp)
    if (on) {
        Button(onClick = onClick, modifier = mod, contentPadding = PaddingValues(0.dp)) {
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = mod, contentPadding = PaddingValues(0.dp)) {
            Text(label)
        }
    }
}

@Composable
fun IntervalRow(index: Int) {
    val isSelected = TimerState.selected == index
    val unit = if (TimerState.useSeconds) "sec" else "min"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { TimerState.select(index) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column {
                Text("Interval ${index + 1} ($unit)", style = MaterialTheme.typography.labelSmall)
                Text(
                    TimerState.durations[index].ifEmpty { "0" },
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        TextButton(
            onClick = { TimerState.remove(index) },
            enabled = TimerState.durations.size > 1
        ) { Text("Remove") }
    }
}

@Composable
fun RowScope.Key(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .height(44.dp),
        contentPadding = PaddingValues(0.dp)
    ) { Text(label, fontSize = 20.sp) }
}

@Composable
fun Keypad() {
    val digitRows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        digitRows.forEach { digits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                digits.forEach { d -> Key(d) { TimerState.pressDigit(d) } }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Key("Del") { TimerState.pressDelete() }
            Key("0") { TimerState.pressDigit("0") }
            Key("Next") { TimerState.pressNext() }
        }
    }
}

@Composable
fun StartButton() {
    val context = LocalContext.current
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
                    .putExtra(TimerService.EXTRA_LOOP, TimerState.loop)
                    .putExtra(TimerService.EXTRA_LOUD, TimerState.loud)
                ContextCompat.startForegroundService(context, intent)
            }
        },
        enabled = TimerState.durations.any { (it.toIntOrNull() ?: 0) > 0 },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Start") }
}
