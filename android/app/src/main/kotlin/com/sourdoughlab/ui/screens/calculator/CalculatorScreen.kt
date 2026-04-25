package com.sourdoughlab.ui.screens.calculator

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Recipe scaling calculator.
 *
 * Inputs:  total flour (g), hydration %, salt %, inoculation %, starter hydration %.
 * Outputs: water, salt, starter, and how much flour/water came from the starter
 *          (so the dough side stays accurate when you adjust starter hydration).
 *
 * Tropics defaults: 28°C water, 2% salt, 5% stiff (50%) starter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen() {
    var totalFlour by remember { mutableStateOf("500") }
    var hydration by remember { mutableStateOf("70") }
    var saltPct by remember { mutableStateOf("2") }
    var inoculation by remember { mutableStateOf("5") }
    var starterHydration by remember { mutableStateOf("50") }

    val tf = totalFlour.toDoubleOrNull() ?: 0.0
    val hyd = hydration.toDoubleOrNull() ?: 0.0
    val salt = saltPct.toDoubleOrNull() ?: 0.0
    val inoc = inoculation.toDoubleOrNull() ?: 0.0
    val sh = starterHydration.toDoubleOrNull() ?: 100.0

    val starterG = tf * (inoc / 100.0)
    // Starter contributes flour + water proportionally to its hydration.
    val starterFlourG = starterG / (1 + sh / 100.0)
    val starterWaterG = starterG - starterFlourG
    val doughFlourG = tf - starterFlourG
    val totalWaterTarget = tf * (hyd / 100.0)
    val doughWaterG = totalWaterTarget - starterWaterG
    val saltG = tf * (salt / 100.0)

    Scaffold(topBar = { TopAppBar(title = { Text("Recipe scaling") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            num("Total flour (g)", totalFlour) { totalFlour = it }
            num("Hydration (%)", hydration) { hydration = it }
            num("Salt (%)", saltPct) { saltPct = it }
            num("Inoculation (%)", inoculation) { inoculation = it }
            num("Starter hydration (%)", starterHydration) { starterHydration = it }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Mix", style = MaterialTheme.typography.titleLarge)
                    Text("Flour: ${doughFlourG.roundToInt()} g (dough) + ${starterFlourG.roundToInt()} g (in starter)")
                    Text("Water: ${doughWaterG.roundToInt()} g (dough) + ${starterWaterG.roundToInt()} g (in starter) — 28°C aanbevolen")
                    Text("Salt: ${saltG.roundToInt()} g")
                    Text("Starter: ${starterG.roundToInt()} g")
                }
            }

            Text(
                "Starter berekening neemt mee dat een stiff starter (50%) minder water meegeeft dan liquid (100%). " +
                    "Verlaag inoculatie tot 1–3% bij >28°C als je bulk wilt rekken.",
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
