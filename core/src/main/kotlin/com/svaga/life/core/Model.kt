package com.svaga.life.core

import java.time.LocalDate

/** The six sides of life. Each has its own level; the hero's level grows from all experience together. */
enum class Stat(val code: String) {
    STR("str"), AGI("agi"), INT("int"), SPI("spi"), CHA("cha"), CRA("cra");

    companion object {
        fun of(code: String): Stat? = entries.firstOrNull { it.code == code }
    }
}

/** Classes are picked at hero level 5: +20% experience in two stats. */
enum class HeroClass(val code: String, val a: Stat, val b: Stat) {
    WARRIOR("warrior", Stat.STR, Stat.AGI),
    SAGE("sage", Stat.INT, Stat.SPI),
    MASTER("master", Stat.CRA, Stat.INT),
    BARD("bard", Stat.CHA, Stat.CRA),
    WANDERER("wanderer", Stat.AGI, Stat.SPI),
    KEEPER("keeper", Stat.SPI, Stat.CHA);

    fun boosts(s: Stat) = s == a || s == b

    companion object {
        const val UNLOCK_LEVEL = 5
        fun of(code: String?): HeroClass? = entries.firstOrNull { it.code == code }
    }
}

/** How a ritual is confirmed. Automatic and timed ones give full experience, a plain tick gives 80%. */
enum class Check(val code: String) {
    MANUAL("manual"), STEPS("steps"), SLEEP("sleep"), FOCUS("focus");

    companion object {
        fun of(code: String?): Check = entries.firstOrNull { it.code == code } ?: MANUAL
    }
}

/** Where an event's experience came from. */
enum class Source(val code: String, val share: Double) {
    MANUAL("manual", 0.8), PHOTO("photo", 1.0), AUTO("auto", 1.0), TIMER("timer", 1.0);

    companion object {
        fun of(code: String?): Source = entries.firstOrNull { it.code == code } ?: MANUAL
    }
}

data class Hero(
    val name: String,
    val race: String = "fox",
    val color: Int = 0,
    val heroClass: HeroClass? = null,
    val classChangedSeason: String? = null,
    val createdDay: LocalDate,
)

/**
 * A daily habit. [stats] get the experience in equal parts. [target] is the goal for automatic checks:
 * steps per day, hours of sleep (x10), minutes of focus.
 */
data class Ritual(
    val id: String,
    val title: String,
    val emoji: String,
    val stats: List<Stat>,
    val xp: Int,
    val check: Check = Check.MANUAL,
    val target: Int = 0,
    val createdDay: LocalDate,
    val archived: Boolean = false,
)

/** Something the player did. Experience per stat is already final (multipliers applied). */
data class Event(
    val id: String,
    val day: LocalDate,
    val at: Long,
    val ritualId: String? = null,
    val questId: String? = null,
    val title: String,
    val source: Source,
    val xp: Map<Stat, Int>,
    val gold: Int,
    /** Raw value for automatic and timed things: steps, focus minutes, sleep minutes. */
    val amount: Int = 0,
    /** A critical hit: the deed gave double experience. */
    val crit: Boolean = false,
) {
    val totalXp: Int get() = xp.values.sum()
}

/** A reward the player sets for themselves ("Evening with Mega Drive — 300 gold"). */
data class Reward(val id: String, val title: String, val emoji: String, val cost: Int)

data class Purchase(val id: String, val rewardId: String, val title: String, val cost: Int, val at: Long)

/** A big goal shown as a boss: every deed in its stat (or any, if [stat] is null) hits it for its XP. */
data class Boss(
    val id: String,
    val title: String,
    val emoji: String,
    val stat: Stat?,
    val hp: Int,
    val createdAt: Long,
    val deadline: LocalDate? = null,
    val defeatedAt: Long? = null,
)

enum class Slot(val code: String) {
    HEAD("head"), BODY("body"), WEAPON("weapon"), SHIELD("shield"), AMULET("amulet"), PET("pet");

    companion object {
        fun of(code: String?): Slot? = entries.firstOrNull { it.code == code }
    }
}

enum class Rarity(val code: String, val bonus: Int) {
    COMMON("common", 3), RARE("rare", 5), EPIC("epic", 7), LEGENDARY("legendary", 10);

    companion object {
        fun of(code: String?): Rarity = entries.firstOrNull { it.code == code } ?: COMMON
    }
}

/** Gear: +[Rarity.bonus]% experience in [stat] while worn. */
data class Item(val id: String, val slot: Slot, val rarity: Rarity, val stat: Stat, val base: Int)

data class GameState(
    val hero: Hero? = null,
    val rituals: List<Ritual> = emptyList(),
    val events: List<Event> = emptyList(),
    val rewards: List<Reward> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    /** Daily quest swaps: day -> how many quests were swapped that day. */
    val swaps: Map<LocalDate, Int> = emptyMap(),
    /** Levels the player already saw the fanfare for. */
    val seenLevel: Int = 1,
    /** Chapter steps and titles already granted (codes). */
    val granted: Set<String> = emptySet(),
    val bosses: List<Boss> = emptyList(),
    val items: List<Item> = emptyList(),
    val equipped: Map<Slot, String> = emptyMap(),
    /** Unopened chests. */
    val chests: Int = 0,
    /** Levels whose chest was already given. */
    val chestLevel: Int = 1,
    val pets: List<Pet> = emptyList(),
    val activePet: String? = null,
    /** Unhatched eggs. */
    val eggs: Int = 0,
    /** 0 = shelter … 4 = castle. */
    val homeLevel: Int = 0,
    /** Furniture codes placed in the house. */
    val furniture: List<String> = emptyList(),
    /** "Holding on": bad habits the player gave up, counted in days. */
    val vows: List<Vow> = emptyList(),
    /** Skill tree: branch id -> rank (1..3). */
    val skills: Map<String, Int> = emptyMap(),
    /** The expedition under way after the story (free travel through the six lands). */
    val travel: Expedition? = null,
    val dailySteps: Map<LocalDate, Int> = emptyMap(),
    val joinedChallenges: Set<String> = emptySet(),
    val claimedChallenges: Set<String> = emptySet(),
)

/** A trip to one of the six lands: [need] deeds of the land's stat from [startedAt] on find the next place there. */
data class Expedition(val land: Int, val startedAt: Long, val need: Int)

/** A bad habit the player is giving up ("No sweets"). Days held run from [startedDay]; a slip starts them again. */
data class Vow(
    val id: String,
    val title: String,
    val emoji: String,
    val startedDay: LocalDate,
    val bestDays: Int = 0,
    val slips: Int = 0,
    val archived: Boolean = false,
)
