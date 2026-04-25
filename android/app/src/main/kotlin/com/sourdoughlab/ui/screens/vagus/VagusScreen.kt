package com.sourdoughlab.ui.screens.vagus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourdoughlab.data.db.entity.StarterFeedingEntity
import com.sourdoughlab.ui.screens.vagus.components.FeedingDialog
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

    var editing by remember { mutableStateOf<StarterFeedingEntity?>(null) }
    var showNew by remember { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("E HH:mm").withZone(ZoneId.systemDefault())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Vagus") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Feed") },
            )
        }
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
                Text("Tap “Feed” om je eerste Vagus voeding vast te leggen.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(feedings, key = { it.id }) { f ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = f }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${fmt.format(Instant.ofEpochMilli(f.timestampMs))} · ${f.ratio} · ${f.flourType}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text("Hydration: ${f.starterHydrationPct}% · Activity: ${f.activityScore?.toString()?.plus("/10") ?: "—"}")
                            f.hoursToPeak?.let { Text("Peak: ${it}h", style = MaterialTheme.typography.bodySmall) }
                            f.ambientTempC?.let { Text("Ambient: ${it}°C", style = MaterialTheme.typography.bodySmall) }
                            f.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (f.activityScore == null || f.hoursToPeak == null) {
                                Text(
                                    "Tap to fill in peak / activity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNew || editing != null) {
        val current = editing
        FeedingDialog(
            initial = current,
            onDismiss = { showNew = false; editing = null },
            onSave = { ratio, flour, hyd, amb, water, act, peak, notes ->
                vm.upsertFeeding(current, ratio, flour, hyd, amb, water, act, peak, notes)
            },
            onDelete = current?.let { entity -> { vm.deleteFeeding(entity.id) } },
        )
    }
}
