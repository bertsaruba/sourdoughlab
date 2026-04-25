package com.sourdoughlab.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.compose.runtime.Composable
import com.sourdoughlab.SourdoughLabApp
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.StarterType
import com.sourdoughlab.data.repo.BakeRepository
import com.sourdoughlab.data.repo.StarterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Compose helper: pulls the [SourdoughLabApp] off [APPLICATION_KEY] and
 * exposes a [Factory] you can ask for one of the typed view-models below.
 * Avoids boilerplate at every call site.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline build: (Factory) -> VM): VM =
    viewModel(factory = viewModelFactory {
        initializer {
            val app = this[APPLICATION_KEY] as SourdoughLabApp
            build(Factory(app.bakeRepository, app.starterRepository))
        }
    })

class Factory(
    private val bakes: BakeRepository,
    private val starter: StarterRepository,
) {
    fun bakeList() = BakeListViewModel(bakes)
    fun newBake() = NewBakeViewModel(bakes)
    fun bakeDetail(id: Long) = BakeDetailViewModel(bakes, id)
    fun vagus() = VagusViewModel(starter)
}

class BakeListViewModel(repo: BakeRepository) : ViewModel() {
    val bakes = repo.bakes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class NewBakeViewModel(private val repo: BakeRepository) : ViewModel() {
    suspend fun save(
        flourMix: String,
        flourTotalG: Int,
        hydrationPct: Double,
        saltPct: Double,
        starterType: StarterType,
        starterHydrationPct: Int,
        inoculationPct: Double,
        aliquotTargetPct: Int?,
        ambientTempC: Double?,
        notes: String?,
    ): Long {
        val number = repo.nextBakeNumber()
        val starterAmountG = (flourTotalG * inoculationPct / 100.0).roundToInt()
        val waterG = (flourTotalG * hydrationPct / 100.0).roundToInt()
        val saltG = (flourTotalG * saltPct / 100.0).roundToInt()
        return repo.insert(
            BakeEntity(
                bakeNumber = number,
                dateEpochDay = LocalDate.now().toEpochDay(),
                ambientTempC = ambientTempC,
                notes = notes,
                flourMix = flourMix,
                flourTotalG = flourTotalG,
                waterG = waterG,
                saltG = saltG,
                hydrationPct = hydrationPct,
                starterType = starterType,
                starterHydrationPct = starterHydrationPct,
                inoculationPct = inoculationPct,
                starterAmountG = starterAmountG,
                aliquotTargetPct = aliquotTargetPct,
            )
        )
    }
}

class BakeDetailViewModel(repo: BakeRepository, id: Long) : ViewModel() {
    val bake = repo.bake(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val readings = repo.aliquotReadings(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class VagusViewModel(repo: StarterRepository) : ViewModel() {
    val feedings = repo.feedings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
