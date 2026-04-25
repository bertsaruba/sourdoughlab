package com.sourdoughlab.ui.screens.vagus.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Log a Vagus feeding. Defaults reflect Bert's tropical setup:
 * stiff (50% hydration), 1:5:5 ratio, bread flour. Override per feed.
 */
@Composable
fun FeedingDialog(
    onDismiss: () -> Unit,
    onSave: (
        ratio: String, flourType: String, starterHydrationPct: Int,
        ambientTempC: Double?, waterTempC: Double?,
        activityScore: Int?, hoursToPeak: Double?, notes: String?,
    ) -> Unit,
) {
    var ratio by remember { mutableStateOf("1:5:5") }
    var flour by remember { mutableStateOf("bread flour") }
    var starterHydration by remember { mutableStateOf("50") }
    var ambient by remember { mutableStateOf("28") }
    var waterTemp by remember { mutableStateOf("28") }
    var activity by remember { mutableStateOf(7f) }
    var hoursToPeak by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vagus feeding") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = ratio, onValueChange = { ratio = it },
                    label = { Text("Ratio (starter:flour:water)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = flour, onValueChange = { flour = it },
                    label = { Text("Flour type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                num("Starter hydration (%)", starterHydration) { starterHydration = it }
                num("Ambient temp (°C)", ambient) { ambient = it }
                num("Water temp (°C)", waterTemp) { waterTemp = it }
                num("Hours to peak (optional)", hoursToPeak) { hoursToPeak = it }
                Text("Activity: ${activity.toInt()}/10")
                Slider(value = activity, onValueChange = { activity = it }, valueRange = 1f..10f, steps = 8)
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("Notes (smell, dome, bubbles)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                AssistChip(
                    onClick = { ratio = "1:5:5"; flour = "bread flour"; starterHydration = "50"; ambient = "28"; waterTemp = "28" },
                    label = { Text("Reset to stiff Vagus defaults") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    ratio, flour, starterHydration.toIntOrNull() ?: 50,
                    ambient.toDoubleOrNull(), waterTemp.toDoubleOrNull(),
                    activity.toInt(), hoursToPeak.toDoubleOrNull(),
                    notes.takeIf { it.isNotBlank() },
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun num(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
