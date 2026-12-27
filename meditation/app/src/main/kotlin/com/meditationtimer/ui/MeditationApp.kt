package com.meditationtimer.ui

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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditationtimer.BreathViewModel
import com.meditationtimer.MainViewModel
import com.meditationtimer.breath.BreathState
import com.meditationtimer.data.Mood
import com.meditationtimer.timer.GONG_INTERVAL_MS
import com.meditationtimer.timer.Phase
import com.meditationtimer.timer.TONE_FREQUENCIES

@Composable
fun MeditationApp(viewModel: MainViewModel, breathViewModel: BreathViewModel) {
    MeditationTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val phase by viewModel.phase.collectAsStateWithLifecycle()
            val breath by breathViewModel.state.collectAsStateWithLifecycle()
            val breathing = breath is BreathState.Preparing || breath is BreathState.Active
            if (phase is Phase.Countdown || phase is Phase.Running || breathing) KeepScreenOn()
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                if (breath != BreathState.Idle) {
                    BreathSessionScreen(breath, breathViewModel)
                } else when (val p = phase) {
                    Phase.Idle -> Home(viewModel, breathViewModel)
                    is Phase.Countdown -> CountdownScreen(p.secondsLeft, onCancel = viewModel::stop)
                    is Phase.Running -> RunningScreen(p, onEnd = viewModel::stop)
                    is Phase.Finished -> CheckOutScreen(
                        completed = p.completed,
                        onDone = { mood, note -> viewModel.checkOut(p.sessionId, mood, note) },
                    )
                }
            }
        }
    }
}

/** Stops the display from dimming and locking while this is in the composition. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Home(viewModel: MainViewModel, breathViewModel: BreathViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Timer") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Vagus Res(e)t") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Progress") })
        }
        when (tab) {
            0 -> SetupScreen(viewModel)
            1 -> BreathSetupScreen(breathViewModel)
            else -> ProgressScreen(viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupScreen(viewModel: MainViewModel) {
    val minutes by viewModel.minutes.collectAsStateWithLifecycle()
    val countdown by viewModel.countdown.collectAsStateWithLifecycle()
    val toneHz by viewModel.toneHz.collectAsStateWithLifecycle()
    val toneVolume by viewModel.toneVolume.collectAsStateWithLifecycle()
    val ambient by viewModel.ambient.collectAsStateWithLifecycle()
    val ambientVolume by viewModel.ambientVolume.collectAsStateWithLifecycle()
    var moodName by rememberSaveable { mutableStateOf<String?>(null) }
    val mood = Mood.fromName(moodName)
    var note by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Stepper(
            title = "Meditation",
            value = "$minutes",
            unit = "minutes",
            large = true,
            onMinus = { viewModel.changeMinutes(-MainViewModel.STEP_MINUTES) },
            onPlus = { viewModel.changeMinutes(MainViewModel.STEP_MINUTES) },
            minusEnabled = minutes > MainViewModel.MIN_MINUTES,
            plusEnabled = minutes < MainViewModel.MAX_MINUTES,
        )
        Stepper(
            title = "Countdown before the first gong",
            value = "$countdown",
            unit = "seconds",
            large = false,
            onMinus = { viewModel.changeCountdown(-MainViewModel.STEP_COUNTDOWN) },
            onPlus = { viewModel.changeCountdown(MainViewModel.STEP_COUNTDOWN) },
            minusEnabled = countdown > 0,
            plusEnabled = countdown < MainViewModel.MAX_COUNTDOWN,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Ambient sounds",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AmbientPicker(
                selected = ambient,
                volume = ambientVolume,
                onToggle = viewModel::toggleAmbient,
                onVolume = viewModel::setAmbientVolume,
                centered = true,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Background tone",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                (listOf(0) + TONE_FREQUENCIES).forEach { hz ->
                    FilterChip(
                        selected = toneHz == hz,
                        onClick = { viewModel.setToneHz(hz) },
                        label = { Text(if (hz == 0) "Off" else "$hz Hz") },
                    )
                }
            }
            if (toneHz != 0) {
                Text(
                    "Volume $toneVolume%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = toneVolume.toFloat(),
                    onValueChange = { viewModel.setToneVolume((it / 5).toInt() * 5) },
                    valueRange = 0f..100f,
                    steps = 19,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MoodPicker(title = "Check in: how do you feel?", selected = mood, onSelect = { moodName = it.name })
            NoteField(note, onChange = { note = it })
        }
        Button(
            onClick = {
                mood?.let { viewModel.start(it, note) }
                note = ""
            },
            enabled = mood != null,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(if (mood == null) "Check in to start" else "Start", fontSize = 18.sp)
        }
        Text(
            "A gong sounds at the start, every 5 minutes, and three times at the end.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Stepper(
    title: String,
    value: String,
    unit: String,
    large: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusEnabled: Boolean,
    plusEnabled: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = onMinus, enabled = minusEnabled) { Text("−", fontSize = 22.sp) }
            Column(Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, fontSize = if (large) 64.sp else 36.sp, fontWeight = FontWeight.Light)
                Text(unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = onPlus, enabled = plusEnabled) { Text("+", fontSize = 22.sp) }
        }
    }
}

@Composable
private fun MoodPicker(title: String, selected: Mood?, onSelect: (Mood) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Mood.entries.forEach { mood ->
            FilterChip(
                selected = mood == selected,
                onClick = { onSelect(mood) },
                label = {
                    Text(mood.label, Modifier.fillMaxWidth().padding(vertical = 10.dp), textAlign = TextAlign.Center)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun NoteField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Physical sensations, notes (optional)") },
        minLines = 2,
        maxLines = 6,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
}

@Composable
private fun CountdownScreen(secondsLeft: Int, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Settle in", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$secondsLeft", fontSize = 120.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(48.dp))
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun RunningScreen(phase: Phase.Running, onEnd: () -> Unit) {
    val remainingMs = (phase.totalMs - phase.elapsedMs).coerceAtLeast(0)
    val untilGongMs = minOf(remainingMs, GONG_INTERVAL_MS - phase.elapsedMs % GONG_INTERVAL_MS)
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { phase.elapsedMs.toFloat() / phase.totalMs },
                modifier = Modifier.size(280.dp),
                strokeWidth = 6.dp,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(clock(remainingMs), fontSize = 64.sp, fontWeight = FontWeight.Light)
                Text(
                    "next gong in ${clock(untilGongMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(56.dp))
        OutlinedButton(onClick = onEnd) { Text("End early") }
    }
}

@Composable
private fun CheckOutScreen(completed: Boolean, onDone: (Mood?, String) -> Unit) {
    var moodName by rememberSaveable { mutableStateOf<String?>(null) }
    val mood = Mood.fromName(moodName)
    var note by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            if (completed) "Session complete" else "Session ended early",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        MoodPicker(title = "Check out: how do you feel now?", selected = mood, onSelect = { moodName = it.name })
        NoteField(note, onChange = { note = it })
        Button(
            onClick = { onDone(mood, note) },
            enabled = mood != null,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("Save", fontSize = 18.sp)
        }
        // Skipping leaves the feeling empty but still keeps anything typed in the note.
        TextButton(onClick = { onDone(null, note) }) { Text("Skip") }
    }
}

/** Rounds up, so the display reaches 0:00 exactly when the gong sounds. */
internal fun clock(ms: Long): String {
    val totalSeconds = (ms + 999) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
