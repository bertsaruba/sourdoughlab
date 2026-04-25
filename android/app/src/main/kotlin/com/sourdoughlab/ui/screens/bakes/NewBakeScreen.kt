package com.sourdoughlab.ui.screens.bakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.ui.screens.bakes.components.FlourMixEditor
import com.sourdoughlab.ui.viewmodel.NewBakeViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewBakeScreen(onDone: () -> Unit) {
    val vm: NewBakeViewModel = appViewModel { it.newBake() }
    val scope = rememberCoroutineScope()

    // Recipe — flour mix is now structured
    var flourEntries by remember { mutableStateOf<List<FlourEntry>>(emptyList()) }
    var hydration by remember { mutableStateOf("70") }
    var saltPct by remember { mutableStateOf("2") }

    // Starter
    var starterType by remember { mutableStateOf(StarterType.STIFF) }
    var starterHydration by remember { mutableStateOf("50") }
    var inoculation by remember { mutableStateOf("5") }

    // Process
    var fermentolyseHours by remember { mutableStateOf("") }
    var bulkHours by remember { mutableStateOf("") }
    var shapeMethod by remember { mutableStateOf("") }
    var finalProofMinutes by remember { mutableStateOf("") }

    // Bake protocol
    var ovenTempC by remember { mutableStateOf("") }
    var bakeMinutes by remember { mutableStateOf("") }
    var dutchOven by remember { mutableStateOf(false) }

    // Climate & target
    var ambientTemp by remember { mutableStateOf("28") }
    var aliquotTarget by remember { mutableStateOf("50") }

    var notes by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New bake") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader("Flour mix")
            FlourMixEditor(
                entries = flourEntries,
                onChange = { flourEntries = it },
            )

            SectionHeader("Hydration & salt")
            NumField("Hydration (%)", hydration) { hydration = it }
            NumField("Salt (%)", saltPct) { saltPct = it }

            SectionHeader("Starter")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StarterType.values().forEach { type ->
                    FilterChip(
                        selected = starterType == type,
                        onClick = { starterType = type },
                        label = { Text(type.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            NumField("Starter hydration (%)", starterHydration) { starterHydration = it }
            NumField("Inoculation (%)", inoculation) { inoculation = it }

            SectionHeader("Process")
            NumField("Fermentolyse / autolyse (h, optional)", fermentolyseHours) { fermentolyseHours = it }
            NumField("Bulk fermentation (h)", bulkHours) { bulkHours = it }
            OutlinedTextField(
                value = shapeMethod, onValueChange = { shapeMethod = it },
                label = { Text("Shape (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            ShapeChips(current = shapeMethod, onPick = { shapeMethod = it })
            NumField("Final proof (min)", finalProofMinutes) { finalProofMinutes = it }

            SectionHeader("Bake protocol")
            NumField("Oven temp (°C)", ovenTempC) { ovenTempC = it }
            NumField("Bake time (min)", bakeMinutes) { bakeMinutes = it }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = dutchOven, onCheckedChange = { dutchOven = it })
                Text("Dutch oven")
            }

            SectionHeader("Climate & target")
            NumField("Ambient temp (°C)", ambientTemp) { ambientTemp = it }
            NumField("Aliquot target rise (%)", aliquotTarget) { aliquotTarget = it }
            AssistChip(
                onClick = {
                    flourEntries = listOf(
                        FlourEntry("Bread", 200),
                        FlourEntry("Whole wheat", 200),
                        FlourEntry("Rye", 100),
                    )
                    ambientTemp = "28"; inoculation = "5"; starterType = StarterType.STIFF
                    starterHydration = "50"; bulkHours = "7"; aliquotTarget = "50"
                    ovenTempC = "240"; bakeMinutes = "40"; dutchOven = true
                },
                label = { Text("Aruba defaults: 200/200/100, 28°C, stiff, 5%, 7h, dutch 240°/40min") },
            )

            SectionHeader("Notes")
            OutlinedTextField(
                value = notes, onValueChange = { notes = it },
                label = { Text("Plan / hypothesis / observations") },
                modifier = Modifier.fillMaxWidth(),
            )

            val totalFlour = flourEntries.sumOf { it.grams }
            Button(
                enabled = totalFlour > 0,
                onClick = {
                    scope.launch {
                        vm.save(
                            flourBreakdown = flourEntries.filter { it.grams > 0 },
                            hydrationPct = hydration.toDoubleOrNull() ?: 0.0,
                            saltPct = saltPct.toDoubleOrNull() ?: 2.0,
                            starterType = starterType,
                            starterHydrationPct = starterHydration.toIntOrNull() ?: 100,
                            inoculationPct = inoculation.toDoubleOrNull() ?: 0.0,
                            aliquotTargetPct = aliquotTarget.toIntOrNull(),
                            ambientTempC = ambientTemp.toDoubleOrNull(),
                            fermentolyseMinutes = fermentolyseHours.toDoubleOrNull()?.let { (it * 60).toInt() },
                            bulkMinutes = bulkHours.toDoubleOrNull()?.let { (it * 60).toInt() },
                            shapeMethod = shapeMethod.takeIf { it.isNotBlank() },
                            finalProofMinutes = finalProofMinutes.toIntOrNull(),
                            ovenTempC = ovenTempC.toIntOrNull(),
                            bakeMinutes = bakeMinutes.toIntOrNull(),
                            dutchOven = dutchOven,
                            notes = notes.takeIf { it.isNotBlank() },
                        )
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (totalFlour == 0) "Add flour to enable save"
                    else "Save bake (${totalFlour}g flour)"
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ShapeChips(current: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Boule", "Batard", "Pan loaf", "Fougasse").forEach { option ->
            FilterChip(
                selected = current.equals(option, ignoreCase = true),
                onClick = { onPick(option) },
                label = { Text(option) },
            )
        }
    }
}
