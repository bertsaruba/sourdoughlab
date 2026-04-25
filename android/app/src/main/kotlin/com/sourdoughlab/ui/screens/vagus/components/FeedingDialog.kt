package com.sourdoughlab.ui.screens.vagus.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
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
import com.sourdoughlab.data.db.entity.StarterFeedingEntity

/**
 * Add or edit a Vagus feeding.
 *
 * - When [initial] is null → new feeding (timestamp = now, fields default to
 *   the tropical-stiff baseline).
 * - When [initial] is non-null → edit mode. Fields pre-populate, dialog title
 *   shows "Edit feeding", and a Delete button appears.
 *
 * The peak-time and activity score are typically filled in *later* after the
 * starter has actually peaked, so editing has to be cheap.
 */
@Composable
fun FeedingDialog(
    initial: StarterFeedingEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        ratio: String, flourType: String, starterHydrationPct: Int,
        ambientTempC: Double?, waterTempC: Double?,
        activityScore: Int?, hoursToPeak: Double?, notes: String?,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isEditing = initial != null

    var ratio by remember { mutableStateOf(initial?.ratio ?: "1:5:5") }
    var flour by remember { mutableStateOf(initial?.flourType ?: "bread flour") }
    var starterHydration by remember {
        mutableStateOf((initial?.starterHydrationPct ?: 50).toString())
    }
    var ambient by remember { mutableStateOf(initial?.ambientTempC?.toString() ?: "28") }
    var waterTemp by remember { mutableStateOf(initial?.waterTempC?.toString() ?: "28") }
    var activity by remember { mutableStateOf((initial?.activityScore ?: 7).toFloat()) }
    var activityKnown by remember { mutableStateOf(initial?.activityScore != null) }
    var hoursToPeak by remember {
        mutableStateOf(initial?.hoursToPeak?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "")
    }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit feeding" else "Vagus feeding") },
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
                num("Hours to peak (fill in later)", hoursToPeak) { hoursToPeak = it }

                Text(
                    if (activityKnown) "Activity: ${activity.toInt()}/10" else "Activity: not yet observed",
                    style = MaterialTheme.typography.titleSmall,
                )
                Slider(
                    value = activity,
                    onValueChange = { activity = it; activityKnown = true },
                    valueRange = 1f..10f, steps = 8,
                )

                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("Notes (smell, dome, bubbles)") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!isEditing) {
                    AssistChip(
                        onClick = {
                            ratio = "1:5:5"; flour = "bread flour"; starterHydration = "50"
                            ambient = "28"; waterTemp = "28"
                        },
                        label = { Text("Reset to stiff Vagus defaults") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    ratio, flour,
                    starterHydration.toIntOrNull() ?: 50,
                    ambient.toDoubleOrNull(), waterTemp.toDoubleOrNull(),
                    if (activityKnown) activity.toInt() else null,
                    hoursToPeak.toDoubleOrNull(),
                    notes.takeIf { it.isNotBlank() },
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            if (isEditing && onDelete != null) {
                TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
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
