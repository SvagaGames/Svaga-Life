package com.svaga.life.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A reward on a track: gold, chests, eggs and starry eggs. */
data class Prize(val gold: Int = 0, val chests: Int = 0, val eggs: Int = 0, val rareEggs: Int = 0)

private fun give(s: GameState, p: Prize, key: String, id: String, day: LocalDate, now: Long, title: String): GameState {
    val events = if (p.gold > 0) s.events + Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = p.gold) else s.events
    return s.copy(
        events = events, granted = s.granted + key,
        chests = s.chests + p.chests, eggs = s.eggs + p.eggs, rareEggs = s.rareEggs + p.rareEggs,
    )
}

/**
 * The season track: experience earned this season opens steps with rewards. Everyone has their own track;
 * the leaderboard among friends compares the same number.
 */
object SeasonTrack {
    data class Mark(val xp: Int, val prize: Prize)

    val MARKS = listOf(
        Mark(500, Prize(gold = 100)),
        Mark(1500, Prize(chests = 1)),
        Mark(3000, Prize(eggs = 1)),
        Mark(5000, Prize(gold = 300, chests = 1)),
        Mark(8000, Prize(chests = 2)),
        Mark(12000, Prize(rareEggs = 1, gold = 500)),
    )

    private fun key(today: LocalDate, i: Int) = "st:${Rules.seasonOf(today).key}:$i"

    fun xp(s: GameState, today: LocalDate) = Rules.seasonXp(s, today)
    fun claimed(s: GameState, today: LocalDate, i: Int) = key(today, i) in s.granted
    fun ready(s: GameState, today: LocalDate, i: Int) = !claimed(s, today, i) && xp(s, today) >= MARKS[i].xp

    /** Steps taken this season and the next mark, for a progress bar. */
    fun reached(s: GameState, today: LocalDate) = MARKS.count { xp(s, today) >= it.xp }

    fun claim(s: GameState, today: LocalDate, i: Int, now: Long, id: String, title: String): GameState? {
        if (i !in MARKS.indices || !ready(s, today, i)) return null
        return give(s, MARKS[i].prize, key(today, i), id, today, now, title)
    }
}

/**
 * The newcomer's first week: one small goal a day with a clear reward. Day [n] opens on the hero's n-th day and can be
 * caught up later: what counts is the most deeds done in one day since it opened. The card goes away after 14 days.
 */
object Newbie {
    data class Goal(val day: Int, val kind: String, val need: Int, val prize: Prize)

    val GOALS = listOf(
        Goal(1, "ritual", 1, Prize(gold = 50)),
        Goal(2, "ritual", 2, Prize(chests = 1)),
        Goal(3, "quest", 1, Prize(gold = 100)),
        Goal(4, "deed", 3, Prize(eggs = 1)),
        Goal(5, "focus", 1, Prize(chests = 1)),
        Goal(6, "quest", 2, Prize(gold = 150)),
        Goal(7, "deed", 4, Prize(rareEggs = 1)),
    )

    const val SHOWN_DAYS = 14

    fun dayOf(s: GameState, today: LocalDate): Int =
        s.hero?.let { ChronoUnit.DAYS.between(it.createdDay, today).toInt() + 1 } ?: 0

    private fun key(g: Goal) = "nb:${g.day}"
    fun claimed(s: GameState, g: Goal) = key(g) in s.granted
    fun open(s: GameState, today: LocalDate, g: Goal) = dayOf(s, today) >= g.day

    private fun counts(e: Event, kind: String) = when (kind) {
        "ritual" -> e.ritualId != null
        "quest" -> e.questId != null
        "focus" -> e.source == Source.TIMER
        else -> e.ritualId != null || e.questId != null || e.source == Source.TIMER
    }

    /** The best single day since the goal opened. */
    fun progress(s: GameState, g: Goal): Int {
        val from = s.hero?.createdDay?.plusDays((g.day - 1).toLong()) ?: return 0
        return s.events.filter { !it.day.isBefore(from) && counts(it, g.kind) }.groupBy { it.day }.values.maxOfOrNull { it.size } ?: 0
    }

    fun ready(s: GameState, today: LocalDate, g: Goal) = open(s, today, g) && !claimed(s, g) && progress(s, g) >= g.need

    fun done(s: GameState) = GOALS.all { claimed(s, it) }

    /** The goal to show today: the first one open and not yet taken. */
    fun current(s: GameState, today: LocalDate): Goal? {
        if (s.hero == null || done(s) || dayOf(s, today) > SHOWN_DAYS) return null
        return GOALS.firstOrNull { open(s, today, it) && !claimed(s, it) }
    }

    fun claim(s: GameState, today: LocalDate, day: Int, now: Long, id: String, title: String): GameState? {
        val g = GOALS.firstOrNull { it.day == day } ?: return null
        if (!ready(s, today, g)) return null
        return give(s, g.prize, key(g), id, today, now, title)
    }
}
