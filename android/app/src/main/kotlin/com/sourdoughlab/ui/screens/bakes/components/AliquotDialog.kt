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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.photo.createCaptureUri
import com.sourdoughlab.data.photo.persistReadAccess

/**
 * Add or edit an aliquot reading.
 *
 * - [initial] null  → new reading (timestamp set on save inside the VM).
 * - [initial] non-null → edit mode. Pre-populates rise % and photo, shows a
 *   delete button.
 *
 * Photo can come from the gallery picker OR the in-app camera (via
 * [createCaptureUri] + FileProvider).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AliquotDialog(
    initial: AliquotReadingEntity? = null,
    onDismiss: () -> Unit,
    onSave: (risePct: Double, photoUri: String?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val isEditing = initial != null

    var rise by remember(initial?.id) {
        mutableStateOf(initial?.risePct?.let { it.toCleanString() } ?: "")
    }
    var photoUri by remember(initial?.id) { mutableStateOf(initial?.photoUri) }

    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ctx.persistReadAccess(uri)
            photoUri = uri.toString()
        }
    }

    val capture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && pendingCaptureUri != null) {
            photoUri = pendingCaptureUri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit reading" else "Aliquot reading") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = rise,
                    onValueChange = { rise = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Rise (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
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
                            pendingCaptureUri = uri
                            capture.launch(uri)
                        },
                        label = { Text("Take photo") },
                    )
                }
                photoUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = "Aliquot photo",
                        modifier = Modifier.size(140.dp),
                    )
                }
                if (!isEditing) {
                    Text(
                        "Tijdstempel wordt automatisch gezet bij opslaan.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = rise.toDoubleOrNull() != null,
                onClick = {
                    onSave(rise.toDouble(), photoUri)
                    onDismiss()
                }
            ) { Text("Save") }
        },
        dismissButton = {
            if (isEditing && onDelete != null) {
                TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

private fun Double.toCleanString(): String =
    if (this == this.toLong().toDouble()) this.toLong().toString() else this.toString()
