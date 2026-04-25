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
import com.sourdoughlab.ai.IgPostGenerator
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.StarterFeedingEntity
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.data.repo.BakeRepository
import com.sourdoughlab.data.repo.StarterRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline build: (Factory) -> VM): VM =
    viewModel(factory = viewModelFactory {
        initializer {
            val app = this[APPLICATION_KEY] as SourdoughLabApp
            build(Factory(
                app.bakeRepository, app.starterRepository,
                app.igPostGenerator, app.aiCoach, app.aliquotVision,
            ))
        }
    })

class Factory(
    private val bakes: BakeRepository,
    private val starter: StarterRepository,
    private val ig: IgPostGenerator,
    private val coach: AiCoach,
    private val vision: AliquotVision,
) {
    fun bakeList() = BakeListViewModel(bakes)
    fun bakeForm(bakeId: Long?) = BakeFormViewModel(bakes, bakeId)
    fun bakeDetail(id: Long) = BakeDetailViewModel(bakes, ig, coach, vision, id)
    fun vagus() = VagusViewModel(starter)
}

class BakeListViewModel(repo: BakeRepository) : ViewModel() {
    val bakes = repo.bakes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class BakeFormViewModel(
    private val repo: BakeRepository,
    private val bakeId: Long?,
) : ViewModel() {

    /** Null for new bake; loaded from DB once for edit. */
    val initial: StateFlow<BakeEntity?> =
        if (bakeId == null) MutableStateFlow<BakeEntity?>(null)
        else repo.bake(bakeId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun upsert(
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
                    dateEpochDay = LocalDate.now().toEpochDay(),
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
