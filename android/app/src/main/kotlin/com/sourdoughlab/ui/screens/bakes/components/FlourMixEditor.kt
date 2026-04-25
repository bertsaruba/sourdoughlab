package com.sourdoughlab.ui.screens.bakes.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sourdoughlab.data.db.entity.FlourEntry

private val SUGGESTED_TYPES = listOf(
    "Bread", "Whole wheat", "Rye", "Spelt", "T65", "T80", "Einkorn", "Durum",
)

/**
 * Stateless editor for a per-type flour breakdown. Parent owns [entries] and is
 * called back via [onChange] for any add/edit/remove. Total grams shows live.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlourMixEditor(
    entries: List<FlourEntry>,
    onChange: (List<FlourEntry>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = entries.sumOf { it.grams }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SUGGESTED_TYPES.forEach { type ->
                AssistChip(
                    onClick = { onChange(entries + FlourEntry(type, 0)) },
                    label = { Text("+ $type") },
                )
            }
            AssistChip(
                onClick = { onChange(entries + FlourEntry("", 0)) },
                label = { Text("+ Custom") },
            )
        }

        entries.forEachIndexed { i, entry ->
            FlourRow(
                entry = entry,
                onChange = { updated -> onChange(entries.replaceAt(i, updated)) },
                onRemove = { onChange(entries.removeAtIndex(i)) },
            )
        }

        Text(
            "Total flour: ${total} g",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlourRow(
    entry: FlourEntry,
    onChange: (FlourEntry) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = entry.type,
            onValueChange = { onChange(entry.copy(type = it)) },
            label = { Text("Type") },
            singleLine = true,
            modifier = Modifier.weight(1.6f),
        )
        OutlinedTextField(
            value = if (entry.grams == 0) "" else entry.grams.toString(),
            onValueChange = { v ->
                val g = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                onChange(entry.copy(grams = g))
            },
            label = { Text("g") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(96.dp),
        )
        IconButton(onClick = onRemove) {
            Icon(Icons.Default.Close, contentDescription = "Remove ${entry.type}")
        }
    }
}

private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> =
    toMutableList().also { it[index] = value }

private fun <T> List<T>.removeAtIndex(index: Int): List<T> =
    toMutableList().also { it.removeAt(index) }
