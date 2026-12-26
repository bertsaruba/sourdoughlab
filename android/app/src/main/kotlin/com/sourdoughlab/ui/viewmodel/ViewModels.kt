package com.sourdoughlab.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.compose.runtime.Composable
import com.sourdoughlab.SourdoughLabApp
import com.sourdoughlab.ai.AiCoach
import com.sourdoughlab.ai.AliquotVision
import com.sourdoughlab.ai.BakeExtractor
import com.sourdoughlab.ai.ChatService
import com.sourdoughlab.ai.IgPostGenerator
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.BakePrefill
import com.sourdoughlab.data.db.entity.ConversationEntity
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.MessageEntity
import com.sourdoughlab.data.db.entity.StarterFeedingEntity
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.data.repo.BakeRepository
import com.sourdoughlab.data.repo.ChatRepository
import com.sourdoughlab.data.repo.StarterRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale("nl"))
private fun LocalDate.toShortNl(): String = format(DATE_FMT)

@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline build: (Factory) -> VM): VM =
    viewModel(factory = viewModelFactory {
        initializer {
            val app = this[APPLICATION_KEY] as SourdoughLabApp
            build(Factory(
                app.bakeRepository, app.starterRepository, app.chatRepository,
                app.igPostGenerator, app.aiCoach, app.aliquotVision, app.chatService,
                app.bakeExtractor, app,
            ))
        }
    })

class Factory(
    private val bakes: BakeRepository,
    private val starter: StarterRepository,
    private val chats: ChatRepository,
    private val ig: IgPostGenerator,
    private val coach: AiCoach,
    private val vision: AliquotVision,
    private val chatService: ChatService,
    private val bakeExtractor: BakeExtractor,
    private val app: SourdoughLabApp,
) {
    fun bakeList() = BakeListViewModel(bakes)
    fun bakeForm(bakeId: Long?) = BakeFormViewModel(bakes, bakeId, app.pendingBakePrefill.also { app.pendingBakePrefill = null })
    fun bakeDetail(id: Long) = BakeDetailViewModel(bakes, chats, ig, coach, vision, id)
    fun vagus() = VagusViewModel(starter)
    fun chatList() = ChatListViewModel(chats, bakes, starter)
    fun chat(conversationId: Long) = ChatViewModel(chats, chatService, bakeExtractor, app, conversationId)
}

class BakeListViewModel(repo: BakeRepository) : ViewModel() {
    val bakes = repo.bakes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class BakeFormViewModel(
    private val repo: BakeRepository,
    private val bakeId: Long?,
    val prefill: BakePrefill? = null,
) : ViewModel() {

    /** Null for new bake; loaded from DB once for edit. */
    val initial: StateFlow<BakeEntity?> =
        if (bakeId == null) MutableStateFlow<BakeEntity?>(null)
        else repo.bake(bakeId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun upsert(
        dateEpochDay: Long = LocalDate.now().toEpochDay(),
        flourBreakdown: List<FlourEntry>,
        hydrationPct: Double,
        saltPct: Double,
        starterType: StarterType,
        starterHydrationPct: Int,
        inoculationPct: Double,
        aliquotTargetPct: Int?,
        ambientTempC: Double?,
        fermentolyseMinutes: Int?,
        bulkMinutes: Int?,
        shapeMethod: String?,
        finalProofMinutes: Int?,
        ovenTempC: Int?,
        bakeMinutes: Int?,
        dutchOven: Boolean?,
        notes: String?,
    ): Long {
        val flourTotalG = flourBreakdown.sumOf { it.grams }
        val flourMix = flourBreakdown.joinToString(" / ") { "${it.grams}g ${it.type}" }
        val starterAmountG = (flourTotalG * inoculationPct / 100.0).roundToInt()
        val waterG = (flourTotalG * hydrationPct / 100.0).roundToInt()
        val saltG = (flourTotalG * saltPct / 100.0).roundToInt()

        val existing = initial.value
        return if (existing == null) {
            val number = repo.nextBakeNumber()
            repo.insert(
                BakeEntity(
                    bakeNumber = number,
                    dateEpochDay = dateEpochDay,
                    ambientTempC = ambientTempC,
                    notes = notes,
                    flourMix = flourMix,
                    flourBreakdown = flourBreakdown,
                    flourTotalG = flourTotalG,
                    waterG = waterG,
                    saltG = saltG,
                    hydrationPct = hydrationPct,
                    starterType = starterType,
                    starterHydrationPct = starterHydrationPct,
                    inoculationPct = inoculationPct,
                    starterAmountG = starterAmountG,
                    autolyseMinutes = fermentolyseMinutes,
                    bulkMinutes = bulkMinutes,
                    shapeMethod = shapeMethod,
                    finalProofMinutes = finalProofMinutes,
                    ovenTempC = ovenTempC,
                    bakeMinutes = bakeMinutes,
                    dutchOven = dutchOven,
                    aliquotTargetPct = aliquotTargetPct,
                )
            )
        } else {
            // Preserve scoring fields, photo URI, timestamps — only update what the form owns.
            repo.update(
                existing.copy(
                    dateEpochDay = dateEpochDay,
                    ambientTempC = ambientTempC,
                    notes = notes,
                    flourMix = flourMix,
                    flourBreakdown = flourBreakdown,
                    flourTotalG = flourTotalG,
                    waterG = waterG,
                    saltG = saltG,
                    hydrationPct = hydrationPct,
                    starterType = starterType,
                    starterHydrationPct = starterHydrationPct,
                    inoculationPct = inoculationPct,
                    starterAmountG = starterAmountG,
                    autolyseMinutes = fermentolyseMinutes,
                    bulkMinutes = bulkMinutes,
                    shapeMethod = shapeMethod,
                    finalProofMinutes = finalProofMinutes,
                    ovenTempC = ovenTempC,
                    bakeMinutes = bakeMinutes,
                    dutchOven = dutchOven,
                    aliquotTargetPct = aliquotTargetPct,
                )
            )
            existing.id
        }
    }
}

/** Idle / loading / loaded(text) / error(message) for the IG generator UI. */
sealed interface IgState {
    data object Idle : IgState
    data object Loading : IgState
    data class Ready(val post: IgPostGenerator.IgPost) : IgState
    data class Error(val message: String) : IgState
}

sealed interface CoachState {
    data object Idle : CoachState
    data object Loading : CoachState
    data class Ready(val reply: String) : CoachState
    data class Error(val message: String) : CoachState
}

class BakeDetailViewModel(
    private val repo: BakeRepository,
    private val chats: ChatRepository,
    private val ig: IgPostGenerator,
    private val coach: AiCoach,
    private val vision: AliquotVision,
    val id: Long,
) : ViewModel() {

    val bake = repo.bake(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val readings = repo.aliquotReadings(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _ig = MutableStateFlow<IgState>(IgState.Idle)
    val igState: StateFlow<IgState> = _ig.asStateFlow()

    fun addReading(risePct: Double, photoUri: String?) {
        viewModelScope.launch {
            repo.addReading(
                AliquotReadingEntity(
                    bakeId = id,
                    timestampMs = System.currentTimeMillis(),
                    risePct = risePct,
                    photoUri = photoUri,
                )
            )
        }
    }

    fun upsertReading(existing: AliquotReadingEntity?, risePct: Double, photoUri: String?) {
        viewModelScope.launch {
            if (existing == null) {
                repo.addReading(
                    AliquotReadingEntity(
                        bakeId = id,
                        timestampMs = System.currentTimeMillis(),
                        risePct = risePct,
                        photoUri = photoUri,
                    )
                )
            } else {
                repo.updateReading(
                    existing.copy(risePct = risePct, photoUri = photoUri ?: existing.photoUri)
                )
            }
        }
    }

    fun deleteReading(id: Long) {
        viewModelScope.launch { repo.deleteReading(id) }
    }

    fun deleteBake(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.delete(id)
            onDone()
        }
    }

    fun setCrumbPhoto(uri: String) {
        viewModelScope.launch {
            val current = repo.bake(id).first() ?: return@launch
            repo.update(current.copy(crumbPhotoUri = uri))
        }
    }

    fun saveScores(
        overall: Int?, crust: Int?, crumb: Int?,
        ovenSpring: Int?, taste: Int?, notes: String?,
    ) {
        viewModelScope.launch {
            val current = repo.bake(id).first() ?: return@launch
            repo.update(
                current.copy(
                    overallScore = overall,
                    crustScore = crust,
                    crumbScore = crumb,
                    ovenSpringScore = ovenSpring,
                    tasteScore = taste,
                    resultNotes = notes,
                )
            )
        }
    }

    fun generateIgPost() {
        val current = bake.value ?: return
        _ig.value = IgState.Loading
        viewModelScope.launch {
            ig.generate(current, readings.value)
                .fold(
                    onSuccess = { _ig.value = IgState.Ready(it) },
                    onFailure = { _ig.value = IgState.Error(it.message ?: "Unknown error") },
                )
        }
    }

    fun resetIgState() { _ig.value = IgState.Idle }

    private val _coach = MutableStateFlow<CoachState>(CoachState.Idle)
    val coachState: StateFlow<CoachState> = _coach.asStateFlow()

    fun askCoach(question: String, imageBytes: ByteArray?, imageMediaType: String?) {
        val current = bake.value ?: return
        _coach.value = CoachState.Loading
        viewModelScope.launch {
            coach.ask(current, readings.value, question, imageBytes, imageMediaType).fold(
                onSuccess = { _coach.value = CoachState.Ready(it) },
                onFailure = { _coach.value = CoachState.Error(it.message ?: "Unknown error") },
            )
        }
    }

    fun resetCoachState() { _coach.value = CoachState.Idle }

    /** One-shot vision call. Caller awaits the Result, no flow indirection. */
    suspend fun estimateAliquot(imageBytes: ByteArray, imageMediaType: String): Result<AliquotVision.Estimate> =
        vision.estimate(imageBytes, imageMediaType)

    /**
     * Spin up a new chat conversation snapshotted to this bake. Calls
     * [onCreated] with the new conversation id so the screen can navigate
     * into it.
     */
    fun startBakeConversation(onCreated: (Long) -> Unit) {
        val current = bake.value ?: return
        val readingsSnapshot = readings.value
        viewModelScope.launch {
            val summary = ChatService.bakeContext(current, readingsSnapshot)
            val conversationId = chats.createConversation(
                title = "Bake #${current.bakeNumber} · ${LocalDate.ofEpochDay(current.dateEpochDay).toShortNl()}",
                bakeId = current.id,
                contextSummary = summary,
            )
            onCreated(conversationId)
        }
    }
}

class VagusViewModel(private val repo: StarterRepository) : ViewModel() {
    val feedings = repo.feedings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Insert when [existing] is null, otherwise update in-place keeping the
     * original timestamp. Lets users come back later to fill in peak/activity.
     */
    fun upsertFeeding(
        existing: StarterFeedingEntity?,
        ratio: String,
        flourType: String,
        starterHydrationPct: Int,
        ambientTempC: Double?,
        waterTempC: Double?,
        activityScore: Int?,
        hoursToPeak: Double?,
        notes: String?,
    ) {
        viewModelScope.launch {
            if (existing == null) {
                repo.insert(
                    StarterFeedingEntity(
                        timestampMs = System.currentTimeMillis(),
                        ratio = ratio,
                        flourType = flourType,
                        starterHydrationPct = starterHydrationPct,
                        ambientTempC = ambientTempC,
                        waterTempC = waterTempC,
                        activityScore = activityScore,
                        hoursToPeak = hoursToPeak,
                        notes = notes,
                    )
                )
            } else {
                repo.update(
                    existing.copy(
                        ratio = ratio,
                        flourType = flourType,
                        starterHydrationPct = starterHydrationPct,
                        ambientTempC = ambientTempC,
                        waterTempC = waterTempC,
                        activityScore = activityScore,
                        hoursToPeak = hoursToPeak,
                        notes = notes,
                    )
                )
            }
        }
    }

    fun deleteFeeding(id: Long) {
        viewModelScope.launch { repo.delete(id) }
    }
}

sealed interface ChatSendState {
    data object Idle : ChatSendState
    data object Sending : ChatSendState
    data class Error(val message: String) : ChatSendState
}

class ChatListViewModel(
    private val chats: ChatRepository,
    private val bakes: BakeRepository,
    private val starter: StarterRepository,
) : ViewModel() {

    val conversations = chats.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ConversationEntity>())

    /** Freeform "ask anything about sourdough" — no bake context attached. */
    fun startFreeform(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = chats.createConversation(
                title = "Chat · ${LocalDate.now().toShortNl()}",
                contextSummary = null,
            )
            onCreated(id)
        }
    }

    /** Snapshot the latest bake into a new conversation. */
    fun startLatestBake(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val all = bakes.bakes().first()
            val latest = all.firstOrNull() ?: return@launch
            val readings = bakes.aliquotReadings(latest.id).first()
            val summary = ChatService.bakeContext(latest, readings)
            val id = chats.createConversation(
                title = "Bake #${latest.bakeNumber} · ${LocalDate.ofEpochDay(latest.dateEpochDay).toShortNl()}",
                bakeId = latest.id,
                contextSummary = summary,
            )
            onCreated(id)
        }
    }

    /** Snapshot the Vagus starter's recent feedings into a new conversation. */
    fun startVagus(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val feedings = starter.feedings().first()
            val summary = ChatService.starterContext(feedings)
            val id = chats.createConversation(
                title = "Vagus · ${LocalDate.now().toShortNl()}",
                starterScope = "Vagus",
                contextSummary = summary,
            )
            onCreated(id)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { chats.deleteConversation(id) }
    }

    fun rename(id: Long, title: String) {
        viewModelScope.launch { chats.renameConversation(id, title.trim().ifBlank { "Chat" }) }
    }
}

sealed interface ExtractState {
    data object Idle : ExtractState
    data object Extracting : ExtractState
    data object Done : ExtractState
    data class Error(val message: String) : ExtractState
}

class ChatViewModel(
    private val chats: ChatRepository,
    private val service: ChatService,
    private val bakeExtractor: BakeExtractor,
    private val app: SourdoughLabApp,
    val conversationId: Long,
) : ViewModel() {

    val conversation: StateFlow<ConversationEntity?> =
        chats.conversation(conversationId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val messages: StateFlow<List<MessageEntity>> =
        chats.messages(conversationId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _sendState = MutableStateFlow<ChatSendState>(ChatSendState.Idle)
    val sendState: StateFlow<ChatSendState> = _sendState.asStateFlow()

    fun send(
        text: String,
        photoUri: String?,
        imageBytes: ByteArray?,
        imageMediaType: String?,
        rehydratedPriorPhoto: ChatService.RehydratedPhoto? = null,
    ) {
        if (text.isBlank() && imageBytes == null) return
        _sendState.value = ChatSendState.Sending
        viewModelScope.launch {
            val historyBefore = chats.snapshotMessages(conversationId)
            val priorLastMs = chats.conversation(conversationId).first()?.lastMessageMs
                ?: System.currentTimeMillis()
            val userMessageId = chats.appendMessage(
                conversationId = conversationId,
                role = "user",
                content = text,
                photoUri = photoUri,
            )
            val ctx = chats.conversation(conversationId).first()?.contextSummary
            val result = service.reply(
                history = historyBefore,
                contextSummary = ctx,
                userText = text,
                userImageBytes = imageBytes,
                userImageMediaType = imageMediaType,
                rehydratedPriorPhoto = rehydratedPriorPhoto,
            )
            result.fold(
                onSuccess = { reply ->
                    chats.appendMessage(
                        conversationId = conversationId,
                        role = "assistant",
                        content = reply,
                    )
                    _sendState.value = ChatSendState.Idle
                },
                onFailure = {
                    // Roll back the user turn so it doesn't pollute future history,
                    // and restore the conversation's prior lastMessageMs so the
                    // chat list ordering reflects the last successful exchange.
                    chats.rollbackMessage(userMessageId, conversationId, priorLastMs)
                    _sendState.value = ChatSendState.Error(it.message ?: "Unknown error")
                },
            )
        }
    }

    fun clearError() { _sendState.value = ChatSendState.Idle }

    private val _extractState = MutableStateFlow<ExtractState>(ExtractState.Idle)
    val extractState: StateFlow<ExtractState> = _extractState.asStateFlow()

    fun extractToBake(onReady: () -> Unit) {
        _extractState.value = ExtractState.Extracting
        viewModelScope.launch {
            val msgs = chats.snapshotMessages(conversationId)
            val prefill = bakeExtractor.extract(msgs)
            app.pendingBakePrefill = prefill
            _extractState.value = ExtractState.Done
            onReady()
        }
    }

    fun clearExtractState() { _extractState.value = ExtractState.Idle }

    fun rename(title: String) {
        viewModelScope.launch { chats.renameConversation(conversationId, title.trim().ifBlank { "Chat" }) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            chats.deleteConversation(conversationId)
            onDone()
        }
    }
}
