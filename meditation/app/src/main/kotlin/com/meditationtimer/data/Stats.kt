package com.meditationtimer.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayTotal(val date: LocalDate, val minutes: Int)

data class Stats(
    val sessionCount: Int,
    val totalMinutes: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    /** Oldest first, always 7 entries ending today. */
    val lastSevenDays: List<DayTotal>,
    /** Sessions with a check-out that ended [Mood.RELAXED], and how many had a check-out at all. */
    val endedRelaxed: Int,
    val checkedOut: Int,
)

fun computeStats(
    sessions: List<SessionEntity>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): Stats {
    val secondsByDay = sessions
        .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        .mapValues { (_, list) -> list.sumOf { it.meditatedSeconds } }
    val days = secondsByDay.keys

    // A streak stays alive until a full day is missed, so it may end yesterday.
    var cursor = if (today in days) today else today.minusDays(1)
    var current = 0
    while (cursor in days) {
        current++
        cursor = cursor.minusDays(1)
    }

    var longest = 0
    var run = 0
    var previous: LocalDate? = null
    for (day in days.sorted()) {
        run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
        longest = maxOf(longest, run)
        previous = day
    }

    val week = (6 downTo 0).map { back ->
        val date = today.minusDays(back.toLong())
        DayTotal(date, (secondsByDay[date] ?: 0) / 60)
    }

    val withCheckOut = sessions.filter { it.moodAfter != null }
    return Stats(
        sessionCount = sessions.size,
        totalMinutes = sessions.sumOf { it.meditatedSeconds } / 60,
        currentStreak = current,
        longestStreak = longest,
        lastSevenDays = week,
        endedRelaxed = withCheckOut.count { it.moodAfter == Mood.RELAXED.name },
        checkedOut = withCheckOut.size,
    )
}
