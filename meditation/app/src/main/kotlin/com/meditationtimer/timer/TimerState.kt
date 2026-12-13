package com.meditationtimer.timer

import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Phase {
    data object Idle : Phase
    data class Countdown(val secondsLeft: Int) : Phase
    data class Running(val elapsedMs: Long, val totalMs: Long) : Phase
    /** The session is saved as [sessionId]; only the check-out feeling is still missing. */
    data class Finished(val sessionId: Long, val completed: Boolean) : Phase
}

/** Process-wide session state, written by [TimerService] and observed by the UI. */
object TimerState {
    val phase = MutableStateFlow<Phase>(Phase.Idle)
}

const val GONG_INTERVAL_MS = 5 * 60_000L

/** Sessions ended before this are thrown away instead of saved. */
const val MIN_SAVED_MS = 60_000L

/** Elapsed times of the interval gongs: every 5 minutes, excluding the start and the end. */
fun intervalGongTimes(totalMs: Long): List<Long> =
    generateSequence(GONG_INTERVAL_MS) { it + GONG_INTERVAL_MS }.takeWhile { it < totalMs }.toList()
