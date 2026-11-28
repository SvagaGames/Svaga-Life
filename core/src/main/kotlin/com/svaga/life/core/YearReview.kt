package com.svaga.life.core

import java.time.LocalDate

/** "The hero's year": deeds by day (for the heat map), months, what grew, and the best moments. */
data class YearReview(
    val year: Int,
    val deedsByDay: Map<LocalDate, Int>,
    val deeds: Int,
    val activeDays: Int,
    val xp: Int,
    val gold: Int,
    val crits: Int,
    val perfectDays: Int,
    val bosses: Int,
    val focusMinutes: Int,
    val topStat: Stat?,
    val xpByStat: Map<Stat, Int>,
    val months: List<Int>,
    val bestDay: LocalDate?,
    val longestRun: Int,
)

object Year {
    fun review(s: GameState, year: Int): YearReview {
        val ev = s.events.filter { it.day.year == year }
        val deeds = ev.filter { it.ritualId != null || it.questId != null || it.source == Source.TIMER }
        val byDay = deeds.groupingBy { it.day }.eachCount()
        val xpByStat = Stat.entries.associateWith { st -> ev.sumOf { it.xp[st] ?: 0 } }.filterValues { it > 0 }
        val months = (1..12).map { m -> deeds.count { it.day.monthValue == m } }
        // the longest run of days in a row with at least one deed
        var run = 0
        var best = 0
        var prev: LocalDate? = null
        for (d in byDay.keys.sorted()) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return YearReview(
            year = year,
            deedsByDay = byDay,
            deeds = deeds.size,
            activeDays = byDay.size,
            xp = ev.sumOf { it.totalXp },
            gold = ev.sumOf { it.gold }.coerceAtLeast(0),
            crits = ev.count { it.crit },
            perfectDays = s.granted.count { it.startsWith("perfect:$year") },
            bosses = s.bosses.count { b -> b.defeatedAt != null && java.time.Instant.ofEpochMilli(b.defeatedAt).atZone(java.time.ZoneId.systemDefault()).year == year },
            focusMinutes = ev.filter { it.source == Source.TIMER }.sumOf { it.amount },
            topStat = xpByStat.maxByOrNull { it.value }?.key,
            xpByStat = xpByStat,
            months = months,
            bestDay = byDay.maxByOrNull { it.value }?.key,
            longestRun = best,
        )
    }
}
