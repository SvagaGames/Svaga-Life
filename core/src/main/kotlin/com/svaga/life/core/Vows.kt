package com.svaga.life.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * "Holding on": giving up a bad habit. Every day the player confirms "I'm holding on" for a little Spirit;
 * milestones (3 … 365 days) bring gold and chests. A slip is not punished: the count starts again, the record stays.
 */
object Vows {
    const val MAX_ACTIVE = 5
    const val DAILY_XP = 10
    /** Days -> gold; chests on the big ones. */
    val MILESTONES = listOf(3 to 50, 7 to 100, 14 to 200, 30 to 400, 60 to 600, 100 to 1000, 180 to 1500, 365 to 3000)
    val CHEST_AT = setOf(30, 100, 365)

    data class Template(val code: String, val emoji: String, val title: Text2)

    val TEMPLATES = listOf(
        Template("sweets", "🍬", Text2("Без сладкого", "No sweets")),
        Template("fastfood", "🍔", Text2("Без фастфуда", "No fast food")),
        Template("doomscroll", "📱", Text2("Без бесконечной ленты", "No doomscrolling")),
        Template("phonebed", "🌙", Text2("Без телефона в кровати", "No phone in bed")),
        Template("smoking", "🚭", Text2("Без сигарет", "No cigarettes")),
        Template("alcohol", "🥤", Text2("Без алкоголя", "No alcohol")),
        Template("soda", "🧃", Text2("Без газировки", "No soda")),
        Template("shopping", "🛒", Text2("Без импульсивных покупок", "No impulse buys")),
        Template("coffee", "☕", Text2("Без кофе после обеда", "No coffee after lunch")),
        Template("swearing", "🤐", Text2("Без ругани", "No swearing")),
    )

    fun active(s: GameState): List<Vow> = s.vows.filter { !it.archived }

    /** Whole days held: the start day counts as day 0. */
    fun days(v: Vow, today: LocalDate): Int = ChronoUnit.DAYS.between(v.startedDay, today).toInt().coerceAtLeast(0)

    fun best(v: Vow, today: LocalDate): Int = maxOf(v.bestDays, days(v, today))

    fun nextMilestone(v: Vow, today: LocalDate): Int? = MILESTONES.map { it.first }.firstOrNull { it > days(v, today) }

    fun questId(v: Vow) = "vow:${v.id}"

    fun checkedOn(s: GameState, v: Vow, day: LocalDate) = Rules.questDoneOn(s, questId(v), day)

    fun add(s: GameState, id: String, title: String, emoji: String, today: LocalDate): GameState? {
        if (title.isBlank() || active(s).size >= MAX_ACTIVE) return null
        return s.copy(vows = s.vows + Vow(id, title.trim().take(40), emoji.ifBlank { "🛡️" }, today))
    }

    /** "I'm holding on today": a little Spirit once a day. */
    fun check(s: GameState, v: Vow, day: LocalDate, now: Long, id: String): Done {
        val lvl = Rules.heroLevel(s).level
        if (s.hero == null) return Done(s, null, lvl, lvl, Refusal.NO_HERO)
        if (checkedOn(s, v, day)) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        val xp = Rules.spread(DAILY_XP, listOf(Stat.SPI), Source.MANUAL, 1.0, s.hero.heroClass, Home.bonus(s))
        val total = xp.values.sum()
        return Rules.record(s, Event(id, day, now, questId = questId(v), title = v.emoji + " " + v.title, source = Source.MANUAL, xp = xp, gold = Rules.goldFor(s, total, listOf(Stat.SPI))))
    }

    /** Milestones reached and not yet paid: (days, gold). */
    fun due(s: GameState, v: Vow, today: LocalDate): List<Pair<Int, Int>> =
        MILESTONES.filter { (d, _) -> days(v, today) >= d && "vow:${v.id}:$d" !in s.granted }

    /** Pays every reached milestone of [v]: gold as an event, chests on 30/100/365. */
    fun claim(s: GameState, v: Vow, today: LocalDate, now: Long, id: String, title: String): GameState {
        val due = due(s, v, today)
        if (due.isEmpty()) return s
        val gold = due.sumOf { it.second }
        val chests = due.count { it.first in CHEST_AT }
        val e = Event(id, today, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = gold)
        return s.copy(
            events = s.events + e,
            granted = s.granted + due.map { "vow:${v.id}:${it.first}" } + (if (due.any { it.first >= 30 }) setOf("unbending") else emptySet()),
            chests = s.chests + chests,
        )
    }

    /** A slip: the count starts from today, the record is kept, paid milestones of this run can be earned again. */
    fun slip(s: GameState, v: Vow, today: LocalDate): GameState = s.copy(
        vows = s.vows.map { if (it.id == v.id) it.copy(startedDay = today, bestDays = best(it, today), slips = it.slips + 1) else it },
        granted = s.granted.filterNot { it.startsWith("vow:${v.id}:") }.toSet(),
    )

    fun archive(s: GameState, v: Vow, today: LocalDate): GameState =
        s.copy(vows = s.vows.map { if (it.id == v.id) it.copy(archived = true, bestDays = best(it, today)) else it })

    /** The longest run over all vows, for titles. */
    fun longest(s: GameState, today: LocalDate): Int = s.vows.maxOfOrNull { best(it, today) } ?: 0
}
