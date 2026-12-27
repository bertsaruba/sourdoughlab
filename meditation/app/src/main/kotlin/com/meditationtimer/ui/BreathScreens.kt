package com.meditationtimer.ui

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditationtimer.BreathViewModel
import com.meditationtimer.breath.BreathPattern
import com.meditationtimer.breath.BreathRun
import com.meditationtimer.breath.BreathSettings
import com.meditationtimer.breath.BreathState
import com.meditationtimer.breath.circleFraction
import com.meditationtimer.breath.cyclesFor
import com.meditationtimer.timer.Ambient
import com.meditationtimer.timer.TONE_FREQUENCIES

private const val SAFETY_TEXT =
    "Breathe softly and never strain. Set a hold to 0 to skip it. If you feel dizzy, short of breath, " +
        "or your heart races or flutters, stop and breathe normally. Do not use this while driving or in water."

private val PRESETS = listOf("Reset" to BreathPattern.RESET, "Gentle, no holds" to BreathPattern.GENTLE)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BreathSetupScreen(viewModel: BreathViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pattern = settings.pattern
    var showSafety by rememberSaveable { mutableStateOf(false) }
    // True when the safety text is being shown as the gate before the very first session.
    var startAfterSafety by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Vagus Res(e)t", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { startAfterSafety = false; showSafety = true }) { Text("ⓘ Info") }
        }

        Section("Pattern") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { (name, preset) ->
                    FilterChip(
                        selected = pattern == preset,
                        onClick = { viewModel.update { it.withPattern(preset) } },
                        label = { Text("$name ${preset.label}") },
                    )
                }
                if (PRESETS.none { it.second == pattern }) {
                    FilterChip(selected = true, onClick = {}, label = { Text("Custom ${pattern.label}") })
                }
            }
            SecondsRow("In", settings.inS, BreathSettings.IN_RANGE) { v -> viewModel.update { it.copy(inS = v) } }
            SecondsRow("Hold after in", settings.holdInS, BreathSettings.HOLD_RANGE) { v ->
                viewModel.update { it.copy(holdInS = v) }
            }
            SecondsRow("Out", settings.outS, BreathSettings.OUT_RANGE) { v -> viewModel.update { it.copy(outS = v) } }
            SecondsRow("Hold after out", settings.holdOutS, BreathSettings.HOLD_RANGE) { v ->
                viewModel.update { it.copy(holdOutS = v) }
            }
        }

        Section("Session length") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BreathSettings.LENGTHS.forEach { minutes ->
                    FilterChip(
                        selected = settings.minutes == minutes,
                        onClick = { viewModel.update { it.copy(minutes = minutes) } },
                        label = { Text("$minutes min") },
                    )
                }
            }
            val cycles = cyclesFor(settings.minutes, pattern)
            Text(
                "$cycles ${if (cycles == 1) "cycle" else "cycles"} of ${pattern.cycleMs / 1000} s, " +
                    "${clock(cycles * pattern.cycleMs)} in total",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Section("Sound") {
            SwitchRow("Spoken cues", settings.spokenCues) { v -> viewModel.update { it.copy(spokenCues = v) } }
            SwitchRow("Spoken counts", settings.spokenCounts) { v -> viewModel.update { it.copy(spokenCounts = v) } }
            VolumeRow("Breath sound volume", settings.breathVolume) { v -> viewModel.update { it.copy(breathVolume = v) } }
            VolumeRow("Voice volume", settings.voiceVolume) { v -> viewModel.update { it.copy(voiceVolume = v) } }
            SwitchRow("Vibrate on phase change", settings.vibrate) { v -> viewModel.update { it.copy(vibrate = v) } }
        }

        Section("Ambient sounds") {
            AmbientPicker(
                selected = settings.ambient,
                volume = settings.ambientVolume,
                onToggle = { sound ->
                    viewModel.update { it.copy(ambient = if (sound in it.ambient) it.ambient - sound else it.ambient + sound) }
                },
                onVolume = { v -> viewModel.update { it.copy(ambientVolume = v) } },
            )
        }

        Section("Background tone") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(0) + TONE_FREQUENCIES).forEach { hz ->
                    FilterChip(
                        selected = settings.toneHz == hz,
                        onClick = { viewModel.update { it.copy(toneHz = hz) } },
                        label = { Text(if (hz == 0) "Off" else "$hz Hz") },
                    )
                }
            }
            if (settings.toneHz != 0) {
                VolumeRow("Tone volume", settings.toneVolume) { v -> viewModel.update { it.copy(toneVolume = v) } }
            }
        }

        Button(
            onClick = {
                if (viewModel.safetyShown) viewModel.start() else { startAfterSafety = true; showSafety = true }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("Start", fontSize = 18.sp)
        }
    }

    if (showSafety) {
        AlertDialog(
            onDismissRequest = { showSafety = false },
            title = { Text("Before you start") },
            text = { Text(SAFETY_TEXT) },
            confirmButton = {
                TextButton(onClick = {
                    showSafety = false
                    if (startAfterSafety) viewModel.start()
                }) { Text(if (startAfterSafety) "Start" else "OK") }
            },
            dismissButton = if (startAfterSafety) {
                { TextButton(onClick = { showSafety = false }) { Text("Not now") } }
            } else null,
        )
    }
}

/** Chips to mix any of the ambient sounds, with one volume for the mix. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmbientPicker(
    selected: Set<Ambient>,
    volume: Int,
    onToggle: (Ambient) -> Unit,
    onVolume: (Int) -> Unit,
    centered: Boolean = false,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        Ambient.entries.forEach { sound ->
            FilterChip(selected = sound in selected, onClick = { onToggle(sound) }, label = { Text(sound.label) })
        }
    }
    if (selected.isNotEmpty()) VolumeRow("Ambient volume", volume, onVolume)
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun SecondsRow(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        FilledTonalButton(onClick = { onChange(value - 1) }, enabled = value > range.first) { Text("−", fontSize = 20.sp) }
        Text(
            if (value == 0) "skip" else "$value s",
            Modifier.width(64.dp),
            textAlign = TextAlign.Center,
            fontSize = 18.sp,
        )
        FilledTonalButton(onClick = { onChange(value + 1) }, enabled = value < range.last) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun VolumeRow(label: String, percent: Int, onChange: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f))
            Text("$percent%", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange((it / 5).toInt() * 5) },
            valueRange = 0f..100f,
            steps = 19,
        )
    }
}

@Composable
fun BreathSessionScreen(state: BreathState, viewModel: BreathViewModel) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Vagus Res(e)t", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (state) {
            is BreathState.Active -> ActiveSession(state.run, viewModel)
            BreathState.Finished -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Rest", fontSize = 56.sp, fontWeight = FontWeight.Light)
                    Text("Session complete", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = viewModel::done, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Done") }
            }
            else -> {
                Text("Preparing…", fontSize = 28.sp, fontWeight = FontWeight.Light)
                OutlinedButton(onClick = viewModel::stop) { Text("Cancel") }
            }
        }
    }
}

/** What the text on screen shows; it only changes once a second, unlike the circle. */
private data class Readout(val word: String, val second: Int?, val remainingMs: Long)

@Composable
private fun ActiveSession(run: BreathRun, viewModel: BreathViewModel) {
    val context = LocalContext.current
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    // The same monotonic clock the audio runs on, sampled once per frame.
    val now = produceState(SystemClock.elapsedRealtime()) {
        while (true) withFrameMillis { value = SystemClock.elapsedRealtime() }
    }
    fun position() = run.pattern.positionAt(run.elapsedMs(now.value).coerceAtMost(run.totalMs - 1))

    val readout by remember(run) {
        derivedStateOf {
            val elapsed = run.elapsedMs(now.value)
            val remaining = ((run.totalMs - elapsed + 999) / 1000) * 1000
            if (run.paused) Readout("Paused", null, remaining)
            else position().let { Readout(it.phase.word, it.second, remaining) }
        }
    }

    Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(300.dp)
                .graphicsLayer {
                    val fraction = if (reducedMotion) 0.5f else circleFraction(position())
                    val scale = 0.45f + 0.55f * fraction
                    scaleX = scale
                    scaleY = scale
                }
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(readout.word, fontSize = 56.sp, fontWeight = FontWeight.Light)
            Text(readout.second?.toString() ?: " ", fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "${clock(readout.remainingMs)} remaining",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (run.paused) {
                Button(onClick = viewModel::resume, modifier = Modifier.width(140.dp)) { Text("Resume") }
            } else {
                FilledTonalButton(onClick = viewModel::pause, modifier = Modifier.width(140.dp)) { Text("Pause") }
            }
            OutlinedButton(onClick = viewModel::stop, modifier = Modifier.width(140.dp)) { Text("Stop") }
        }
    }
}
