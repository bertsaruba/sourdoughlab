package com.meditationtimer

import com.meditationtimer.data.Mood
import com.meditationtimer.data.SessionEntity
import com.meditationtimer.data.computeStats
import com.meditationtimer.timer.AMBIENT_SAMPLE_RATE
import com.meditationtimer.timer.Ambient
import com.meditationtimer.timer.TONE_FREQUENCIES
import com.meditationtimer.timer.ambientLoop
import com.meditationtimer.timer.TONE_SAMPLE_RATE
import com.meditationtimer.timer.intervalGongTimes
import com.meditationtimer.timer.toneLoop
import kotlin.math.abs
import org.junit.Assert.assertTrue
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicTest {

    private val today = LocalDate.of(2026, 12, 13)

    private fun session(daysAgo: Long, minutes: Int = 20, after: Mood? = null) = SessionEntity(
        startedAt = today.minusDays(daysAgo).atTime(7, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
        plannedMinutes = minutes,
        meditatedSeconds = minutes * 60,
        completed = true,
        moodBefore = Mood.TENSE.name,
        moodAfter = after?.name,
    )

    private fun stats(vararg sessions: SessionEntity) = computeStats(sessions.toList(), today, ZoneOffset.UTC)

    @Test
    fun `interval gongs every five minutes, none at start or end`() {
        assertEquals(listOf(5L, 10L, 15L), intervalGongTimes(20 * 60_000L).map { it / 60_000 })
        assertEquals(emptyList<Long>(), intervalGongTimes(5 * 60_000L))
    }

    @Test
    fun `streak counts consecutive days and survives until a day is missed`() {
        assertEquals(3, stats(session(0), session(1), session(2), session(5)).currentStreak)
        assertEquals(2, stats(session(1), session(2)).currentStreak)
        assertEquals(0, stats(session(2), session(3)).currentStreak)
    }

    @Test
    fun `longest streak, totals and week`() {
        val s = stats(session(0, 20), session(0, 10), session(4), session(5), session(6), session(9))
        assertEquals(1, s.currentStreak)
        assertEquals(3, s.longestStreak)
        assertEquals(6, s.sessionCount)
        assertEquals(110, s.totalMinutes)
        assertEquals(listOf(20, 20, 20, 0, 0, 0, 30), s.lastSevenDays.map { it.minutes })
    }

    @Test
    fun `ended relaxed only counts sessions with a check-out`() {
        val s = stats(session(0, after = Mood.RELAXED), session(1, after = Mood.TENSE), session(2))
        assertEquals(1, s.endedRelaxed)
        assertEquals(2, s.checkedOut)
    }

    @Test
    fun `no sessions`() {
        val s = stats()
        assertEquals(0, s.currentStreak)
        assertEquals(0, s.longestStreak)
        assertEquals(7, s.lastSevenDays.size)
    }

    @Test
    fun `background tone loops without a seam`() {
        for (hz in TONE_FREQUENCIES) {
            val loop = toneLoop(hz)
            assertEquals(4 * TONE_SAMPLE_RATE, loop.size)
            // The jump from the last sample back to the first is no bigger than any other step.
            val largestStep = (1 until loop.size).maxOf { abs(loop[it] - loop[it - 1]) }
            assertTrue(abs(loop[0] - loop[loop.size - 1]) <= largestStep)
        }
    }

    @Test
    fun `every ambient sound is audible, never clips and loops without a seam`() {
        val choices = Ambient.entries.map { setOf(it) } + listOf(Ambient.entries.toSet())
        for (choice in choices) {
            val loop = ambientLoop(choice)
            assertEquals(20 * AMBIENT_SAMPLE_RATE, loop.size)
            val peak = loop.maxOf { abs(it.toInt()) }
            assertTrue("$choice too quiet", peak > 6_000)
            assertTrue("$choice clips", peak < Short.MAX_VALUE)
            val largestStep = (1 until loop.size).maxOf { abs(loop[it] - loop[it - 1]) }
            assertTrue("$choice has a seam", abs(loop[0] - loop[loop.size - 1]) <= largestStep)
            // Sound all the way through: no second of the loop is silent.
            for (second in 0 until 20) {
                val slice = loop.slice(second * AMBIENT_SAMPLE_RATE until (second + 1) * AMBIENT_SAMPLE_RATE)
                assertTrue("$choice silent at $second s", slice.maxOf { abs(it.toInt()) } > 300)
            }
        }
    }

    @Test
    fun `ambient choice is stored and read back`() {
        val chosen = setOf(Ambient.FOREST, Ambient.WAVES)
        assertEquals("WAVES,FOREST", Ambient.format(chosen))
        assertEquals(chosen, Ambient.parse("WAVES,FOREST"))
        assertEquals(emptySet<Ambient>(), Ambient.parse(""))
        assertEquals(emptySet<Ambient>(), Ambient.parse(null))
        assertEquals(setOf(Ambient.FIRE), Ambient.parse("FIRE,SOMETHING_OLD"))
    }
}
