package com.meditationtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.meditationtimer.breath.BreathService
import com.meditationtimer.breath.BreathSession
import com.meditationtimer.breath.BreathSettings
import com.meditationtimer.breath.BreathSettingsStore
import com.meditationtimer.breath.BreathState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BreathViewModel(app: Application) : AndroidViewModel(app) {

    private val store = BreathSettingsStore(app.getSharedPreferences(BreathSettingsStore.PREFS_NAME, Context.MODE_PRIVATE))

    val state: StateFlow<BreathState> = BreathSession.state

    private val _settings = MutableStateFlow(store.load())
    val settings = _settings.asStateFlow()

    val safetyShown: Boolean get() = store.safetyShown

    fun update(change: (BreathSettings) -> BreathSettings) {
        _settings.value = change(_settings.value).clamped()
        store.save(_settings.value)
    }

    fun start() {
        store.safetyShown = true
        BreathService.start(getApplication())
    }

    fun pause() = BreathService.pause(getApplication())
    fun resume() = BreathService.resume(getApplication())
    fun stop() = BreathService.stop(getApplication())

    /** Leaves the "Rest" screen. */
    fun done() {
        BreathSession.state.compareAndSet(BreathState.Finished, BreathState.Idle)
    }
}
