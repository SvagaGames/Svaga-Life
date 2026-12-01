package com.svaga.life.core

/** A branch of a stat's skill tree. [kind]: "xp" (more experience), "gold" (more gold) or "crit" (more critical hits). */
data class Branch(val id: String, val stat: Stat, val kind: String, val emoji: String, val name: Text2, val about: Text2)

/**
 * Skill tree: every stat has three branches of three ranks. Each new level of a stat gives one skill point in it;
 * ranks cost 1, 2 and 3 points. The tree can be reset for gold.
 */
object Skills {
    val COST = listOf(1, 2, 3)
    const val MAX_RANK = 3
    const val XP_PER_RANK = 5
    const val GOLD_PER_RANK = 10
    const val CRIT_PER_RANK = 2
    const val RESET_COST = 200

    private fun b(id: String, st: Stat, kind: String, emoji: String, ru: String, en: String, aRu: String, aEn: String) =
        Branch(id, st, kind, emoji, Text2(ru, en), Text2(aRu, aEn))

    val BRANCHES = listOf(
        b("str_endurance", Stat.STR, "xp", "🫀", "Выносливость", "Endurance", "Больше опыта Силы", "More Strength XP"),
        b("str_activity", Stat.STR, "gold", "🏋️", "Физическая активность", "Physical activity", "Больше золота за дела Силы", "More gold from Strength deeds"),
        b("str_discipline", Stat.STR, "crit", "🎖️", "Дисциплина", "Discipline", "Чаще криты в делах Силы", "More crits in Strength deeds"),
        b("agi_speed", Stat.AGI, "xp", "💨", "Скорость", "Speed", "Больше опыта Ловкости", "More Agility XP"),
        b("agi_coordination", Stat.AGI, "gold", "🤹", "Координация", "Coordination", "Больше золота за дела Ловкости", "More gold from Agility deeds"),
        b("agi_flexibility", Stat.AGI, "crit", "🤸", "Гибкость", "Flexibility", "Чаще криты в делах Ловкости", "More crits in Agility deeds"),
        b("int_learning", Stat.INT, "xp", "🎓", "Обучение", "Learning", "Больше опыта Ума", "More Mind XP"),
        b("int_reading", Stat.INT, "gold", "📖", "Чтение", "Reading", "Больше золота за дела Ума", "More gold from Mind deeds"),
        b("int_logic", Stat.INT, "crit", "🧩", "Логика", "Logic", "Чаще криты в делах Ума", "More crits in Mind deeds"),
        b("spi_calm", Stat.SPI, "xp", "🧘", "Спокойствие", "Calm", "Больше опыта Духа", "More Spirit XP"),
        b("spi_sleep", Stat.SPI, "gold", "🌙", "Здоровый сон", "Good sleep", "Больше золота за дела Духа", "More gold from Spirit deeds"),
        b("spi_mindful", Stat.SPI, "crit", "🕯️", "Осознанность", "Mindfulness", "Чаще криты в делах Духа", "More crits in Spirit deeds"),
        b("cha_friendship", Stat.CHA, "xp", "🫂", "Дружба", "Friendship", "Больше опыта Обаяния", "More Charm XP"),
        b("cha_family", Stat.CHA, "gold", "🏡", "Семья", "Family", "Больше золота за дела Обаяния", "More gold from Charm deeds"),
        b("cha_kindness", Stat.CHA, "crit", "💝", "Доброта", "Kindness", "Чаще криты в делах Обаяния", "More crits in Charm deeds"),
        b("cra_creativity", Stat.CRA, "xp", "🎨", "Творчество", "Creativity", "Больше опыта Мастерства", "More Mastery XP"),
        b("cra_craft", Stat.CRA, "gold", "🔨", "Ремесло", "Craft", "Больше золота за дела Мастерства", "More gold from Mastery deeds"),
        b("cra_order", Stat.CRA, "crit", "🗂️", "Порядок", "Order", "Чаще криты в делах Мастерства", "More crits in Mastery deeds"),
    )

    fun branch(id: String) = BRANCHES.firstOrNull { it.id == id }
    fun of(stat: Stat) = BRANCHES.filter { it.stat == stat }
    fun rank(s: GameState, id: String) = (s.skills[id] ?: 0).coerceIn(0, MAX_RANK)

    /** Points a rank costs in total: 1, 3, 6. */
    private fun spentOn(rank: Int) = COST.take(rank).sum()

    fun earned(s: GameState, stat: Stat): Int = ((Rules.statLevels(s)[stat]?.level ?: 1) - 1).coerceAtLeast(0)
    fun spent(s: GameState, stat: Stat): Int = of(stat).sumOf { spentOn(rank(s, it.id)) }
    fun points(s: GameState, stat: Stat): Int = earned(s, stat) - spent(s, stat)

    fun nextCost(s: GameState, id: String): Int? = rank(s, id).let { r -> if (r >= MAX_RANK) null else COST[r] }

    fun canLearn(s: GameState, id: String): Boolean {
        val b = branch(id) ?: return false
        val c = nextCost(s, id) ?: return false
        return points(s, b.stat) >= c
    }

    fun learn(s: GameState, id: String): GameState? {
        if (!canLearn(s, id)) return null
        return s.copy(skills = s.skills + (id to rank(s, id) + 1))
    }

    /** Takes every rank of [stat] back, for gold. */
    fun reset(s: GameState, stat: Stat, now: Long, id: String, title: String): GameState? {
        if (spent(s, stat) == 0 || Rules.gold(s) < RESET_COST) return null
        return s.copy(
            skills = s.skills.filterKeys { k -> branch(k)?.stat != stat },
            purchases = s.purchases + Purchase(id, "skills:${stat.name}", title, RESET_COST, now),
        )
    }

    private fun sum(s: GameState, stat: Stat, kind: String, per: Int) = of(stat).filter { it.kind == kind }.sumOf { rank(s, it.id) * per }

    /** Extra experience percent per stat. */
    fun xpBonus(s: GameState): Map<Stat, Int> = Stat.entries.associateWith { sum(s, it, "xp", XP_PER_RANK) }.filterValues { it > 0 }

    /** Extra gold percent for a deed in [stats] (the best of them). */
    fun goldBonus(s: GameState, stats: List<Stat>): Int = stats.maxOfOrNull { sum(s, it, "gold", GOLD_PER_RANK) } ?: 0

    /** Extra crit chance in percent for a deed in [stats] (the best of them). */
    fun critBonus(s: GameState, stats: List<Stat>): Int = stats.maxOfOrNull { sum(s, it, "crit", CRIT_PER_RANK) } ?: 0

    fun totalRanks(s: GameState): Int = BRANCHES.sumOf { rank(s, it.id) }
}
