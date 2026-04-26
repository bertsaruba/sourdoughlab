package com.sourdoughlab.ui.screens.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourdoughlab.data.db.entity.ConversationEntity
import com.sourdoughlab.ui.viewmodel.ChatListViewModel
import com.sourdoughlab.ui.viewmodel.appViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(onOpenConversation: (Long) -> Unit) {
    val vm: ChatListViewModel = appViewModel { it.chatList() }
    val conversations by vm.conversations.collectAsStateWithLifecycle()

    var showStartSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ConversationEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Chat") })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showStartSheet = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New chat") },
            )
        },
    ) { padding ->
        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null)
                    Text(
                        "Nog geen gesprekken. Tik 'New chat' om iets te bespreken — bake, " +
                            "Vagus, recept, of gewoon een vraag.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(conversations, key = { it.id }) { conv ->
                    ConversationRow(
                        conv = conv,
                        onOpen = { onOpenConversation(conv.id) },
                        onDelete = { pendingDelete = conv },
                    )
                }
            }
        }
    }

    if (showStartSheet) {
        StartConversationDialog(
            onDismiss = { showStartSheet = false },
            onFreeform = {
                showStartSheet = false
                vm.startFreeform { id -> onOpenConversation(id) }
            },
            onLatestBake = {
                showStartSheet = false
                vm.startLatestBake { id -> onOpenConversation(id) }
            },
            onVagus = {
                showStartSheet = false
                vm.startVagus { id -> onOpenConversation(id) }
            },
        )
    }

    pendingDelete?.let { conv ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete chat?") },
            text = { Text("'${conv.title}' wordt verwijderd. Niet ongedaan te maken.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(conv.id)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ConversationRow(
    conv: ConversationEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(ZoneId.systemDefault()) }
    Card(modifier = Modifier.fillMaxWidth().clickable { onOpen() }) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(conv.title, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, "Delete")
                }
            }
            val tag = when {
                conv.bakeId != null -> "Bake context"
                conv.starterScope != null -> "Vagus context"
                else -> "Freeform"
            }
            Text(
                "$tag · ${fmt.format(Instant.ofEpochMilli(conv.lastMessageMs))}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun StartConversationDialog(
    onDismiss: () -> Unit,
    onFreeform: () -> Unit,
    onLatestBake: () -> Unit,
    onVagus: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start a chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Kies welke context Claude meekrijgt. Snapshot van data wordt 1× " +
                        "ingevoegd bij het begin van het gesprek.",
                    style = MaterialTheme.typography.bodySmall,
                )
                StartOption(
                    icon = { Icon(Icons.AutoMirrored.Filled.Chat, null) },
                    title = "Freeform",
                    subtitle = "Geen bake/Vagus context — algemene vragen.",
                    onClick = onFreeform,
                )
                StartOption(
                    icon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, null) },
                    title = "Latest bake",
                    subtitle = "Recept, hydratatie, aliquot readings van je laatste bake.",
                    onClick = onLatestBake,
                )
                StartOption(
                    icon = { Icon(Icons.Outlined.Science, null) },
                    title = "Vagus starter",
                    subtitle = "Recente feedings, hydratatie, peak times.",
                    onClick = onVagus,
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun StartOption(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

