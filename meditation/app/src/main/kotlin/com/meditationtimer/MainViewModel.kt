package com.meditationtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.meditationtimer.data.MeditationDatabase
import com.meditationtimer.data.Mood
import com.meditationtimer.data.SessionEntity
import com.meditationtimer.timer.Ambient
import com.meditationtimer.timer.Phase
import com.meditationtimer.timer.TimerService
import com.meditationtimer.timer.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = MeditationDatabase.get(app).sessions()
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val phase: StateFlow<Phase> = TimerState.phase

    val sessions: StateFlow<List<SessionEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _minutes = MutableStateFlow(prefs.getInt(KEY_MINUTES, 20))
    val minutes = _minutes.asStateFlow()

    private val _countdown = MutableStateFlow(prefs.getInt(KEY_COUNTDOWN, 10))
    val countdown = _countdown.asStateFlow()

    /** Background tone during the meditation, in Hz; 0 is off. */
    private val _toneHz = MutableStateFlow(prefs.getInt(KEY_TONE_HZ, 0))
    val toneHz = _toneHz.asStateFlow()

    private val _toneVolume = MutableStateFlow(prefs.getInt(KEY_TONE_VOLUME, 30))
    val toneVolume = _toneVolume.asStateFlow()

    private val _ambient = MutableStateFlow(Ambient.parse(prefs.getString(KEY_AMBIENT, "")))
    val ambient = _ambient.asStateFlow()

    private val _ambientVolume = MutableStateFlow(prefs.getInt(KEY_AMBIENT_VOLUME, 40))
    val ambientVolume = _ambientVolume.asStateFlow()

    fun toggleAmbient(sound: Ambient) {
        _ambient.value = if (sound in _ambient.value) _ambient.value - sound else _ambient.value + sound
        prefs.edit().putString(KEY_AMBIENT, Ambient.format(_ambient.value)).apply()
    }

    fun setAmbientVolume(percent: Int) {
        _ambientVolume.value = percent.coerceIn(0, 100)
        prefs.edit().putInt(KEY_AMBIENT_VOLUME, _ambientVolume.value).apply()
    }

    fun setToneHz(hz: Int) {
        _toneHz.value = hz
        prefs.edit().putInt(KEY_TONE_HZ, hz).apply()
    }

    fun setToneVolume(percent: Int) {
        _toneVolume.value = percent.coerceIn(0, 100)
        prefs.edit().putInt(KEY_TONE_VOLUME, _toneVolume.value).apply()
    }

    fun changeMinutes(delta: Int) {
        _minutes.value = (_minutes.value + delta).coerceIn(MIN_MINUTES, MAX_MINUTES)
        prefs.edit().putInt(KEY_MINUTES, _minutes.value).apply()
    }

    fun changeCountdown(delta: Int) {
        _countdown.value = (_countdown.value + delta).coerceIn(0, MAX_COUNTDOWN)
        prefs.edit().putInt(KEY_COUNTDOWN, _countdown.value).apply()
    }

    fun start(moodBefore: Mood, note: String) {
        TimerService.start(
            getApplication(), _minutes.value, _countdown.value, moodBefore.name, note.cleaned(),
            toneHz = _toneHz.value, toneVolume = _toneVolume.value,
            ambient = _ambient.value, ambientVolume = _ambientVolume.value,
        )
    }

    fun stop() = TimerService.stop(getApplication())

    /** Stores the check-out feeling and note (either may be missing) and returns to the start screen. */
    fun checkOut(sessionId: Long, mood: Mood?, note: String) {
        viewModelScope.launch {
            dao.checkOut(sessionId, mood?.name, note.cleaned())
            // A new session can't have started meanwhile, but never clobber a live one.
            val current = TimerState.phase.value
            if (current is Phase.Finished) TimerState.phase.compareAndSet(current, Phase.Idle)
        }
    }

    fun delete(sessionId: Long) {
        viewModelScope.launch { dao.delete(sessionId) }
    }

    private fun String.cleaned(): String? = trim().ifEmpty { null }

    companion object {
        const val STEP_MINUTES = 5
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 120
        const val STEP_COUNTDOWN = 5
        const val MAX_COUNTDOWN = 60
        private const val KEY_MINUTES = "minutes"
        private const val KEY_COUNTDOWN = "countdown"
        private const val KEY_TONE_HZ = "toneHz"
        private const val KEY_TONE_VOLUME = "toneVolume"
        private const val KEY_AMBIENT = "ambient"
        private const val KEY_AMBIENT_VOLUME = "ambientVolume"
    }
}
