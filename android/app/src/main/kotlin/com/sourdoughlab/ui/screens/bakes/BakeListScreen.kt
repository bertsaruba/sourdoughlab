package com.sourdoughlab.ui.screens.bakes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.ui.viewmodel.appViewModel
import com.sourdoughlab.ui.viewmodel.BakeListViewModel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BakeListScreen(
    onNewBake: () -> Unit,
    onOpenBake: (Long) -> Unit,
) {
    val vm: BakeListViewModel = appViewModel { factory -> factory.bakeList() }
    val bakes by vm.bakes.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Bakes") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewBake,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New bake") },
            )
        },
    ) { padding ->
        if (bakes.isEmpty()) {
            EmptyBakes(modifier = Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize())
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(bakes, key = { it.id }) { bake ->
                    BakeRow(bake, onClick = { onOpenBake(bake.id) })
                }
            }
        }
    }
}

@Composable
private fun BakeRow(bake: BakeEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Bake #${bake.bakeNumber} — ${LocalDate.ofEpochDay(bake.dateEpochDay)}",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${bake.starterType.name.lowercase().replaceFirstChar { it.uppercase() }} starter, " +
                    "${bake.inoculationPct}% inoc, ${bake.hydrationPct.toInt()}% hydration",
                style = MaterialTheme.typography.bodyMedium,
            )
            bake.overallScore?.let {
                Text("Score: $it/10", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EmptyBakes(modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("No bakes yet.", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Tap “New bake” to log Bake #1. Hendrik would tell you to start with a stiff Vagus.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
