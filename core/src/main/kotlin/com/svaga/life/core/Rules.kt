package com.svaga.life.core

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.pow
import kotlin.math.roundToInt

data class Progress(val level: Int, val into: Int, val need: Int) {
    val fraction: Float get() = if (need <= 0) 1f else into.toFloat() / need
}

/** Level curves: like a JRPG, each level costs 12% more than the one before. */
object Leveling {
    const val HERO_BASE = 100
    const val STAT_BASE = 60
    const val MAX = 99

    fun cost(level: Int, base: Int): Int = (base * 1.12.pow(level - 1)).roundToInt()

    fun of(total: Int, base: Int = HERO_BASE): Progress {
        var level = 1
        var left = total.coerceAtLeast(0)
        while (level < MAX) {
            val c = cost(level, base)
            if (left < c) return Progress(level, left, c)
            left -= c
            level++
        }
        return Progress(MAX, 0, 0)
    }
}

/** Result of doing something: the new state, the event written, and the levels before and after. */
data class Done(val state: GameState, val event: Event?, val levelBefore: Int, val levelAfter: Int, val refused: Refusal? = null) {
    val leveledUp get() = levelAfter > levelBefore
}

enum class Refusal { ALREADY_DONE, DAILY_CAP, NOT_REACHED, NO_GOLD, NO_HERO }

object Rules {
    /** Experience from plain ticks (no steps, timer or photo) is capped per day so a level can't be clicked out. */
    const val MANUAL_DAY_CAP = 1500
    /** Rest shields: a missed day of a ritual costs nothing, twice a month. */
    const val SHIELDS_PER_MONTH = 2
    const val STREAK_MAX = 30
    const val CLASS_BONUS = 0.2
    const val QUESTS_PER_DAY = 3
    const val SWAPS_PER_DAY = 1
    const val FOCUS_MIN_MINUTES = 15

    fun heroXp(s: GameState): Int = s.events.sumOf { it.totalXp }
    fun heroLevel(s: GameState): Progress = Leveling.of(heroXp(s))

    fun statXp(s: GameState): Map<Stat, Int> {
        val m = Stat.entries.associateWith { 0 }.toMutableMap()
        for (e in s.events) for ((k, v) in e.xp) m[k] = (m[k] ?: 0) + v
        return m
    }

    fun statLevels(s: GameState): Map<Stat, Progress> = statXp(s).mapValues { Leveling.of(it.value, Leveling.STAT_BASE) }

    fun gold(s: GameState): Int = s.events.sumOf { it.gold } - s.purchases.sumOf { it.cost }

    fun doneOn(s: GameState, ritualId: String, day: LocalDate) = s.events.any { it.ritualId == ritualId && it.day == day }
    /** One of the three daily quests (not a winter quest, not a "Holding on" check). */
    fun isDailyQuest(e: Event) = e.questId != null && !e.questId.startsWith("vow:") &&
        Content.FESTIVALS.none { e.questId.startsWith(it.questPrefix) }

    fun questDoneOn(s: GameState, questId: String, day: LocalDate) = s.events.any { it.questId == questId && it.day == day }

    data class StreakInfo(val streak: Int, val shieldsLeft: Int)

    /**
     * Days in a row the ritual was done, up to [today] (today counts only if already done).
     * A missed day is covered by a rest shield (two per ritual per month); without one it halves the streak.
     */
    fun streakInfo(s: GameState, r: Ritual, today: LocalDate): StreakInfo {
        val done = s.events.filter { it.ritualId == r.id }.map { it.day }.toHashSet()
        val used = HashMap<YearMonth, Int>()
        var streak = 0
        var d = r.createdDay
        while (!d.isAfter(today)) {
            when {
                d in done -> streak++
                d == today -> Unit // the day isn't over yet
                streak == 0 -> Unit
                else -> {
                    val ym = YearMonth.from(d)
                    val u = used[ym] ?: 0
                    if (u < SHIELDS_PER_MONTH) used[ym] = u + 1 else streak /= 2
                }
            }
            d = d.plusDays(1)
        }
        return StreakInfo(streak, SHIELDS_PER_MONTH - (used[YearMonth.from(today)] ?: 0))
    }

    fun streak(s: GameState, r: Ritual, today: LocalDate): Int = streakInfo(s, r, today).streak

    fun streakMultiplier(streak: Int): Double = 1.0 + streak.coerceAtMost(STREAK_MAX).toDouble() / STREAK_MAX

    /** Splits [base] experience between [stats], applying source share, streak, class and gear bonuses. */
    fun spread(base: Int, stats: List<Stat>, source: Source, multiplier: Double, cls: HeroClass?, gear: Map<Stat, Int> = emptyMap()): Map<Stat, Int> {
        if (stats.isEmpty()) return emptyMap()
        val each = base * source.share * multiplier / stats.size
        return stats.distinct().associateWith { st ->
            val pct = (if (cls?.boosts(st) == true) (CLASS_BONUS * 100).roundToInt() else 0) + (gear[st] ?: 0)
            (each * (1 + pct.coerceAtMost(MAX_BONUS) / 100.0)).roundToInt().coerceAtLeast(1)
        }
    }

    /** All experience bonuses together are capped, so gear, pets and skills can't run away from the deeds themselves. */
    const val MAX_BONUS = 80

    /** Where a stat's bonus comes from, in percent: class, gear, skills, pet, home. The total is capped at [MAX_BONUS]. */
    fun bonusParts(s: GameState, st: Stat): List<Pair<String, Int>> {
        val gear = gearBonus(s)[st] ?: 0
        val skills = Skills.xpBonus(s)[st] ?: 0
        val all = Home.bonus(s)[st] ?: 0
        val cls = if (s.hero?.heroClass?.boosts(st) == true) (CLASS_BONUS * 100).roundToInt() else 0
        val pet = Home.active(s)?.let { p -> if (Home.kind(p.kind).stat == st) Home.stage(s, p).bonus.let { b -> if ("petbed" in s.furniture) b * 3 / 2 else b } else 0 } ?: 0
        val home = (all - gear - skills - pet).coerceAtLeast(0)
        return listOf("class" to cls, "gear" to gear, "skills" to skills, "pet" to pet, "home" to home).filter { it.second > 0 }
    }

    fun totalBonus(s: GameState, st: Stat): Int = bonusParts(s, st).sumOf { it.second }.coerceAtMost(MAX_BONUS)

    /** Percent bonus per stat from worn gear. */
    fun gearBonus(s: GameState): Map<Stat, Int> {
        val worn = s.equipped.values.toSet()
        return s.items.filter { it.id in worn }.groupBy { it.stat }.mapValues { e -> e.value.sumOf { it.rarity.bonus } }
    }

    private fun manualToday(s: GameState, day: LocalDate) =
        s.events.filter { it.day == day && it.source == Source.MANUAL }.sumOf { it.totalXp }

    private fun capManual(s: GameState, day: LocalDate, source: Source, xp: Map<Stat, Int>): Map<Stat, Int>? {
        if (source != Source.MANUAL) return xp
        val room = MANUAL_DAY_CAP - manualToday(s, day)
        if (room <= 0) return null
        val total = xp.values.sum()
        if (total <= room) return xp
        val k = room.toDouble() / total
        return xp.mapValues { (it.value * k).roundToInt().coerceAtLeast(1) }
    }

    /** Writes the event; every new hero level brings a chest. */
    /** Gold for a deed: a tenth of its experience, plus the fireplace. */
    fun goldFor(s: GameState, xp: Int, stats: List<Stat> = emptyList()): Int = xp / 10 * (100 + Home.goldBonus(s) + Skills.goldBonus(s, stats)) / 100

    internal fun record(s: GameState, e: Event): Done {
        val before = heroLevel(s).level
        var next = s.copy(events = s.events + e)
        val after = heroLevel(next).level
        if (after > next.chestLevel) {
            // a chest for every new level, and an egg on some of them
            val eggs = Home.EGG_LEVELS.count { it in (next.chestLevel + 1)..after }
            next = next.copy(chests = next.chests + (after - next.chestLevel), chestLevel = after, eggs = next.eggs + eggs)
        }
        return Done(next, e, before, after)
    }

    /** Marks a ritual done for [day]. Automatic checks must pass [amount] at least the ritual's target. */
    fun completeRitual(s: GameState, r: Ritual, day: LocalDate, source: Source, now: Long, id: String, amount: Int = 0): Done {
        val lvl = heroLevel(s).level
        if (s.hero == null) return Done(s, null, lvl, lvl, Refusal.NO_HERO)
        if (doneOn(s, r.id, day)) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        if (r.check != Check.MANUAL && source == Source.AUTO && amount < r.target) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val streakBefore = streak(s, r, day.minusDays(1))
        val crit = isCrit(id, Skills.critBonus(s, r.stats))
        val raw = spread(r.xp * (if (crit) 2 else 1), r.stats, source, streakMultiplier(streakBefore + 1), s.hero.heroClass, Home.bonus(s))
        val xp = capManual(s, day, source, raw) ?: return Done(s, null, lvl, lvl, Refusal.DAILY_CAP)
        val total = xp.values.sum()
        return record(s, Event(id, day, now, ritualId = r.id, title = r.title, source = source, xp = xp, gold = goldFor(s, total, r.stats), amount = amount, crit = crit))
    }

    fun completeQuest(s: GameState, q: Quest, day: LocalDate, source: Source, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        if (s.hero == null) return Done(s, null, lvl, lvl, Refusal.NO_HERO)
        if (questDoneOn(s, q.id, day)) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        val crit = isCrit(id, Skills.critBonus(s, listOf(q.stat)))
        val raw = spread(q.xp * (if (crit) 2 else 1), listOf(q.stat), source, 1.0, s.hero.heroClass, Home.bonus(s))
        val xp = capManual(s, day, source, raw) ?: return Done(s, null, lvl, lvl, Refusal.DAILY_CAP)
        return record(s, Event(id, day, now, questId = q.id, title = title, source = source, xp = xp, gold = goldFor(s, xp.values.sum(), listOf(q.stat)), crit = crit))
    }

    /** A focus session of [minutes]: Mastery and Mind, 2 experience a minute, at least 15 minutes, at most 120 counted. */
    fun focus(s: GameState, stat: Stat, minutes: Int, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        if (s.hero == null) return Done(s, null, lvl, lvl, Refusal.NO_HERO)
        if (minutes < FOCUS_MIN_MINUTES) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val xp = spread(minutes.coerceAtMost(120) * 2, listOf(stat), Source.TIMER, 1.0, s.hero.heroClass, Home.bonus(s))
        return record(s, Event(id, day, now, title = title, source = Source.TIMER, xp = xp, gold = goldFor(s, xp.values.sum(), listOf(stat)), amount = minutes))
    }

    // ---------------- critical hits ----------------

    const val CRIT_PERCENT = 10

    /** One deed in ten is a critical hit (double experience). Decided by the event id, so it's the same on every phone. */
    fun isCrit(id: String, extraPercent: Int = 0): Boolean {
        var h = 1125899906842597L
        for (c in id) h = 31 * h + c.code
        return Math.floorMod(h xor (h ushr 29), 100L) < CRIT_PERCENT + extraPercent
    }

    // ---------------- perfect day ----------------

    const val PERFECT_GOLD = 100

    /** Every active ritual and every daily quest done on [day] (at least one ritual must exist). */
    fun isPerfect(s: GameState, day: LocalDate): Boolean {
        val active = s.rituals.filter { !it.archived && !it.createdDay.isAfter(day) }
        if (active.isEmpty()) return false
        return active.all { doneOn(s, it.id, day) } && s.events.count { isDailyQuest(it) && it.day == day } >= QUESTS_PER_DAY
    }

    fun perfectDays(s: GameState): Int = s.granted.count { it.startsWith("perfect:") }

    /** Gives the perfect-day bonus once per day: gold and a chest. */
    fun claimPerfectDay(s: GameState, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        val code = "perfect:$day"
        if (code in s.granted) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        if (!isPerfect(s, day)) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = PERFECT_GOLD)
        val next = s.copy(events = s.events + e, granted = s.granted + code, chests = s.chests + 1)
        return Done(next, e, lvl, lvl)
    }

    // ---------------- seasons (the same calendar as Svaga Archive) ----------------

    /** A season: winter Dec–Feb, spring Mar–May, summer Jun–Aug, autumn Sep–Nov; [end] is the first day after it. */
    data class Season(val key: String, val code: String, val year: Int, val start: LocalDate, val end: LocalDate)

    fun seasonOf(day: LocalDate): Season {
        val m = day.monthValue
        val (code, sm, y) = when (m) {
            12 -> Triple("winter", 12, day.year)
            1, 2 -> Triple("winter", 12, day.year - 1)
            in 3..5 -> Triple("spring", 3, day.year)
            in 6..8 -> Triple("summer", 6, day.year)
            else -> Triple("autumn", 9, day.year)
        }
        val start = LocalDate.of(y, sm, 1)
        return Season("$y-$code", code, y, start, start.plusMonths(3))
    }

    /** Experience earned this season: what the season leaderboard among friends compares. */
    fun seasonXp(s: GameState, today: LocalDate): Int {
        val season = seasonOf(today)
        return s.events.filter { !it.day.isBefore(season.start) && it.day.isBefore(season.end) }.sumOf { it.totalXp }
    }

    // ---------------- seasonal festivals ----------------

    const val SNOWFLAKES_GOAL = 15
    const val FESTIVAL_GOAL = SNOWFLAKES_GOAL

    /** The festival running on [day], if any: from the 20th of its month to the 10th of the next one, every year. */
    fun festivalOn(day: LocalDate): Content.Festival? = Content.FESTIVALS.firstOrNull { f ->
        val next = f.startMonth % 12 + 1
        (day.monthValue == f.startMonth && day.dayOfMonth >= 20) || (day.monthValue == next && day.dayOfMonth <= 10)
    }

    /** The next festival after [day] and the day it starts. */
    fun nextFestival(day: LocalDate): Pair<Content.Festival, LocalDate> = Content.FESTIVALS.map { f ->
        var start = LocalDate.of(day.year, f.startMonth, 20)
        if (!start.isAfter(day)) start = start.plusYears(1)
        f to start
    }.minByOrNull { it.second }!!

    /** A festival's key by the year it starts in: "winter2026", "spring2027". */
    fun festivalKey(f: Content.Festival, day: LocalDate): String =
        f.code + (if (day.monthValue < f.startMonth) day.year - 1 else day.year)

    /** The extra quest of the day while a festival runs. */
    fun festivalQuest(day: LocalDate): Quest? {
        val f = festivalOn(day) ?: return null
        return f.quests[Math.floorMod(day.toEpochDay(), f.quests.size.toLong()).toInt()]
    }

    /** Tokens of the running festival: one for each ritual done during it this year, three for each of its quests. */
    fun festivalTokens(s: GameState, today: LocalDate): Int {
        val f = festivalOn(today) ?: return 0
        val key = festivalKey(f, today)
        return s.events.filter { festivalOn(it.day) == f && festivalKey(f, it.day) == key }
            .sumOf { e -> if (e.questId?.startsWith(f.questPrefix) == true) 3 else if (e.ritualId != null) 1 else 0 }
    }

    /** 15 tokens: the festival's legendary item (+10% to its characteristic) and its title. Once a year. */
    fun claimFestival(s: GameState, today: LocalDate, id: String): GameState? {
        val f = festivalOn(today) ?: return null
        val key = festivalKey(f, today)
        if (key in s.granted || festivalTokens(s, today) < FESTIVAL_GOAL) return null
        val item = Item(id, f.slot, Rarity.LEGENDARY, f.stat, f.itemBase)
        return s.copy(items = s.items + item, granted = s.granted + key + f.title)
    }

    // the winter names kept for the code and tests written before the other festivals
    fun winterOn(day: LocalDate): Boolean = festivalOn(day)?.code == "winter"
    fun winterKey(day: LocalDate): String = "winter" + (if (day.monthValue == 1) day.year - 1 else day.year)
    fun winterQuest(day: LocalDate): Quest? = if (winterOn(day)) festivalQuest(day) else null
    fun snowflakes(s: GameState, today: LocalDate): Int = if (winterOn(today)) festivalTokens(s, today) else 0
    fun claimWinter(s: GameState, today: LocalDate, id: String): GameState? = if (winterOn(today)) claimFestival(s, today, id) else null

    fun buy(s: GameState, r: Reward, now: Long, id: String): Done {
        val lvl = heroLevel(s).level
        if (gold(s) < r.cost) return Done(s, null, lvl, lvl, Refusal.NO_GOLD)
        return Done(s.copy(purchases = s.purchases + Purchase(id, r.id, r.title, r.cost, now)), null, lvl, lvl)
    }

    // ---------------- daily quests ----------------

    /** Three quests a day, the same for everyone on that day; a swap moves one slot to the next quest in the pool. */
    fun questsOf(day: LocalDate, swaps: Int = 0): List<Quest> {
        val pool = Content.QUESTS
        val seed = day.toEpochDay() * 2654435761L
        val order = pool.indices.sortedBy { i -> ((seed xor (i * 40503L)) * 6364136223846793005L).ushr(17) }
        val picked = order.take(QUESTS_PER_DAY).toMutableList()
        repeat(swaps.coerceAtMost(SWAPS_PER_DAY)) { picked[QUESTS_PER_DAY - 1] = order[QUESTS_PER_DAY + it] }
        return picked.map { pool[it] }
    }

    fun swap(s: GameState, day: LocalDate): GameState {
        val used = s.swaps[day] ?: 0
        if (used >= SWAPS_PER_DAY) return s
        return s.copy(swaps = s.swaps + (day to used + 1))
    }

    // ---------------- chapter 1 ----------------

    data class Step(val code: String, val done: Boolean)

    /** Chapter 1 "Awakening": five steps on the way to the first land. */
    fun chapter1(s: GameState): List<Step> {
        val rit = s.events.count { it.ritualId != null }
        val focus = s.events.filter { it.source == Source.TIMER }.maxOfOrNull { it.amount } ?: 0
        val steps = s.events.filter { it.amount > 0 && s.rituals.firstOrNull { r -> r.id == it.ritualId }?.check == Check.STEPS }
            .maxOfOrNull { it.amount } ?: 0
        val allQuestsDay = s.events.filter { isDailyQuest(it) }.groupBy { it.day }.any { it.value.size >= QUESTS_PER_DAY }
        return listOf(
            Step("rituals3", rit >= 3),
            Step("level3", heroLevel(s).level >= 3),
            Step("focus25", focus >= 25),
            Step("steps7000", steps >= 7000),
            Step("quests3", allQuestsDay),
        )
    }

    const val CHAPTER1_XP = 1000

    /** The longest run of days in a row on which one ritual was done (over all time). */
    fun longestStreak(s: GameState): Int = s.events.filter { it.ritualId != null }.groupBy { it.ritualId }.values.maxOfOrNull { evs ->
        val days = evs.map { it.day.toEpochDay() }.toSortedSet()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in days) {
            run = if (d == prev + 1) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        best
    } ?: 0

    /** Chapter 2 "Windy Steppes" (agility): walking and a first boss. */
    fun chapter2(s: GameState): List<Step> {
        val walked = s.events.filter { e -> s.rituals.any { it.id == e.ritualId && it.check == Check.STEPS } }.sumOf { it.amount }
        return listOf(
            Step("streak3", longestStreak(s) >= 3),
            Step("walk50k", walked >= 50_000),
            Step("agi3", (statLevels(s)[Stat.AGI]?.level ?: 1) >= 3),
            Step("boss1", s.bosses.any { it.defeatedAt != null }),
            Step("level6", heroLevel(s).level >= 6),
        )
    }

    /** Chapter 3 "Star Library" (intellect): deep focus and a week-long habit. */
    fun chapter3(s: GameState): List<Step> = listOf(
        Step("focus5x25", s.events.count { it.source == Source.TIMER && it.amount >= 25 } >= 5),
        Step("int4", (statLevels(s)[Stat.INT]?.level ?: 1) >= 4),
        Step("streak7", longestStreak(s) >= 7),
        Step("gear2", s.equipped.size >= 2),
        Step("level9", heroLevel(s).level >= 9),
    )

    private fun statLevel(s: GameState, st: Stat) = statLevels(s)[st]?.level ?: 1

    /** Chapter 4 "Silence" (spirit): rest, a long habit and calm days. */
    fun chapter4(s: GameState): List<Step> = listOf(
        Step("spi4", statLevel(s, Stat.SPI) >= 4),
        Step("rest10", s.events.count { e -> e.ritualId != null && s.rituals.any { it.id == e.ritualId && (Stat.SPI in it.stats || it.check == Check.SLEEP) } } >= 10),
        Step("streak10", longestStreak(s) >= 10),
        Step("perfect3", perfectDays(s) >= 3),
        Step("level12", heroLevel(s).level >= 12),
    )

    /** Chapter 5 "The fair" (charisma): quests, treating yourself and a name people know. */
    fun chapter5(s: GameState): List<Step> = listOf(
        Step("cha5", statLevel(s, Stat.CHA) >= 5),
        Step("quests30", s.events.count { isDailyQuest(it) } >= 30),
        Step("rewards3", s.purchases.count { !it.rewardId.endsWith(":") } >= 3),
        Step("titles6", titles(s).size >= 6),
        Step("level15", heroLevel(s).level >= 15),
    )

    /** Chapter 6 "The Workshops of Thule" (craft): finishing what was started. */
    fun chapter6(s: GameState): List<Step> = listOf(
        Step("cra5", statLevel(s, Stat.CRA) >= 5),
        Step("bosses3", s.bosses.count { it.defeatedAt != null } >= 3),
        Step("streak21", longestStreak(s) >= 21),
        Step("gear5", s.equipped.size >= 5),
        Step("level18", heroLevel(s).level >= 18),
    )

    /** Chapter 7 "The Thrice-Nine Kingdom" (Slavic myths, all stats): opens with Spring Awakening, 20 March 2027. */
    val CHAPTER7_OPENS: LocalDate = LocalDate.of(2027, 3, 20)

    fun chapter7(s: GameState): List<Step> = listOf(
        Step("all6", statLevels(s).values.all { it.level >= 6 }),
        Step("streak14", longestStreak(s) >= 14),
        Step("events10", Events.claimedCount(s) >= 10),
        Step("spring10", s.events.count { (it.ritualId != null || it.questId != null) && !it.day.isBefore(CHAPTER7_OPENS) && it.day.monthValue in 3..5 } >= 10),
        Step("level22", heroLevel(s).level >= 22),
    )

    fun chapter(n: Int, s: GameState): List<Step> = when (n) {
        1 -> chapter1(s)
        2 -> chapter2(s)
        3 -> chapter3(s)
        4 -> chapter4(s)
        5 -> chapter5(s)
        6 -> chapter6(s)
        7 -> chapter7(s)
        else -> emptyList()
    }

    const val CHAPTERS = 7
    fun chapterXp(n: Int) = when (n) { 1 -> CHAPTER1_XP; 2 -> 1500; 3 -> 2000; 4 -> 2500; 5 -> 3000; 6 -> 4000; else -> 4500 }
    fun chapterGold(n: Int) = 100 + n * 100

    /** A chapter opens when the one before it is claimed. */
    fun chapterOpen(n: Int, s: GameState, day: LocalDate = LocalDate.now()) =
        (n == 1 || "chapter${n - 1}" in s.granted) && (n != 7 || !day.isBefore(CHAPTER7_OPENS))

    fun claimChapter(n: Int, s: GameState, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        val code = "chapter$n"
        if (code in s.granted) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        if (!chapterOpen(n, s, day) || !chapter(n, s).all { it.done }) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val each = chapterXp(n) / Stat.entries.size
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = Stat.entries.associateWith { each }, gold = chapterGold(n))
        val d = record(s, e)
        // chapters after the first also give a chest
        val extra = if (n > 1) 1 else 0
        var next = d.state.copy(granted = d.state.granted + code, chests = d.state.chests + extra)
        // the end of the Slavic chapter crowns the hero with Yarilo's wreath
        if (n == 7) Content.eventItem(116)?.let { it -> next = next.copy(items = next.items + Item("$id-crown", it.slot, it.rarity, it.stat, it.base)) }
        return d.copy(state = next)
    }

    /** Heroes born before spring 2027 (the first season, launch on 1 December 2026) are Founders. */
    val FIRST_SEASON_END: LocalDate = LocalDate.of(2027, 3, 1)

    const val PARTY_CHESTS = 2
    const val PARTY_GOLD = 150

    /** A boss beaten together with friends: chests and gold for each member, once per party. */
    fun claimParty(s: GameState, partyId: String, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        val code = "party:$partyId"
        if (code in s.granted) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = PARTY_GOLD)
        val next = s.copy(events = s.events + e, granted = s.granted + code, chests = s.chests + PARTY_CHESTS)
        return Done(next, e, lvl, lvl, null)
    }

    fun claimChapter1(s: GameState, day: LocalDate, now: Long, id: String, title: String): Done = claimChapter(1, s, day, now, id, title)

    // ---------------- games completed in Svaga Archive ----------------

    /** Experience for one game completed in Svaga Archive: wits and agility, a little charisma. */
    const val GAME_XP_INT = 15
    const val GAME_XP_AGI = 10
    const val GAME_XP_CHA = 5
    const val GAME_GOLD = 10

    /** A game completed in Svaga Archive becomes a deed of the hero, once per game. */
    fun claimArchiveGame(s: GameState, gameId: Int, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        val code = "game:$gameId"
        if (code in s.granted || s.hero == null) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        val e = Event(
            id, day, now, title = title, source = Source.AUTO,
            xp = mapOf(Stat.INT to GAME_XP_INT, Stat.AGI to GAME_XP_AGI, Stat.CHA to GAME_XP_CHA), gold = GAME_GOLD,
        )
        val d = record(s, e)
        return d.copy(state = d.state.copy(granted = d.state.granted + code))
    }

    // ---------------- titles ----------------

    /** Titles earned so far (codes, in the order they are listed in [Content.TITLES]). */
    fun titles(s: GameState): List<String> {
        val byTitle = Content.TITLES.filter { t ->
            when (t.code) {
                "first_step" -> s.events.isNotEmpty()
                "early_bird" -> s.events.count { it.title.isNotBlank() && hourOf(it.at) in 4..6 } >= 10
                "focused" -> s.events.count { it.source == Source.TIMER } >= 10
                "walker" -> s.events.filter { e -> s.rituals.any { it.id == e.ritualId && it.check == Check.STEPS } }.sumOf { it.amount } >= 100_000
                "perfect7" -> perfectDays(s) >= 7
                "lucky" -> s.events.count { it.crit } >= 25
                "winter_keeper", "spring_keeper", "summer_keeper", "autumn_keeper" -> t.code in s.granted
                "founder" -> s.hero != null && s.hero.createdDay < FIRST_SEASON_END
                "awakened" -> "chapter1" in s.granted
                "wanderer" -> "chapter2" in s.granted
                "scholar" -> "chapter3" in s.granted
                "silent" -> "chapter4" in s.granted
                "fair_soul" -> "chapter5" in s.granted
                "fogbreaker" -> "chapter6" in s.granted
                "spring_herald" -> "chapter7" in s.granted
                "first_week" -> Newbie.done(s)
                "ny2027" -> NewYear.takenCount(s) >= 10
                "archive_friend" -> s.granted.count { it.startsWith("game:") } >= 10
                "lucky_find" -> s.items.count { Content.eventItem(it.base) != null } >= 3
                "balanced" -> statLevels(s).values.all { it.level >= 5 }
                "hero10" -> heroLevel(s).level >= 10
                "unbending" -> "unbending" in s.granted
                "skilled" -> Skills.totalRanks(s) >= 10
                "eventful" -> Events.claimedCount(s) >= 30
                "pathfinder" -> Travel.foundTotal(s) >= 10
                "explorer" -> Travel.foundTotal(s) >= Travel.PLACES.size * Travel.PLACES_PER_LAND
                "year_hero" -> s.events.filter { it.ritualId != null || it.questId != null }.groupBy { it.day.year }.values.any { ev -> ev.map { it.day }.distinct().size >= 200 }
                else -> false
            }
        }
        return byTitle.map { it.code }
    }

    private fun hourOf(at: Long): Int = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).hour

    // ---------------- bosses ----------------

    /** Damage dealt to a boss: experience earned in its stat (or all) since it appeared, until it fell. */
    fun bossDamage(s: GameState, b: Boss): Int = s.events
        .filter { it.at >= b.createdAt && (b.defeatedAt == null || it.at <= b.defeatedAt) }
        .sumOf { e -> if (b.stat == null) e.totalXp else e.xp[b.stat] ?: 0 }

    fun chestsFor(hp: Int) = when {
        hp <= 600 -> 1
        hp <= 2000 -> 2
        else -> 3
    }

    const val MAX_ACTIVE_BOSSES = 3

    fun addBoss(s: GameState, b: Boss): GameState =
        if (s.bosses.count { it.defeatedAt == null } >= MAX_ACTIVE_BOSSES) s else s.copy(bosses = s.bosses + b)

    /** Finishes a boss whose health is gone: chests and gold. */
    fun defeatBoss(s: GameState, b: Boss, now: Long, day: LocalDate, id: String, title: String): Done {
        val lvl = heroLevel(s).level
        if (b.defeatedAt != null) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        if (bossDamage(s, b) < b.hp) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = b.hp / 10)
        val next = s.copy(
            events = s.events + e,
            bosses = s.bosses.map { if (it.id == b.id) it.copy(defeatedAt = now) else it },
            chests = s.chests + chestsFor(b.hp),
            // every beaten boss leaves an egg behind
            eggs = s.eggs + 1,
        )
        return Done(next, e, lvl, lvl)
    }

    fun removeBoss(s: GameState, b: Boss): GameState = s.copy(bosses = s.bosses.filter { it.id != b.id })

    // ---------------- loot ----------------

    /** Opens one chest. [roll] is 0..9999 random: 2% legendary, 10% epic, 28% rare, the rest common. */
    fun openChest(s: GameState, roll: Int, id: String): Pair<GameState, Item>? {
        if (s.chests <= 0) return null
        val r = Math.floorMod(roll, 10_000)
        val rarity = when {
            r < 200 -> Rarity.LEGENDARY
            r < 1200 -> Rarity.EPIC
            r < 4000 -> Rarity.RARE
            else -> Rarity.COMMON
        }
        // pets now hatch from eggs, so chests give gear for the other five slots
        val gearSlots = Slot.entries.filter { it != Slot.PET }
        val slot = gearSlots[Math.floorMod(roll / 7, gearSlots.size)]
        val stat = Stat.entries[Math.floorMod(roll / 41, Stat.entries.size)]
        val item = Item(id, slot, rarity, stat, Math.floorMod(roll / 251, 3))
        val worn = s.equipped[slot]
        // the first item for an empty slot is put on right away
        val eq = if (worn == null) s.equipped + (slot to id) else s.equipped
        // one chest in seven also has an egg in it
        val egg = if (Math.floorMod(roll / 997, 7) == 0) 1 else 0
        return s.copy(chests = s.chests - 1, items = s.items + item, equipped = eq, eggs = s.eggs + egg) to item
    }

    fun equip(s: GameState, item: Item): GameState = s.copy(equipped = s.equipped + (item.slot to item.id))

    fun unequip(s: GameState, slot: Slot): GameState = s.copy(equipped = s.equipped - slot)

    /** Sells an item for gold (not the worn one). */
    fun sell(s: GameState, item: Item, now: Long, day: LocalDate, id: String, title: String): GameState {
        if (s.equipped[item.slot] == item.id) return s
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = item.rarity.bonus * 10)
        return s.copy(items = s.items.filter { it.id != item.id }, events = s.events + e)
    }
}
