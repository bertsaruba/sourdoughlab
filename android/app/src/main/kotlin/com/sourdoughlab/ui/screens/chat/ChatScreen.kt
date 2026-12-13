package com.sourdoughlab.ui.screens.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sourdoughlab.ai.ChatService
import com.sourdoughlab.data.db.entity.MessageEntity
import com.sourdoughlab.data.photo.createCaptureUri
import com.sourdoughlab.data.photo.persistReadAccess
import com.sourdoughlab.data.photo.readImageForUpload
import com.sourdoughlab.ui.viewmodel.ChatSendState
import com.sourdoughlab.ui.viewmodel.ChatViewModel
import com.sourdoughlab.ui.viewmodel.ExtractState
import com.sourdoughlab.ui.viewmodel.appViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(conversationId: Long, onBack: () -> Unit, onNewBake: () -> Unit = {}) {
    val vm: ChatViewModel = appViewModel { it.chat(conversationId) }
    val conversation by vm.conversation.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val sendState by vm.sendState.collectAsStateWithLifecycle()
    val extractState by vm.extractState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val screenScope = rememberCoroutineScope()

    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showContext by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val sending = sendState is ChatSendState.Sending
    val itemCount = messages.size + if (sending) 1 else 0
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(conversation?.title ?: "Chat") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, "Menu")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (!conversation?.contextSummary.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("View context") },
                                onClick = { menuOpen = false; showContext = true },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                if (extractState is ExtractState.Extracting) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Extracting...")
                                    }
                                } else {
                                    Text("→ Maak bake")
                                }
                            },
                            enabled = extractState !is ExtractState.Extracting && messages.isNotEmpty(),
                            onClick = {
                                menuOpen = false
                                vm.extractToBake { onNewBake() }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = { menuOpen = false; showRename = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete chat") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menuOpen = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
        bottomBar = {
            Composer(
                enabled = !sending,
                onSend = { text, photoUri, bytes, mediaType ->
                    // Carry forward the most recent prior user-photo turn so
                    // follow-ups like "look again at that crumb" still see it.
                    val priorPhotoMsg = messages.lastOrNull {
                        it.role == "user" && !it.photoUri.isNullOrBlank()
                    }
                    val priorUriStr = priorPhotoMsg?.photoUri
                    if (priorUriStr.isNullOrBlank()) {
                        vm.send(text, photoUri, bytes, mediaType, rehydratedPriorPhoto = null)
                    } else {
                        screenScope.launch {
                            val rehydrated = withContext(Dispatchers.IO) {
                                ctx.readImageForUpload(Uri.parse(priorUriStr))?.let { img ->
                                    ChatService.RehydratedPhoto(
                                        messageId = priorPhotoMsg.id,
                                        bytes = img.bytes,
                                        mediaType = img.mediaType,
                                    )
                                }
                            }
                            vm.send(text, photoUri, bytes, mediaType, rehydratedPriorPhoto = rehydrated)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (messages.isEmpty() && !sending) {
                EmptyState(
                    contextSummary = conversation?.contextSummary,
                    bakeAttached = conversation?.bakeId != null,
                    starterAttached = conversation?.starterScope != null,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageBubble(msg)
                    }
                    if (sending) {
                        item { TypingIndicator() }
                    }
                }
            }

            (sendState as? ChatSendState.Error)?.let { err ->
                ErrorBanner(
                    message = err.message,
                    onDismiss = vm::clearError,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                )
            }
        }
    }

    if (showRename) {
        RenameDialog(
            initial = conversation?.title.orEmpty(),
            onDismiss = { showRename = false },
            onConfirm = { title ->
                vm.rename(title)
                showRename = false
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete chat?") },
            text = { Text("Niet ongedaan te maken.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onDone = onBack)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
    if (showContext) {
        AlertDialog(
            onDismissRequest = { showContext = false },
            title = { Text("Conversation context") },
            text = {
                Text(
                    conversation?.contextSummary.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showContext = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun MessageBubble(msg: MessageEntity) {
    val isUser = msg.role == "user"
    val align = if (isUser) Alignment.End else Alignment.Start
    val container = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val onContainer = if (isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align,
    ) {
        Surface(
            color = container,
            contentColor = onContainer,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                msg.photoUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                    )
                }
                if (msg.content.isNotBlank()) {
                    Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text(
            timeFmt.format(Instant.ofEpochMilli(msg.timestampMs)),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("Claude denkt na…", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EmptyState(contextSummary: String?, bakeAttached: Boolean, starterAttached: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                when {
                    bakeAttached -> "Bake context vastgepind. Vraag iets over bulk, aliquot, vorm, oven."
                    starterAttached -> "Vagus context vastgepind. Vraag over hydratatie, peak time, ratio."
                    else -> "Begin een vraag — bake, recept, vagus, alles is goed."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!contextSummary.isNullOrBlank()) {
                Text(
                    "Snapshot van ${if (bakeAttached) "deze bake" else "Vagus"} wordt 1× " +
                        "ingevoegd in de eerste vraag.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    }
}

@Composable
private fun Composer(
    enabled: Boolean,
    onSend: (text: String, photoUri: String?, imageBytes: ByteArray?, mediaType: String?) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ctx.persistReadAccess(uri)
            photoUri = uri
            photoError = null
        }
    }

    var pendingCapture by remember { mutableStateOf<Uri?>(null) }
    val capture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && pendingCapture != null) {
            photoUri = pendingCapture
            photoError = null
        }
    }

    Surface(tonalElevation = 2.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            photoUri?.let { uri ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo",
                        modifier = Modifier.size(56.dp),
                    )
                    if (processing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    TextButton(onClick = { photoUri = null; photoError = null }) { Text("Remove") }
                }
            }
            photoError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = enabled,
                ) {
                    Icon(Icons.Outlined.Image, "Pick photo")
                }
                IconButton(
                    onClick = {
                        val uri = createCaptureUri(ctx)
                        pendingCapture = uri
                        capture.launch(uri)
                    },
                    enabled = enabled,
                ) {
                    Icon(Icons.Default.PhotoCamera, "Take photo")
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Vraag iets…") },
                    enabled = enabled,
                    maxLines = 5,
                )
                IconButton(
                    enabled = enabled && !processing && (text.isNotBlank() || photoUri != null),
                    onClick = {
                        val capturedUri = photoUri
                        if (capturedUri == null) {
                            onSend(text.trim(), null, null, null)
                            text = ""
                            return@IconButton
                        }
                        processing = true
                        photoError = null
                        scope.launch {
                            val img = withContext(Dispatchers.IO) {
                                ctx.readImageForUpload(capturedUri)
                            }
                            processing = false
                            if (img == null) {
                                photoError = "Kon foto niet verwerken — kies een andere foto."
                            } else {
                                onSend(text.trim(), capturedUri.toString(), img.bytes, img.mediaType)
                                text = ""
                                photoUri = null
                            }
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Send")
                }
            }
        }
    }
}

@Composable
private fun RenameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename chat") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
