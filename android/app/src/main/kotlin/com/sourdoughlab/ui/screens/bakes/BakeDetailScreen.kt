package com.sourdoughlab.ui.screens.bakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourdoughlab.ui.viewmodel.BakeDetailViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BakeDetailScreen(bakeId: Long, onBack: () -> Unit) {
    val vm: BakeDetailViewModel = appViewModel { it.bakeDetail(bakeId) }
    val bake by vm.bake.collectAsStateWithLifecycle()
    val readings by vm.readings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(bake?.let { "Bake #${it.bakeNumber}" } ?: "Bake") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { padding ->
        val b = bake
        if (b == null) {
            Text("Loading…", modifier = Modifier.padding(padding).padding(16.dp))
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Recipe", style = MaterialTheme.typography.titleLarge)
                Text(b.flourMix)
                Text("${b.flourTotalG}g flour · ${b.hydrationPct.toInt()}% hydration · ${b.saltG}g salt")

                Text("Process", style = MaterialTheme.typography.titleLarge)
                Text("${b.starterType} starter @ ${b.starterHydrationPct}% hydration")
                Text("Inoculation: ${b.inoculationPct}% (${b.starterAmountG}g)")
                b.aliquotTargetPct?.let { Text("Aliquot target: $it%") }
                b.ambientTempC?.let { Text("Ambient: ${it}°C") }

                Text("Aliquot readings (${readings.size})", style = MaterialTheme.typography.titleLarge)
                if (readings.isEmpty()) {
                    Text("None yet — log photos every 30–60 min during bulk.")
                } else {
                    readings.forEach { r ->
                        Text("· ${r.risePct}% rise")
                    }
                }
            }
        }
    }
}
