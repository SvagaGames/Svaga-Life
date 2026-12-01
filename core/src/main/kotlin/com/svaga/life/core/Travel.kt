package com.svaga.life.core

/** A place in one of the six lands, found during free travel after the story. */
data class Place(val emoji: String, val name: Text2)

/**
 * Free travel: once the Fog is beaten (chapter 6), the hero can go back to any of the six lands.
 * An expedition needs deeds of the land's stat; each finished one finds the next place there.
 */
object Travel {
    const val PLACES_PER_LAND = 5

    /** Lands in [Stat.entries] order: mountains, steppes, library, grove, fair town, workshops. */
    val PLACES: List<List<Place>> = listOf(
        listOf(Place("🪨", Text2("Перевал Наковальни", "Anvil Pass")), Place("🔥", Text2("Остывший горн", "The cold forge")),
            Place("💎", Text2("Кристальная штольня", "Crystal adit")), Place("🦅", Text2("Гнездо орлов", "Eagles' nest")),
            Place("🏔️", Text2("Вершина Упорства", "Summit of Persistence"))),
        listOf(Place("🌬️", Text2("Поющие ковыли", "Singing feather grass")), Place("🐎", Text2("Табун ветров", "Herd of winds")),
            Place("🏹", Text2("Курган стрелков", "Archers' barrow")), Place("🌅", Text2("Край заката", "Edge of sunset")),
            Place("🌪️", Text2("Глаз бури", "Eye of the storm"))),
        listOf(Place("🕯️", Text2("Читальня свечей", "Candle reading room")), Place("🔭", Text2("Купол звездочётов", "Stargazers' dome")),
            Place("📜", Text2("Архив забытых свитков", "Archive of lost scrolls")), Place("🧮", Text2("Зал загадок", "Hall of riddles")),
            Place("✨", Text2("Книга без конца", "The endless book"))),
        listOf(Place("🍄", Text2("Грибной круг", "Mushroom ring")), Place("🦉", Text2("Дупло совы", "The owl's hollow")),
            Place("💧", Text2("Тихий родник", "Quiet spring")), Place("🌙", Text2("Поляна лунного света", "Moonlight glade")),
            Place("🌳", Text2("Древо снов", "Tree of dreams"))),
        listOf(Place("🎠", Text2("Карусель на площади", "Square carousel")), Place("🎭", Text2("Театр масок", "Theatre of masks")),
            Place("🍯", Text2("Медовые ряды", "Honey stalls")), Place("🎆", Text2("Башня фейерверков", "Firework tower")),
            Place("🏰", Text2("Ратуша дружбы", "Town hall of friendship"))),
        listOf(Place("⚙️", Text2("Шестерёночный мост", "Cogwheel bridge")), Place("🧵", Text2("Ткацкий цех", "Weaving hall")),
            Place("🏺", Text2("Гончарный двор", "Potters' yard")), Place("🔧", Text2("Мастерская изобретателя", "Inventor's workshop")),
            Place("🗝️", Text2("Ключ от всех дверей", "The key to every door"))),
    )

    fun open(s: GameState) = "chapter6" in s.granted

    private fun key(land: Int, n: Int) = "place:$land:$n"
    fun found(s: GameState, land: Int): Int = (0 until PLACES_PER_LAND).count { key(land, it) in s.granted }
    fun foundTotal(s: GameState): Int = PLACES.indices.sumOf { found(s, it) }
    fun need(s: GameState, land: Int) = 5 + 3 * found(s, land)
    fun goldFor(n: Int) = 100 + 50 * n

    fun start(s: GameState, land: Int, now: Long): GameState? {
        if (!open(s) || s.travel != null || land !in PLACES.indices || found(s, land) >= PLACES_PER_LAND) return null
        return s.copy(travel = Expedition(land, now, need(s, land)))
    }

    fun cancel(s: GameState): GameState = s.copy(travel = null)

    fun progress(s: GameState): Int {
        val t = s.travel ?: return 0
        val st = Stat.entries[t.land]
        return s.events.count { it.at >= t.startedAt && (it.ritualId != null || it.questId != null || it.source == Source.TIMER) && (it.xp[st] ?: 0) > 0 }
    }

    /** Finishes the expedition: the next place of the land, gold, a chest; the last place also gives an egg. */
    fun arrive(s: GameState, day: java.time.LocalDate, now: Long, id: String, title: String): Pair<Done, Place?> {
        val lvl = Rules.heroLevel(s).level
        val t = s.travel ?: return Done(s, null, lvl, lvl, Refusal.NOT_REACHED) to null
        if (progress(s) < t.need) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED) to null
        val n = found(s, t.land)
        val place = PLACES[t.land][n]
        val st = Stat.entries[t.land]
        val d = Rules.record(s, Event(id, day, now, title = title, source = Source.AUTO, xp = mapOf(st to 100 + 50 * n), gold = goldFor(n)))
        val last = n == PLACES_PER_LAND - 1
        val next = d.state.copy(travel = null, granted = d.state.granted + key(t.land, n), chests = d.state.chests + 1, eggs = d.state.eggs + if (last) 1 else 0)
        return d.copy(state = next) to place
    }
}
