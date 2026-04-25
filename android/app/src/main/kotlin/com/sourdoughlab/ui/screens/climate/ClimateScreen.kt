package com.sourdoughlab.ui.screens.climate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.pow

/**
 * Climate compensation — Hendrik's rule of thumb: every +10°C roughly doubles
 * yeast activity (Q10 ≈ 2). We use 24°C / 5% inoculation / ~6h bulk as the
 * reference baseline and scale from there. This is a hint, not a guarantee —
 * Pattern Detection (Phase 3) will refine using real bake data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClimateScreen() {
    var ambientTemp by remember { mutableStateOf("28") }
    var inoculation by remember { mutableStateOf("5") }

    val temp = ambientTemp.toDoubleOrNull() ?: 24.0
    val inoc = inoculation.toDoubleOrNull() ?: 5.0

    // Reference: 24°C, 5% stiff inoc → ~6h bulk
    val tempFactor = 2.0.pow((temp - 24.0) / 10.0)
    val inocFactor = inoc / 5.0
    val bulkHours = 6.0 / (tempFactor * inocFactor)

    val advisedInoc = when {
        temp >= 30 -> "1–3%"
        temp >= 26 -> "3–5%"
        temp >= 22 -> "5–8%"
        else -> "8–15%"
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Climate compensation") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            num("Kamertemperatuur (°C)", ambientTemp) { ambientTemp = it }
            num("Inoculatie (%)", inoculation) { inoculation = it }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Estimate", style = MaterialTheme.typography.titleLarge)
                    Text("Bulk fermentation: ~${"%.1f".format(bulkHours)} h")
                    Text("Aanbevolen inoculatie bij ${temp.toInt()}°C: $advisedInoc (stiff)")
                }
            }

            Text(
                "Q10 ≈ 2: per +10°C verdubbelt yeast-activity. Bij 28°C zijn de meeste " +
                    "Europese recepten 2× te snel — verlaag inoculatie of accepteer kortere bulk.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun num(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
