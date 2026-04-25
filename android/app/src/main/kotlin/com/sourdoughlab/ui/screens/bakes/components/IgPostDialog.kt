package com.sourdoughlab.ui.screens.bakes.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.sourdoughlab.ai.IgPostGenerator
import com.sourdoughlab.ui.viewmodel.IgState

@Composable
fun IgPostDialog(
    state: IgState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Instagram post") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (state) {
                    is IgState.Loading -> {
                        CircularProgressIndicator()
                        Text("Claude schrijft je caption…")
                    }
                    is IgState.Error -> {
                        Text("Failed to generate post.", style = MaterialTheme.typography.titleMedium)
                        Text(state.message, style = MaterialTheme.typography.bodySmall)
                    }
                    is IgState.Ready -> ReadyPost(state.post, ctx)
                    is IgState.Idle -> Text("…")
                }
            }
        },
        confirmButton = {
            if (state is IgState.Error) {
                TextButton(onClick = onRetry) { Text("Retry") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = if (state is IgState.Error) {
            { TextButton(onClick = onDismiss) { Text("Cancel") } }
        } else null,
    )
}

@Composable
private fun ReadyPost(post: IgPostGenerator.IgPost, ctx: Context) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Type: ${post.type}", style = MaterialTheme.typography.bodySmall)
        Text("Best post time: ${post.best_post_time}", style = MaterialTheme.typography.bodySmall)

        Text("Caption", style = MaterialTheme.typography.titleSmall)
        Text(post.caption, modifier = Modifier.fillMaxWidth())

        Text("Hashtags (first comment)", style = MaterialTheme.typography.titleSmall)
        Text(post.hashtags, modifier = Modifier.fillMaxWidth())

        Text("Alt text", style = MaterialTheme.typography.titleSmall)
        Text(post.alt_text, modifier = Modifier.fillMaxWidth())

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(
                onClick = { copy(ctx, post.caption, "Caption copied") },
                label = { Text("Copy caption") },
            )
            AssistChip(
                onClick = { copy(ctx, post.hashtags, "Hashtags copied") },
                label = { Text("Copy hashtags") },
            )
            AssistChip(
                onClick = { share(ctx, post.toShareText()) },
                label = { Text("Share to Instagram…") },
            )
        }
    }
}

private fun copy(ctx: Context, text: String, toast: String) {
    val cm = ctx.getSystemService<ClipboardManager>() ?: return
    cm.setPrimaryClip(ClipData.newPlainText("SourdoughLab", text))
    Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}

private fun share(ctx: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(intent, "Share IG post"))
}
