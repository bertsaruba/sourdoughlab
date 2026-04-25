package com.sourdoughlab.ui.screens.bakes.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sourdoughlab.data.photo.createCaptureUri
import com.sourdoughlab.data.photo.imageMediaType
import com.sourdoughlab.data.photo.persistReadAccess
import com.sourdoughlab.data.photo.readUriBytes
import com.sourdoughlab.ui.viewmodel.CoachState

/**
 * Ask Claude about an in-progress bake.
 *
 * The bake context (flour mix, hydration, ambient, latest aliquot reading…)
 * is auto-injected by the VM, so the user only types the question. They can
 * attach a photo of the dough/aliquot/crust if it helps.
 */
@Composable
fun CoachDialog(
    state: CoachState,
    onAsk: (question: String, imageBytes: ByteArray?, mediaType: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var question by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ctx.persistReadAccess(uri)
            photoUri = uri
        }
    }

    var pendingCapture by remember { mutableStateOf<Uri?>(null) }
    val capture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && pendingCapture != null) photoUri = pendingCapture
    }

    val canAsk = state !is CoachState.Loading && question.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ask Claude") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Bake context wordt automatisch meegestuurd (flour mix, hydratatie, " +
                        "starter, ambient temp, laatste aliquot reading).",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Vraag") },
                    placeholder = { Text("Bv: deeg voelt slap na 4u — doorgaan of vormen?") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        label = { Text("Pick photo") },
                    )
                    AssistChip(
                        onClick = {
                            val uri = createCaptureUri(ctx)
                            pendingCapture = uri
                            capture.launch(uri)
                        },
                        label = { Text("Take photo") },
                    )
                }
                photoUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = "Photo for Claude",
                        modifier = Modifier.size(140.dp),
                    )
                }

                when (state) {
                    is CoachState.Loading -> {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Claude denkt na…")
                        }
                    }
                    is CoachState.Ready -> {
                        Text("Reply", style = MaterialTheme.typography.titleSmall)
                        Text(state.reply)
                    }
                    is CoachState.Error -> {
                        Text("Error", style = MaterialTheme.typography.titleSmall)
                        Text(state.message, style = MaterialTheme.typography.bodySmall)
                    }
                    is CoachState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canAsk,
                onClick = {
                    val bytes = photoUri?.let { ctx.readUriBytes(it) }
                    val mt = photoUri?.let { ctx.imageMediaType(it) }
                    onAsk(question, bytes, mt)
                }
            ) { Text(if (state is CoachState.Ready) "Ask again" else "Ask") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
