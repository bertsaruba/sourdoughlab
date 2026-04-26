package com.sourdoughlab.ui.screens.bakes

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.export.MarkdownExporter
import com.sourdoughlab.data.photo.createCaptureUri
import com.sourdoughlab.data.photo.persistReadAccess
import com.sourdoughlab.ui.screens.bakes.components.AliquotChart
import com.sourdoughlab.ui.screens.bakes.components.AliquotDialog
import com.sourdoughlab.ui.screens.bakes.components.CoachDialog
import com.sourdoughlab.ui.screens.bakes.components.IgPostDialog
import com.sourdoughlab.ui.screens.bakes.components.ScoringDialog
import com.sourdoughlab.ui.viewmodel.BakeDetailViewModel
import com.sourdoughlab.ui.viewmodel.CoachState
import com.sourdoughlab.ui.viewmodel.IgState
import com.sourdoughlab.ui.viewmodel.appViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BakeDetailScreen(
    bakeId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDiscuss: (conversationId: Long) -> Unit,
) {
    val vm: BakeDetailViewModel = appViewModel { it.bakeDetail(bakeId) }
    val bake by vm.bake.collectAsStateWithLifecycle()
    val readings by vm.readings.collectAsStateWithLifecycle()
    val ig by vm.igState.collectAsStateWithLifecycle()
    val coach by vm.coachState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    var aliquotEditing by remember { mutableStateOf<AliquotReadingEntity?>(null) }
    var showAliquotNew by remember { mutableStateOf(false) }
    var showScoringDialog by remember { mutableStateOf(false) }
    var showCoachDialog by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val crumbPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ctx.persistReadAccess(uri)
            vm.setCrumbPhoto(uri.toString())
        }
    }

    var pendingCrumbCapture by remember { mutableStateOf<android.net.Uri?>(null) }
    val crumbCapture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && pendingCrumbCapture != null) {
            vm.setCrumbPhoto(pendingCrumbCapture.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(bake?.let { "Bake #${it.bakeNumber}" } ?: "Bake") },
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
                        DropdownMenuItem(
                            text = { Text("Edit bake") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menuOpen = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Share as markdown") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = {
                                menuOpen = false
                                bake?.let { shareMarkdown(ctx, it, readings) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ask Claude") },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                            onClick = {
                                menuOpen = false
                                vm.resetCoachState()
                                showCoachDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Discuss this bake") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, null) },
                            onClick = {
                                menuOpen = false
                                vm.startBakeConversation(onCreated = onDiscuss)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Generate IG post") },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                            onClick = {
                                menuOpen = false
                                vm.generateIgPost()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete bake") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = { menuOpen = false; confirmDelete = true }
                        )
                    }
                }
            )
        }
    ) { padding ->
        val b = bake
        if (b == null) {
            Text("Loading…", modifier = Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RecipeSection(b)
            ProcessSection(b)
            AliquotSection(
                target = b.aliquotTargetPct,
                readings = readings,
                onLog = { showAliquotNew = true },
                onEditReading = { aliquotEditing = it },
            )
            CrumbSection(
                photoUri = b.crumbPhotoUri,
                onPick = {
                    crumbPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onCapture = {
                    val uri = createCaptureUri(ctx)
                    pendingCrumbCapture = uri
                    crumbCapture.launch(uri)
                },
            )
            ScoreSection(b, onEdit = { showScoringDialog = true })
        }
    }

    if (showAliquotNew || aliquotEditing != null) {
        val editing = aliquotEditing
        AliquotDialog(
            initial = editing,
            onDismiss = { showAliquotNew = false; aliquotEditing = null },
            onSave = { rise, photo -> vm.upsertReading(editing, rise, photo) },
            onDelete = editing?.let { entity -> { vm.deleteReading(entity.id) } },
            onEstimate = { bytes, mediaType -> vm.estimateAliquot(bytes, mediaType) },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete bake?") },
            text = { Text("This removes Bake #${bake?.bakeNumber} and all readings. Niet ongedaan te maken.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteBake(onDone = onBack)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
    if (showScoringDialog) {
        val current = bake ?: return
        ScoringDialog(
            initialOverall = current.overallScore,
            initialCrust = current.crustScore,
            initialCrumb = current.crumbScore,
            initialOvenSpring = current.ovenSpringScore,
            initialTaste = current.tasteScore,
            initialNotes = current.resultNotes,
            onDismiss = { showScoringDialog = false },
            onSave = { o, c, cr, sp, t, n -> vm.saveScores(o, c, cr, sp, t, n) },
        )
    }
    if (ig !is IgState.Idle) {
        IgPostDialog(
            state = ig,
            onDismiss = vm::resetIgState,
            onRetry = vm::generateIgPost,
        )
    }
    if (showCoachDialog) {
        CoachDialog(
            state = coach,
            onAsk = { question, bytes, mediaType ->
                vm.askCoach(question, bytes, mediaType)
            },
            onDismiss = {
                showCoachDialog = false
                vm.resetCoachState()
            },
        )
    }
}

@Composable
private fun RecipeSection(b: BakeEntity) {
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Recipe", style = MaterialTheme.typography.titleLarge)
            val breakdown = b.flourBreakdown
            if (breakdown != null && breakdown.isNotEmpty()) {
                breakdown.forEach { entry ->
                    val pct = if (b.flourTotalG > 0) entry.grams * 100 / b.flourTotalG else 0
                    Text("· ${entry.grams}g ${entry.type} (${pct}%)")
                }
            } else {
                Text(b.flourMix)
            }
            Text("${b.flourTotalG}g flour · ${b.waterG}g water (${b.hydrationPct.toInt()}%) · ${b.saltG}g salt")
            b.notes?.let { Text("Plan: $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun ProcessSection(b: BakeEntity) {
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Process", style = MaterialTheme.typography.titleLarge)
            Text("${b.starterType} starter @ ${b.starterHydrationPct}% hydration")
            Text("Inoculation: ${b.inoculationPct}% (${b.starterAmountG}g)")
            b.ambientTempC?.let { Text("Ambient: ${it}°C") }
            b.autolyseMinutes?.let { Text("Fermentolyse: ${formatMinutes(it)}") }
            b.bulkMinutes?.let { Text("Bulk: ${formatMinutes(it)}") }
            b.shapeMethod?.let { Text("Shape: $it") }
            b.finalProofMinutes?.let { Text("Final proof: ${formatMinutes(it)}") }
        }
    }
    val anyBakeProtocol = listOfNotNull(b.ovenTempC, b.bakeMinutes).isNotEmpty() || b.dutchOven == true
    if (anyBakeProtocol) {
        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Bake protocol", style = MaterialTheme.typography.titleLarge)
                b.ovenTempC?.let { Text("Oven: ${it}°C") }
                b.bakeMinutes?.let { Text("Bake time: ${formatMinutes(it)}") }
                if (b.dutchOven == true) Text("Dutch oven: yes")
            }
        }
    }
}

private fun formatMinutes(min: Int): String =
    if (min >= 60) "${min / 60}h ${min % 60}min".replace(" 0min", "")
    else "${min} min"

@Composable
private fun AliquotSection(
    target: Int?,
    readings: List<AliquotReadingEntity>,
    onLog: () -> Unit,
    onEditReading: (AliquotReadingEntity) -> Unit,
) {
    val fmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Aliquot timeline", style = MaterialTheme.typography.titleLarge)
                AssistChip(
                    onClick = onLog,
                    label = { Text("Log reading") },
                    leadingIcon = {
                        Icon(Icons.Default.Timer, null, modifier = Modifier.height(18.dp))
                    },
                )
            }
            target?.let { Text("Target: $it% rise", style = MaterialTheme.typography.bodyMedium) }
            if (readings.isEmpty()) {
                Text(
                    "Geen readings nog. Log elke 30–60 min tijdens bulk.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                AliquotChart(readings = readings, targetPct = target)
                readings.forEach { r ->
                    val t = fmt.format(Instant.ofEpochMilli(r.timestampMs))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditReading(r) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(t, style = MaterialTheme.typography.bodyMedium)
                        Text("${r.risePct.toInt()}% rise", style = MaterialTheme.typography.bodyMedium)
                        if (r.photoUri != null) Text("📷", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "Tap a reading to edit or delete.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun CrumbSection(photoUri: String?, onPick: () -> Unit, onCapture: () -> Unit) {
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Crumb shot", style = MaterialTheme.typography.titleLarge)
            if (photoUri != null) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = "Crumb photo",
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onPick,
                    label = { Text(if (photoUri == null) "Pick photo" else "Replace") },
                    leadingIcon = { Icon(Icons.Default.PhotoCamera, null) },
                )
                AssistChip(
                    onClick = onCapture,
                    label = { Text("Take photo") },
                    leadingIcon = { Icon(Icons.Default.PhotoCamera, null) },
                )
            }
            if (photoUri == null) {
                Text(
                    "Picker = uit gallerij. Take photo = direct in app camera.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ScoreSection(b: BakeEntity, onEdit: () -> Unit) {
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Result", style = MaterialTheme.typography.titleLarge)
                AssistChip(
                    onClick = onEdit,
                    label = { Text(if (b.overallScore == null) "Score bake" else "Edit") },
                    leadingIcon = { Icon(Icons.Default.Star, null, modifier = Modifier.height(18.dp)) },
                )
            }
            if (b.overallScore == null) {
                Text("Nog niet gescoord.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Overall: ${b.overallScore}/10", style = MaterialTheme.typography.bodyLarge)
                b.crustScore?.let { Text("Crust: $it/10") }
                b.crumbScore?.let { Text("Crumb: $it/10") }
                b.ovenSpringScore?.let { Text("Oven spring: $it/10") }
                b.tasteScore?.let { Text("Taste: $it/10") }
                b.resultNotes?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

private fun shareMarkdown(
    ctx: android.content.Context,
    bake: BakeEntity,
    readings: List<AliquotReadingEntity>,
) {
    val md = MarkdownExporter.render(bake, readings)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Bake #${bake.bakeNumber}")
        putExtra(Intent.EXTRA_TEXT, md)
    }
    ctx.startActivity(Intent.createChooser(intent, "Share bake"))
}
