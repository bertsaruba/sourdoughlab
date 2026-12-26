package com.sourdoughlab.ui.screens.bakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.BakePrefill
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.ui.screens.bakes.components.FlourMixEditor
import com.sourdoughlab.ui.viewmodel.BakeFormViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Form for creating or editing a bake.
 *
 * @param bakeId null for new bake, non-null to load existing for editing.
 * @param onDone called after save (or back) — navigation pops.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BakeFormScreen(bakeId: Long?, onDone: () -> Unit) {
    val vm: BakeFormViewModel = appViewModel { it.bakeForm(bakeId) }
    val initial by vm.initial.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isEditing = bakeId != null
    val loading = isEditing && initial == null

    if (loading) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Edit bake") }) }
        ) { p ->
            Box(modifier = Modifier.padding(p).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    BakeForm(
        existing = initial,
        prefill = if (isEditing) null else vm.prefill,
        title = if (isEditing) "Edit bake" else "New bake",
        onBack = onDone,
        onSave = { dateEpochDay, breakdown, hyd, salt, st, sh, inoc, alq, amb, ferm, bulk, shape, proof, ovenT, bakeMin, dutch, notes ->
            scope.launch {
                vm.upsert(
                    dateEpochDay = dateEpochDay,
                    flourBreakdown = breakdown,
                    hydrationPct = hyd, saltPct = salt,
                    starterType = st, starterHydrationPct = sh, inoculationPct = inoc,
                    aliquotTargetPct = alq, ambientTempC = amb,
                    fermentolyseMinutes = ferm, bulkMinutes = bulk, shapeMethod = shape,
                    finalProofMinutes = proof,
                    ovenTempC = ovenT, bakeMinutes = bakeMin, dutchOven = dutch,
                    notes = notes,
                )
                onDone()
            }
        },
    )
}

private val BAKE_DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("nl"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BakeForm(
    existing: BakeEntity?,
    prefill: BakePrefill? = null,
    title: String,
    onBack: () -> Unit,
    onSave: (
        dateEpochDay: Long,
        breakdown: List<FlourEntry>, hyd: Double, salt: Double,
        starterType: StarterType, starterHyd: Int, inoc: Double,
        aliquotTarget: Int?, ambient: Double?,
        fermentolyseMin: Int?, bulkMin: Int?, shape: String?, finalProofMin: Int?,
        ovenTempC: Int?, bakeMin: Int?, dutchOven: Boolean?, notes: String?,
    ) -> Unit,
) {
    var dateEpochDay by remember(existing?.id) {
        mutableStateOf(existing?.dateEpochDay ?: LocalDate.now().toEpochDay())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var flourEntries by remember(existing?.id) {
        mutableStateOf(existing?.flourBreakdown ?: prefill?.flourBreakdown ?: emptyList())
    }
    var hydration by remember(existing?.id) {
        mutableStateOf(existing?.hydrationPct?.toCleanString() ?: prefill?.hydrationPct?.toCleanString() ?: "70")
    }
    var saltPct by remember(existing?.id) {
        mutableStateOf(existing?.let { (it.saltG * 100.0 / it.flourTotalG.coerceAtLeast(1)).toCleanString() } ?: prefill?.saltPct?.toCleanString() ?: "2")
    }
    var starterType by remember(existing?.id) { mutableStateOf(existing?.starterType ?: prefill?.starterType ?: StarterType.STIFF) }
    var starterHydration by remember(existing?.id) { mutableStateOf((existing?.starterHydrationPct ?: prefill?.starterHydrationPct ?: 50).toString()) }
    var inoculation by remember(existing?.id) { mutableStateOf(existing?.inoculationPct?.toCleanString() ?: prefill?.inoculationPct?.toCleanString() ?: "5") }

    var fermentolyseHours by remember(existing?.id) {
        mutableStateOf(existing?.autolyseMinutes?.let { (it / 60.0).toCleanString() } ?: prefill?.fermentolyseMinutes?.let { (it / 60.0).toCleanString() } ?: "")
    }
    var bulkHours by remember(existing?.id) {
        mutableStateOf(existing?.bulkMinutes?.let { (it / 60.0).toCleanString() } ?: prefill?.bulkMinutes?.let { (it / 60.0).toCleanString() } ?: "")
    }
    var shapeMethod by remember(existing?.id) { mutableStateOf(existing?.shapeMethod ?: prefill?.shapeMethod ?: "") }
    var finalProofMinutes by remember(existing?.id) { mutableStateOf(existing?.finalProofMinutes?.toString() ?: prefill?.finalProofMinutes?.toString() ?: "") }

    var ovenTempC by remember(existing?.id) { mutableStateOf(existing?.ovenTempC?.toString() ?: prefill?.ovenTempC?.toString() ?: "") }
    var bakeMinutes by remember(existing?.id) { mutableStateOf(existing?.bakeMinutes?.toString() ?: prefill?.bakeMinutes?.toString() ?: "") }
    var dutchOven by remember(existing?.id) { mutableStateOf(existing?.dutchOven == true || prefill?.dutchOven == true) }

    var ambientTemp by remember(existing?.id) { mutableStateOf(existing?.ambientTempC?.toCleanString() ?: prefill?.ambientTempC?.toCleanString() ?: "28") }
    var aliquotTarget by remember(existing?.id) { mutableStateOf(existing?.aliquotTargetPct?.toString() ?: prefill?.aliquotTargetPct?.toString() ?: "50") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: prefill?.notes ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            SectionHeader("Date")
            OutlinedTextField(
                value = LocalDate.ofEpochDay(dateEpochDay).format(BAKE_DATE_FMT),
                onValueChange = {},
                readOnly = true,
                label = { Text("Bake date") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.CalendarMonth, "Pick date")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            SectionHeader("Flour mix")
            FlourMixEditor(entries = flourEntries, onChange = { flourEntries = it })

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
            if (existing == null) {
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
                    label = { Text("Aruba defaults") },
                )
            }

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
                    onSave(
                        dateEpochDay,
                        flourEntries.filter { it.grams > 0 },
                        hydration.toDoubleOrNull() ?: 0.0,
                        saltPct.toDoubleOrNull() ?: 2.0,
                        starterType,
                        starterHydration.toIntOrNull() ?: 100,
                        inoculation.toDoubleOrNull() ?: 0.0,
                        aliquotTarget.toIntOrNull(),
                        ambientTemp.toDoubleOrNull(),
                        fermentolyseHours.toDoubleOrNull()?.let { (it * 60).toInt() },
                        bulkHours.toDoubleOrNull()?.let { (it * 60).toInt() },
                        shapeMethod.takeIf { it.isNotBlank() },
                        finalProofMinutes.toIntOrNull(),
                        ovenTempC.toIntOrNull(),
                        bakeMinutes.toIntOrNull(),
                        dutchOven,
                        notes.takeIf { it.isNotBlank() },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (totalFlour == 0) "Add flour to enable save"
                    else if (existing == null) "Save bake (${totalFlour}g flour)"
                    else "Update bake"
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(dateEpochDay)
                .atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        dateEpochDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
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

private fun Double.toCleanString(): String =
    if (this == this.toLong().toDouble()) this.toLong().toString() else this.toString()
