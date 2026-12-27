package com.meditationtimer.breath

import kotlin.math.roundToInt

enum class BreathPhase(val word: String) {
    IN("In"),
    HOLD_IN("Hold"),
    OUT("Out"),
    HOLD_OUT("Hold"),
}

/** One phase of a cycle that actually happens (its duration is not zero). */
data class Segment(val phase: BreathPhase, val startMs: Long, val durationMs: Long)

/** Where a moment falls inside the session. [second] counts from 1. */
data class PhasePosition(val cycle: Int, val phase: BreathPhase, val msIntoPhase: Long, val phaseMs: Long) {
    val second: Int get() = (msIntoPhase / 1000).toInt() + 1
}

data class BreathPattern(val inS: Int, val holdInS: Int, val outS: Int, val holdOutS: Int) {

    val cycleMs: Long get() = (inS + holdInS + outS + holdOutS) * 1000L

    /** As stored in the history, e.g. `4-4-6-4`. */
    val label: String get() = "$inS-$holdInS-$outS-$holdOutS"

    /** Phases in order; a phase set to 0 s is left out entirely. */
    val segments: List<Segment>
        get() {
            var start = 0L
            return listOf(
                BreathPhase.IN to inS,
                BreathPhase.HOLD_IN to holdInS,
                BreathPhase.OUT to outS,
                BreathPhase.HOLD_OUT to holdOutS,
            ).mapNotNull { (phase, seconds) ->
                val segment = Segment(phase, start, seconds * 1000L)
                start += segment.durationMs
                segment.takeIf { seconds > 0 }
            }
        }

    /** The whole session is derived from elapsed time alone, so nothing can drift. */
    fun positionAt(elapsedMs: Long): PhasePosition {
        val cycle = (elapsedMs / cycleMs).toInt()
        val inCycle = elapsedMs % cycleMs
        val segment = segments.last { it.startMs <= inCycle }
        return PhasePosition(cycle, segment.phase, inCycle - segment.startMs, segment.durationMs)
    }

    companion object {
        val RESET = BreathPattern(4, 4, 6, 4)
        val GENTLE = BreathPattern(4, 0, 6, 0)
    }
}

/** Sessions always end on a completed cycle: the nearest whole number of cycles, at least one. */
fun cyclesFor(sessionMinutes: Int, pattern: BreathPattern): Int =
    (sessionMinutes * 60_000.0 / pattern.cycleMs).roundToInt().coerceAtLeast(1)

/**
 * The state of a running session. Immutable: pausing and resuming make a new copy, and both the
 * audio engine and the screen compute everything else from [elapsedMs] on the same clock.
 */
data class BreathRun(
    val pattern: BreathPattern,
    val totalCycles: Int,
    /** Cycles already completed when the clock was last (re)started. */
    val baseCycles: Int,
    /** Monotonic time at which cycle [baseCycles] began. */
    val anchorMs: Long,
    val paused: Boolean,
) {
    val totalMs: Long get() = totalCycles * pattern.cycleMs

    fun elapsedMs(nowMs: Long): Long {
        val base = baseCycles * pattern.cycleMs
        return if (paused) base else (base + nowMs - anchorMs).coerceAtMost(totalMs)
    }

    /** The cycle in progress is abandoned: a later resume starts it again from IN. */
    fun paused(nowMs: Long): BreathRun =
        if (paused) this
        else copy(baseCycles = (elapsedMs(nowMs) / pattern.cycleMs).toInt().coerceAtMost(totalCycles - 1), paused = true)

    fun resumed(nowMs: Long): BreathRun = if (paused) copy(anchorMs = nowMs, paused = false) else this

    companion object {
        fun start(pattern: BreathPattern, totalCycles: Int, nowMs: Long) =
            BreathRun(pattern, totalCycles, baseCycles = 0, anchorMs = nowMs, paused = false)
    }
}

/** Something that happens at a fixed offset inside every cycle. */
sealed interface Cue {
    val atMs: Long

    /** Start the inhale or exhale sound. */
    data class Breath(override val atMs: Long, val inhale: Boolean) : Cue

    data class Speak(override val atMs: Long, val word: String) : Cue

    /** A new phase starts: vibration, and the tone that stands in for a missing voice. */
    data class PhaseChange(override val atMs: Long) : Cue
}

/** How long before a hold "Hold" is spoken when counting, so that "1" lands on the first second. */
const val HOLD_LEAD_MS = 500L

fun cueSchedule(pattern: BreathPattern, spokenCues: Boolean, spokenCounts: Boolean): List<Cue> {
    val cues = mutableListOf<Cue>()
    for (segment in pattern.segments) {
        val start = segment.startMs
        cues += Cue.PhaseChange(start)
        when (segment.phase) {
            BreathPhase.IN, BreathPhase.OUT -> {
                cues += Cue.Breath(start, inhale = segment.phase == BreathPhase.IN)
                if (spokenCues) cues += Cue.Speak(start, segment.phase.word)
            }
            BreathPhase.HOLD_IN, BreathPhase.HOLD_OUT -> {
                // A hold always follows a breath of at least 2 s, so the lead never goes below zero.
                if (spokenCues) cues += Cue.Speak(if (spokenCounts) start - HOLD_LEAD_MS else start, "Hold")
                if (spokenCounts) {
                    for (second in 1..(segment.durationMs / 1000).toInt()) {
                        cues += Cue.Speak(start + (second - 1) * 1000L, "$second")
                    }
                }
            }
        }
    }
    return cues.sortedBy { it.atMs }
}

/** Circle size from 0 (small) to 1 (large): grows on IN, shrinks on OUT, still during holds. */
fun circleFraction(position: PhasePosition): Float {
    val t = (position.msIntoPhase.toFloat() / position.phaseMs).coerceIn(0f, 1f)
    val eased = t * t * (3 - 2 * t)
    return when (position.phase) {
        BreathPhase.IN -> eased
        BreathPhase.HOLD_IN -> 1f
        BreathPhase.OUT -> 1f - eased
        BreathPhase.HOLD_OUT -> 0f
    }
}
