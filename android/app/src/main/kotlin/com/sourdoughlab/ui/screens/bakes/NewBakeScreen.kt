package com.sourdoughlab.ui.screens.bakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.ui.viewmodel.NewBakeViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewBakeScreen(onDone: () -> Unit) {
    val vm: NewBakeViewModel = appViewModel { it.newBake() }
    val scope = rememberCoroutineScope()

    var flourMix by remember { mutableStateOf("200 bread / 200 ww / 100 rye") }
    var flourTotal by remember { mutableStateOf("500") }
    var hydration by remember { mutableStateOf("70") }
    var saltPct by remember { mutableStateOf("2") }
    var ambientTemp by remember { mutableStateOf("28") }
    var starterType by remember { mutableStateOf(StarterType.STIFF) }
    var starterHydration by remember { mutableStateOf("50") }
    var inoculation by remember { mutableStateOf("5") }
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
            SectionHeader("Recipe")
            OutlinedTextField(
                value = flourMix, onValueChange = { flourMix = it },
                label = { Text("Flour mix (freeform)") },
                modifier = Modifier.fillMaxWidth(),
            )
            NumField("Total flour (g)", flourTotal) { flourTotal = it }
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

            SectionHeader("Climate & target")
            NumField("Ambient temp (°C)", ambientTemp) { ambientTemp = it }
            NumField("Aliquot target rise (%)", aliquotTarget) { aliquotTarget = it }
            // Quick climate hint — Hendrik's tropical default
            AssistChip(
                onClick = { ambientTemp = "28"; inoculation = "5"; starterType = StarterType.STIFF },
                label = { Text("Aruba defaults: 28°C, stiff, 5%") },
            )

            SectionHeader("Notes")
            OutlinedTextField(
                value = notes, onValueChange = { notes = it },
                label = { Text("Plan / hypothesis") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    scope.launch {
                        vm.save(
                            flourMix = flourMix,
                            flourTotalG = flourTotal.toIntOrNull() ?: 0,
                            hydrationPct = hydration.toDoubleOrNull() ?: 0.0,
                            saltPct = saltPct.toDoubleOrNull() ?: 2.0,
                            starterType = starterType,
                            starterHydrationPct = starterHydration.toIntOrNull() ?: 100,
                            inoculationPct = inoculation.toDoubleOrNull() ?: 0.0,
                            aliquotTargetPct = aliquotTarget.toIntOrNull(),
                            ambientTempC = ambientTemp.toDoubleOrNull(),
                            notes = notes.takeIf { it.isNotBlank() },
                        )
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save bake")
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
