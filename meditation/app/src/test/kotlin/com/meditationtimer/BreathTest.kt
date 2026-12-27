package com.meditationtimer

import android.content.SharedPreferences
import com.meditationtimer.breath.BreathPattern
import com.meditationtimer.breath.BreathPhase
import com.meditationtimer.breath.BreathRun
import com.meditationtimer.breath.BreathSettings
import com.meditationtimer.breath.BreathSettingsStore
import com.meditationtimer.breath.Cue
import com.meditationtimer.breath.SAMPLE_RATE
import com.meditationtimer.breath.breathNoise
import com.meditationtimer.breath.circleFraction
import com.meditationtimer.breath.cueSchedule
import com.meditationtimer.breath.cyclesFor
import com.meditationtimer.breath.warmVoice
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathTest {

    private val reset = BreathPattern.RESET
    private val gentle = BreathPattern.GENTLE

    @Test
    fun `default pattern changes phase exactly at 0, 4, 8, 14 and 18 seconds`() {
        fun at(ms: Long) = reset.positionAt(ms).let { Triple(it.cycle, it.phase, it.second) }
        assertEquals(Triple(0, BreathPhase.IN, 1), at(0))
        assertEquals(Triple(0, BreathPhase.IN, 4), at(3_999))
        assertEquals(Triple(0, BreathPhase.HOLD_IN, 1), at(4_000))
        assertEquals(Triple(0, BreathPhase.HOLD_IN, 4), at(7_999))
        assertEquals(Triple(0, BreathPhase.OUT, 1), at(8_000))
        assertEquals(Triple(0, BreathPhase.OUT, 6), at(13_999))
        assertEquals(Triple(0, BreathPhase.HOLD_OUT, 1), at(14_000))
        assertEquals(Triple(0, BreathPhase.HOLD_OUT, 4), at(17_999))
        assertEquals(Triple(1, BreathPhase.IN, 1), at(18_000))
    }

    @Test
    fun `phases set to zero are skipped completely`() {
        assertEquals(10_000L, gentle.cycleMs)
        assertEquals(listOf(BreathPhase.IN, BreathPhase.OUT), gentle.segments.map { it.phase })
        assertEquals(BreathPhase.OUT, gentle.positionAt(4_000).phase)
        assertEquals(BreathPhase.IN, gentle.positionAt(10_000).phase)

        val cues = cueSchedule(gentle, spokenCues = true, spokenCounts = true)
        assertEquals(listOf("In", "Out"), cues.filterIsInstance<Cue.Speak>().map { it.word })
        assertEquals(listOf(0L, 4_000L), cues.filterIsInstance<Cue.PhaseChange>().map { it.atMs })
    }

    @Test
    fun `session length rounds to whole cycles, at least one`() {
        assertEquals(17, cyclesFor(5, reset))
        assertEquals(306_000L, cyclesFor(5, reset) * reset.cycleMs)
        assertEquals(3, cyclesFor(1, reset))
        assertEquals(2, cyclesFor(1, BreathPattern(8, 8, 12, 8)))
        assertEquals(30, cyclesFor(5, gentle))
    }

    @Test
    fun `hold is announced half a second early so the count starts on the first second`() {
        val spoken = cueSchedule(reset, spokenCues = true, spokenCounts = true)
            .filterIsInstance<Cue.Speak>().map { it.atMs to it.word }
        assertEquals(
            listOf(
                0L to "In", 3_500L to "Hold", 4_000L to "1", 5_000L to "2", 6_000L to "3", 7_000L to "4",
                8_000L to "Out", 13_500L to "Hold", 14_000L to "1", 15_000L to "2", 16_000L to "3", 17_000L to "4",
            ),
            spoken,
        )
        // No numbers are spoken during IN or OUT.
        assertTrue(spoken.none { (at, word) -> word.toIntOrNull() != null && (at < 4_000 || at in 8_000..13_999) })
    }

    @Test
    fun `cue switches are independent`() {
        val cuesOnly = cueSchedule(reset, spokenCues = true, spokenCounts = false).filterIsInstance<Cue.Speak>()
        assertEquals(listOf(0L to "In", 4_000L to "Hold", 8_000L to "Out", 14_000L to "Hold"), cuesOnly.map { it.atMs to it.word })
        val countsOnly = cueSchedule(reset, spokenCues = false, spokenCounts = true).filterIsInstance<Cue.Speak>()
        assertEquals(listOf("1", "2", "3", "4", "1", "2", "3", "4"), countsOnly.map { it.word })
        assertTrue(cueSchedule(reset, spokenCues = false, spokenCounts = false).none { it is Cue.Speak })
    }

    @Test
    fun `pause abandons the current cycle and resume restarts it at IN`() {
        val started = BreathRun.start(reset, totalCycles = 17, nowMs = 1_000)
        // 2 full cycles (36 s) plus 9 s into the third, in the OUT phase.
        val paused = started.paused(nowMs = 1_000 + 45_000)
        assertTrue(paused.paused)
        assertEquals(36_000L, paused.elapsedMs(nowMs = 999_999))

        val resumed = paused.resumed(nowMs = 500_000)
        assertFalse(resumed.paused)
        val position = reset.positionAt(resumed.elapsedMs(nowMs = 500_000))
        assertEquals(2, position.cycle)
        assertEquals(BreathPhase.IN, position.phase)
        assertEquals(0L, position.msIntoPhase)
        assertEquals(BreathPhase.HOLD_IN, reset.positionAt(resumed.elapsedMs(nowMs = 504_000)).phase)
    }

    @Test
    fun `elapsed time never runs past the end of the session`() {
        val run = BreathRun.start(gentle, totalCycles = 6, nowMs = 0)
        assertEquals(60_000L, run.totalMs)
        assertEquals(60_000L, run.elapsedMs(nowMs = 75_000))
    }

    @Test
    fun `circle grows on in, holds, shrinks on out, holds`() {
        fun fraction(ms: Long) = circleFraction(reset.positionAt(ms))
        assertEquals(0f, fraction(0), 0.001f)
        assertEquals(0.5f, fraction(2_000), 0.001f)
        assertEquals(1f, fraction(4_000), 0.001f)
        assertEquals(1f, fraction(7_999), 0.001f)
        assertEquals(0.5f, fraction(11_000), 0.001f)
        assertEquals(0f, fraction(14_000), 0.001f)
        assertEquals(0f, fraction(17_999), 0.001f)
    }

    @Test
    fun `breath sound lasts exactly as long as the phase and has no clicks`() {
        for (seconds in listOf(2, 4, 7, 12)) {
            for (inhale in listOf(true, false)) {
                val samples = breathNoise(seconds * 1000L, inhale)
                assertEquals(seconds * SAMPLE_RATE, samples.size)
                assertTrue(abs(samples.first().toInt()) < 400)
                assertTrue(abs(samples.last().toInt()) < 400)
                assertTrue(samples.maxOf { abs(it.toInt()) } > 10_000)
            }
        }
    }

    @Test
    fun `warm voice keeps length and loudness and tames the top end`() {
        val rate = 22_050
        val mixed = ShortArray(rate) {
            (10_000 * sin(2 * PI * 200 * it / rate) + 10_000 * sin(2 * PI * 6_000 * it / rate)).toInt().toShort()
        }
        // How strongly one frequency is present in a signal.
        fun strength(samples: ShortArray, hz: Int): Double {
            var re = 0.0
            var im = 0.0
            for (i in samples.indices) {
                re += samples[i] * sin(2 * PI * hz * i / rate)
                im += samples[i] * kotlin.math.cos(2 * PI * hz * i / rate)
            }
            return kotlin.math.hypot(re, im)
        }

        val warmed = warmVoice(mixed, rate)
        assertEquals(mixed.size, warmed.size)
        assertEquals(mixed.maxOf { abs(it.toInt()) }.toDouble(), warmed.maxOf { abs(it.toInt()) }.toDouble(), 600.0)
        assertEquals(1.0, strength(mixed, 6_000) / strength(mixed, 200), 0.01)
        assertTrue(strength(warmed, 6_000) / strength(warmed, 200) < 0.3)
    }

    @Test
    fun `settings survive an app restart`() {
        val disk = FakePrefs()
        val changed = BreathSettings(
            inS = 5, holdInS = 0, outS = 9, holdOutS = 2, minutes = 10,
            spokenCues = false, spokenCounts = false, breathVolume = 35, voiceVolume = 100, vibrate = true,
            toneHz = 528, toneVolume = 45,
            ambient = setOf(com.meditationtimer.timer.Ambient.WAVES, com.meditationtimer.timer.Ambient.FOREST), ambientVolume = 65,
        )
        BreathSettingsStore(disk).apply {
            save(changed)
            safetyShown = true
        }
        // A new store on the same preferences is what the app gets after a restart.
        val afterRestart = BreathSettingsStore(disk)
        assertEquals(changed, afterRestart.load())
        assertTrue(afterRestart.safetyShown)
    }

    @Test
    fun `first run has the spec defaults and out of range values are clamped`() {
        val defaults = BreathSettingsStore(FakePrefs()).load()
        assertEquals(BreathSettings(4, 4, 6, 4, 5, true, true, 60, 80, false), defaults)
        assertEquals(BreathPattern.RESET, defaults.pattern)

        val clamped = BreathSettings(inS = 1, holdInS = 9, outS = 13, holdOutS = -1, minutes = 7, breathVolume = 140, toneHz = 400).clamped()
        assertEquals(BreathSettings(inS = 2, holdInS = 8, outS = 12, holdOutS = 0, minutes = 5, breathVolume = 100), clamped)
    }
}

/** In-memory SharedPreferences: enough to prove that what is saved is what is loaded. */
private class FakePrefs : SharedPreferences {
    private val values = HashMap<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, default: String?): String? = values[key] as String? ?: default
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, default: MutableSet<String>?): MutableSet<String>? =
        values[key] as MutableSet<String>? ?: default
    override fun getInt(key: String, default: Int): Int = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long): Long = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float): Float = values[key] as Float? ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean = values[key] as Boolean? ?: default
    override fun contains(key: String): Boolean = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = HashMap<String, Any?>()
        private fun put(key: String, value: Any?) = apply { pending[key] = value }
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, value: MutableSet<String>?) = put(key, value)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { values.clear() }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { values.putAll(pending) }
    }
}
