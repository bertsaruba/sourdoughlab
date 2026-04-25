package com.sourdoughlab.ui.screens.vagus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourdoughlab.ui.viewmodel.VagusViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VagusScreen() {
    val vm: VagusViewModel = appViewModel { it.vagus() }
    val feedings by vm.feedings.collectAsStateWithLifecycle()
    val fmt = DateTimeFormatter.ofPattern("E HH:mm").withZone(ZoneId.systemDefault())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Vagus") }) }
    ) { padding ->
        if (feedings.isEmpty()) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Geen feedings gelogd.", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Log Vagus feedings hier zodra de UI er staat. " +
                        "Stiff (~50% hydratie) is de aanbevolen default voor 28°C.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(feedings, key = { it.id }) { f ->
                    Column {
                        Text(
                            "${fmt.format(Instant.ofEpochMilli(f.timestampMs))} · ${f.ratio} · ${f.flourType}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text("Hydration: ${f.starterHydrationPct}%  ·  Activity: ${f.activityScore ?: "—"}/10")
                    }
                }
            }
        }
    }
}
