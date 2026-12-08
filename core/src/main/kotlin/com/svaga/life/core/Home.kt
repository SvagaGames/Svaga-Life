package com.svaga.life.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** A companion that hatches from an egg and grows with the hero's deeds. */
data class Pet(val id: String, val kind: String, val name: String, val adoptedAt: Long, val deedsAtAdoption: Int, val bonusDeeds: Int = 0)

data class PetKind(val code: String, val emoji: String, val stat: Stat, val name: Text2)

data class PetStage(val name: Text2, val from: Int, val bonus: Int)

/** Furniture: a bonus to one stat, to gold, to the pet, per beaten boss, or just beauty. */
data class Furniture(val code: String, val emoji: String, val name: Text2, val cost: Int, val stat: Stat? = null, val bonus: Int = 0, val effect: String = "", val hint: Text2)

data class HomeLevel(val name: Text2, val emoji: String, val cost: Int, val slots: Int)

object Home {
    // ---------------------------------------------------------------- pets

    val PETS = listOf(
        PetKind("dragon", "🐉", Stat.STR, Text2("Дракончик", "Little dragon")),
        PetKind("bunny", "🐰", Stat.AGI, Text2("Зайка", "Bunny")),
        PetKind("owl", "🦉", Stat.INT, Text2("Совёнок", "Owlet")),
        PetKind("turtle", "🐢", Stat.SPI, Text2("Черепашка", "Turtle")),
        PetKind("cat", "🐱", Stat.CHA, Text2("Котик", "Kitty")),
        PetKind("beaver", "🦫", Stat.CRA, Text2("Бобрёнок", "Beaver kit")),
    )

    /** Growth counts deeds done after the pet hatched (rituals and quests). */
    val STAGES = listOf(
        PetStage(Text2("Малыш", "Baby"), 0, 2),
        PetStage(Text2("Подросток", "Youngster"), 25, 4),
        PetStage(Text2("Взрослый", "Grown-up"), 75, 6),
        PetStage(Text2("Легендарный", "Legendary"), 200, 8),
    )

    const val EGG_PRICE = 250
    /** Levels that bring a free egg. */
    val EGG_LEVELS = listOf(3, 10, 20, 30)

    fun kind(code: String): PetKind = PETS.firstOrNull { it.code == code } ?: PETS[0]

    fun deeds(s: GameState): Int = s.events.count { it.ritualId != null || it.questId != null }

    fun growth(s: GameState, p: Pet): Int = (deeds(s) - p.deedsAtAdoption).coerceAtLeast(0) + p.bonusDeeds

    fun stage(s: GameState, p: Pet): PetStage = STAGES.last { growth(s, p) >= it.from }

    fun nextStage(s: GameState, p: Pet): PetStage? = STAGES.firstOrNull { it.from > growth(s, p) }

    fun active(s: GameState): Pet? = s.pets.firstOrNull { it.id == s.activePet }

    /** Hatches an egg; [roll] picks the kind. A kind you already have gives its pet a growth boost instead. */
    fun hatch(s: GameState, roll: Int, id: String, now: Long, name: String? = null): Pair<GameState, Pet>? {
        if (s.eggs <= 0) return null
        val k = PETS[Math.floorMod(roll, PETS.size)]
        val had = s.pets.firstOrNull { it.kind == k.code }
        if (had != null) {
            val boosted = had.copy(bonusDeeds = had.bonusDeeds + 15)
            return s.copy(eggs = s.eggs - 1, pets = s.pets.map { if (it.id == had.id) boosted else it }) to boosted
        }
        val p = Pet(id, k.code, name?.takeIf { it.isNotBlank() } ?: k.name.ru, now, deeds(s))
        val next = s.copy(eggs = s.eggs - 1, pets = s.pets + p, activePet = s.activePet ?: p.id)
        return next to p
    }

    /** A starry egg: always a pet you don't have yet (if any are left), born already a Youngster. */
    fun hatchRare(s: GameState, roll: Int, id: String, now: Long, name: String? = null): Pair<GameState, Pet>? {
        if (s.rareEggs <= 0) return null
        val missing = PETS.filter { k -> s.pets.none { it.kind == k.code } }
        if (missing.isEmpty()) {
            // everyone is home already: the starry egg makes a pet grow a lot instead
            val had = s.pets[Math.floorMod(roll, s.pets.size)]
            val boosted = had.copy(bonusDeeds = had.bonusDeeds + 50)
            return s.copy(rareEggs = s.rareEggs - 1, pets = s.pets.map { if (it.id == had.id) boosted else it }) to boosted
        }
        val k = missing[Math.floorMod(roll, missing.size)]
        val p = Pet(id, k.code, name?.takeIf { it.isNotBlank() } ?: k.name.ru, now, deeds(s), bonusDeeds = STAGES[1].from)
        return s.copy(rareEggs = s.rareEggs - 1, pets = s.pets + p, activePet = s.activePet ?: p.id) to p
    }

    fun setActive(s: GameState, petId: String): GameState = if (s.pets.any { it.id == petId }) s.copy(activePet = petId) else s

    fun rename(s: GameState, petId: String, name: String): GameState =
        s.copy(pets = s.pets.map { if (it.id == petId) it.copy(name = name.trim().take(20).ifBlank { it.name }) else it })

    fun buyEgg(s: GameState, now: Long, id: String, title: String): GameState? {
        if (Rules.gold(s) < EGG_PRICE) return null
        return s.copy(eggs = s.eggs + 1, purchases = s.purchases + Purchase(id, "egg:", title, EGG_PRICE, now))
    }

    // ---------------------------------------------------------------- home

    val LEVELS = listOf(
        HomeLevel(Text2("Шалаш", "Shelter"), "⛺", 0, 2),
        HomeLevel(Text2("Хижина", "Hut"), "🛖", 300, 4),
        HomeLevel(Text2("Изба", "Cabin"), "🏠", 900, 6),
        HomeLevel(Text2("Терем", "Manor"), "🏡", 2000, 8),
        HomeLevel(Text2("Замок", "Castle"), "🏰", 5000, 10),
    )

    val FURNITURE = listOf(
        Furniture("bed", "🛏️", Text2("Кровать", "Bed"), 150, Stat.SPI, 5, hint = Text2("+5% Духа", "+5% Spirit")),
        Furniture("shelf", "📚", Text2("Книжная полка", "Bookshelf"), 200, Stat.INT, 5, hint = Text2("+5% Ума", "+5% Mind")),
        Furniture("weights", "🏋️", Text2("Гантели", "Dumbbells"), 200, Stat.STR, 5, hint = Text2("+5% Силы", "+5% Strength")),
        Furniture("rope", "🪢", Text2("Скакалка", "Jump rope"), 180, Stat.AGI, 5, hint = Text2("+5% Ловкости", "+5% Agility")),
        Furniture("mirror", "🪞", Text2("Зеркало", "Mirror"), 180, Stat.CHA, 5, hint = Text2("+5% Обаяния", "+5% Charisma")),
        Furniture("bench", "🧰", Text2("Верстак", "Workbench"), 250, Stat.CRA, 5, hint = Text2("+5% Мастерства", "+5% Craft")),
        Furniture("fireplace", "🔥", Text2("Камин", "Fireplace"), 400, effect = "gold", bonus = 10, hint = Text2("+10% золота за дела", "+10% gold from deeds")),
        Furniture("trophies", "🏆", Text2("Стена трофеев", "Trophy wall"), 300, effect = "trophies", hint = Text2("+1% ко всему за каждого побеждённого босса, до 5%", "+1% to everything per beaten boss, up to 5%")),
        Furniture("petbed", "🧺", Text2("Лежанка питомца", "Pet bed"), 250, effect = "pet", hint = Text2("Бонус питомца ×1,5", "Pet bonus ×1.5")),
        Furniture("plant", "🪴", Text2("Цветок в горшке", "Potted plant"), 60, hint = Text2("Просто красиво", "Just pretty")),
        Furniture("painting", "🖼️", Text2("Картина", "Painting"), 120, hint = Text2("Просто красиво", "Just pretty")),
        Furniture("aquarium", "🐠", Text2("Аквариум", "Aquarium"), 300, hint = Text2("Просто красиво", "Just pretty")),
    )

    fun furniture(code: String): Furniture? = FURNITURE.firstOrNull { it.code == code }

    fun level(s: GameState): HomeLevel = LEVELS[s.homeLevel.coerceIn(0, LEVELS.size - 1)]

    fun slots(s: GameState): Int = level(s).slots

    fun upgrade(s: GameState, now: Long, id: String, title: String): GameState? {
        val next = LEVELS.getOrNull(s.homeLevel + 1) ?: return null
        if (Rules.gold(s) < next.cost) return null
        return s.copy(homeLevel = s.homeLevel + 1, purchases = s.purchases + Purchase(id, "home:", title, next.cost, now))
    }

    fun place(s: GameState, code: String, now: Long, id: String, title: String): GameState? {
        val f = furniture(code) ?: return null
        if (code in s.furniture || s.furniture.size >= slots(s) || Rules.gold(s) < f.cost) return null
        return s.copy(furniture = s.furniture + code, purchases = s.purchases + Purchase(id, "furn:", title, f.cost, now))
    }

    /** Takes a piece out of the house; half its price comes back. */
    fun remove(s: GameState, code: String, now: Long, day: LocalDate, id: String, title: String): GameState {
        val f = furniture(code) ?: return s
        if (code !in s.furniture) return s
        val e = Event(id, day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = f.cost / 2)
        return s.copy(furniture = s.furniture - code, events = s.events + e)
    }

    fun goldBonus(s: GameState): Int = s.furniture.mapNotNull { furniture(it) }.filter { it.effect == "gold" }.sumOf { it.bonus }

    // ---------------------------------------------------------------- all bonuses

    /** Everything that adds experience per stat: gear, the active pet, furniture and trophies. */
    fun bonus(s: GameState): Map<Stat, Int> {
        val out = Rules.gearBonus(s).toMutableMap()
        fun add(st: Stat, v: Int) { out[st] = (out[st] ?: 0) + v }
        Skills.xpBonus(s).forEach { (st, v) -> add(st, v) }
        active(s)?.let { p ->
            val b = stage(s, p).bonus
            add(kind(p.kind).stat, if ("petbed" in s.furniture) b * 3 / 2 else b)
        }
        s.furniture.mapNotNull { furniture(it) }.forEach { f -> if (f.stat != null) add(f.stat, f.bonus) }
        if ("trophies" in s.furniture) {
            val t = s.bosses.count { it.defeatedAt != null }.coerceAtMost(5)
            if (t > 0) Stat.entries.forEach { add(it, t) }
        }
        return out
    }

    // ---------------------------------------------------------------- forge

    /** Three items of the same rarity (none worn) melt into one random item of the next rarity. */
    fun forge(s: GameState, ids: List<String>, roll: Int, id: String): Pair<GameState, Item>? {
        if (ids.distinct().size != 3) return null
        val items = ids.mapNotNull { i -> s.items.firstOrNull { it.id == i } }
        if (items.size != 3 || items.any { s.equipped[it.slot] == it.id }) return null
        val r = items[0].rarity
        if (items.any { it.rarity != r } || r == Rarity.LEGENDARY) return null
        val up = Rarity.entries[r.ordinal + 1]
        val slots = Slot.entries.filter { it != Slot.PET }
        val item = Item(id, slots[Math.floorMod(roll, slots.size)], up, Stat.entries[Math.floorMod(roll / 7, Stat.entries.size)], Math.floorMod(roll / 41, 3))
        return s.copy(items = s.items.filter { it.id !in ids } + item) to item
    }

    // ---------------------------------------------------------------- weekly chest

    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Days of [day]'s week (Monday to Sunday) with at least one deed. */
    fun activeDays(s: GameState, day: LocalDate): Int {
        val from = weekStart(day)
        val to = from.plusDays(6)
        return s.events.filter { (it.ritualId != null || it.questId != null) && !it.day.isBefore(from) && !it.day.isAfter(to) }.map { it.day }.toSet().size
    }

    const val WEEK_DAYS = 5

    /** Five active days in a week: a chest, once per week. */
    fun claimWeek(s: GameState, day: LocalDate): GameState? {
        val code = "week:${weekStart(day)}"
        if (code in s.granted || activeDays(s, day) < WEEK_DAYS) return null
        return s.copy(chests = s.chests + 1, granted = s.granted + code)
    }

    fun weekClaimed(s: GameState, day: LocalDate) = "week:${weekStart(day)}" in s.granted
}
