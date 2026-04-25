package com.sourdoughlab.ui.screens.bakes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp

@Composable
fun ScoringDialog(
    initialOverall: Int?,
    initialCrust: Int?,
    initialCrumb: Int?,
    initialOvenSpring: Int?,
    initialTaste: Int?,
    initialNotes: String?,
    onDismiss: () -> Unit,
    onSave: (overall: Int, crust: Int, crumb: Int, ovenSpring: Int, taste: Int, notes: String?) -> Unit,
) {
    var overall by remember { mutableStateOf((initialOverall ?: 7).toFloat()) }
    var crust by remember { mutableStateOf((initialCrust ?: 7).toFloat()) }
    var crumb by remember { mutableStateOf((initialCrumb ?: 7).toFloat()) }
    var spring by remember { mutableStateOf((initialOvenSpring ?: 7).toFloat()) }
    var taste by remember { mutableStateOf((initialTaste ?: 7).toFloat()) }
    var notes by remember { mutableStateOf(initialNotes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Score this bake") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScoreSlider("Overall", overall) { overall = it }
                ScoreSlider("Crust", crust) { crust = it }
                ScoreSlider("Crumb", crumb) { crumb = it }
                ScoreSlider("Oven spring", spring) { spring = it }
                ScoreSlider("Taste", taste) { taste = it }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / lessons learned") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    overall.toInt(), crust.toInt(), crumb.toInt(),
                    spring.toInt(), taste.toInt(), notes.takeIf { it.isNotBlank() },
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ScoreSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column {
        Text("$label: ${value.toInt()}/10")
        Slider(value = value, onValueChange = onChange, valueRange = 1f..10f, steps = 8)
    }
}
