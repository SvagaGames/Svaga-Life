package com.svaga.life.core

import java.time.LocalDate

enum class EventKind(val code: String) { WORLD("world"), PET("pet"), HERO("hero"), SEASON("season"), RARE("rare") }

/**
 * A random event of the day. [need] deeds ([stat] ones, or any if null) must be done that day, or [cost] gold paid
 * (the merchant), before the reward can be taken. The same day gives the same event on every phone.
 */
data class DayEvent(
    val code: String,
    val kind: EventKind,
    val emoji: String,
    val title: Text2,
    val text: Text2,
    val need: Int = 0,
    val stat: Stat? = null,
    val cost: Int = 0,
    val gold: Int = 0,
    val xp: Int = 0,
    val chests: Int = 0,
    val eggs: Int = 0,
)

object Events {
    /** Events start on the hero's third day so the first days stay calm. */
    const val QUIET_DAYS = 2

    private fun hash(s: String): Int {
        var h = 0x811C9DC5.toInt()
        for (c in s) { h = h xor c.code; h *= 16777619 }
        return h xor (h ushr 15)
    }

    private fun roll(day: LocalDate, salt: String, n: Int) = Math.floorMod(hash("$day:$salt"), n)

    fun season(day: LocalDate): Int = when (day.monthValue) { 12, 1, 2 -> 0; 3, 4, 5 -> 1; 6, 7, 8 -> 2; else -> 3 }

    private val STAT_NAME = mapOf(
        Stat.STR to Text2("Силы", "Strength"), Stat.AGI to Text2("Ловкости", "Agility"), Stat.INT to Text2("Ума", "Mind"),
        Stat.SPI to Text2("Духа", "Spirit"), Stat.CHA to Text2("Обаяния", "Charm"), Stat.CRA to Text2("Мастерства", "Mastery"),
    )

    private fun world(day: LocalDate): DayEvent = when (roll(day, "w", 3)) {
        0 -> {
            val st = Stat.entries[roll(day, "ws", 6)]
            val n = STAT_NAME.getValue(st)
            DayEvent("traveler", EventKind.WORLD, "🧳", Text2("Путешественник", "A traveler"),
                Text2("У костра сидит путник. Он расскажет дорогу к тайнику, если покажешь себя в делах ${n.ru}: 2 дела сегодня.",
                    "A traveler sits by the fire. He'll tell you the way to a cache if you prove yourself in ${n.en}: 2 deeds today."),
                need = 2, stat = st, gold = 80, xp = 60)
        }
        1 -> DayEvent("merchant", EventKind.WORLD, "🧺", Text2("Бродячий торговец", "A wandering merchant"),
            Text2("Торговец продаёт запечатанный сундук. Только сегодня — за 150 золота.",
                "A merchant sells a sealed chest. Today only, for 150 gold."),
            cost = 150, chests = 1)
        else -> DayEvent("chest", EventKind.WORLD, "🎁", Text2("Найденный сундук", "A found chest"),
            Text2("У дороги лежит сундук. Сделай любое дело — и он твой.", "A chest lies by the road. Do any deed and it's yours."),
            need = 1, chests = 1)
    }

    private fun pet(day: LocalDate): DayEvent = when (roll(day, "p", 2)) {
        0 -> DayEvent("pet_find", EventKind.PET, "🐾", Text2("Питомец что-то нашёл", "Your pet found something"),
            Text2("Питомец притащил из кустов свёрток. Похвали его — сделай одно дело — и посмотри, что внутри.",
                "Your pet dragged a bundle out of the bushes. Praise it with one deed and see what's inside."),
            need = 1, chests = 1)
        else -> DayEvent("pet_gift", EventKind.PET, "💝", Text2("Подарок от питомца", "A gift from your pet"),
            Text2("Питомец принёс тебе подарок. Просто так.", "Your pet brought you a gift. Just because."),
            gold = 60)
    }

    private fun hero(day: LocalDate): DayEvent {
        val st = Stat.entries[roll(day, "hs", 6)]
        val n = STAT_NAME.getValue(st)
        return if (roll(day, "h", 2) == 0)
            DayEvent("trial", EventKind.HERO, "⚔️", Text2("Особое испытание", "A special trial"),
                Text2("Испытание ${n.ru}: сделай 3 дела ${n.ru} до конца дня.", "Trial of ${n.en}: do 3 ${n.en} deeds before the day ends."),
                need = 3, stat = st, gold = 120, xp = 150)
        else
            DayEvent("errand", EventKind.HERO, "📜", Text2("Временное задание", "A timed task"),
                Text2("Гонец просит помощи: 4 любых дела сегодня, и награда твоя.", "A messenger asks for help: any 4 deeds today and the reward is yours."),
                need = 4, gold = 100, xp = 100)
    }

    private fun seasonal(day: LocalDate): DayEvent = when (season(day)) {
        0 -> DayEvent("winter", EventKind.SEASON, "❄️", Text2("Зимний вечер", "A winter evening"),
            Text2("Снег скрипит, в окнах огни. Сделай 2 дела Духа или Обаяния — и согрейся.", "Snow creaks, windows glow. Do 2 Spirit or Charm deeds to warm up."),
            need = 2, stat = if (roll(day, "s", 2) == 0) Stat.SPI else Stat.CHA, gold = 90, xp = 80)
        1 -> DayEvent("spring", EventKind.SEASON, "🌱", Text2("Весенняя капель", "Spring thaw"),
            Text2("Всё оживает. 2 дела Ловкости — прогулка по весне.", "Everything wakes up. 2 Agility deeds: a spring walk."),
            need = 2, stat = Stat.AGI, gold = 90, xp = 80)
        2 -> DayEvent("summer", EventKind.SEASON, "☀️", Text2("Летний зной", "Summer heat"),
            Text2("Длинный день — много сил. 3 любых дела до заката.", "A long day, lots of energy. Any 3 deeds before sunset."),
            need = 3, gold = 90, xp = 80)
        else -> DayEvent("autumn", EventKind.SEASON, "🍂", Text2("Осенний урожай", "Autumn harvest"),
            Text2("Пора собирать плоды. 2 дела Ума или Мастерства.", "Harvest time. 2 Mind or Mastery deeds."),
            need = 2, stat = if (roll(day, "s", 2) == 0) Stat.INT else Stat.CRA, gold = 90, xp = 80)
    }

    private fun rare(day: LocalDate): DayEvent = when (roll(day, "r", 3)) {
        0 -> DayEvent("star_fox", EventKind.RARE, "🌠", Text2("Звёздный лис", "The star fox"),
            Text2("Ночью мимо пробежал лис из звёздного света и обронил яйцо. Сделай одно дело, чтобы поднять его.",
                "A fox made of starlight ran by and dropped an egg. Do one deed to pick it up."),
            need = 1, eggs = 1)
        1 -> DayEvent("old_map", EventKind.RARE, "🗺️", Text2("Старая карта", "An old map"),
            Text2("В книге нашлась карта с крестиком. 3 дела сегодня — и клад откопан.", "A map with an X fell out of a book. 3 deeds today and the treasure is dug up."),
            need = 3, gold = 250, chests = 2)
        else -> DayEvent("fog_spirit", EventKind.RARE, "🕯️", Text2("Добрый дух тумана", "A kind fog spirit"),
            Text2("Не весь туман зол. Этот дух дарит тайную награду — просто забери её.", "Not all fog is evil. This spirit gives a secret reward: just take it."),
            gold = 200, xp = 200)
    }

    /** Today's event, or null on a quiet day. About two days in three bring something. */
    fun of(s: GameState, day: LocalDate): DayEvent? {
        val h = s.hero ?: return null
        if (day.isBefore(h.createdDay.plusDays(QUIET_DAYS.toLong()))) return null
        val r = roll(day, "kind:" + h.createdDay, 100)
        return when {
            r < 3 -> rare(day)
            r < 15 -> if (Home.active(s) != null) pet(day) else world(day)
            r < 35 -> world(day)
            r < 52 -> hero(day)
            r < 66 -> seasonal(day)
            else -> null
        }
    }

    fun key(day: LocalDate) = "ev:$day"
    fun claimed(s: GameState, day: LocalDate) = key(day) in s.granted

    /** Deeds done on [day] that count for an event ([stat] ones, or any). */
    fun progress(s: GameState, e: DayEvent, day: LocalDate): Int = s.events.count {
        it.day == day && (it.ritualId != null || it.questId != null || it.source == Source.TIMER) &&
            (e.stat == null || (it.xp[e.stat] ?: 0) > 0)
    }

    fun ready(s: GameState, e: DayEvent, day: LocalDate) =
        !claimed(s, day) && progress(s, e, day) >= e.need && (e.cost == 0 || Rules.gold(s) >= e.cost)

    fun claim(s: GameState, day: LocalDate, now: Long, id: String, title: String): Done {
        val lvl = Rules.heroLevel(s).level
        val e = of(s, day) ?: return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        if (claimed(s, day)) return Done(s, null, lvl, lvl, Refusal.ALREADY_DONE)
        if (!ready(s, e, day)) return Done(s, null, lvl, lvl, Refusal.NOT_REACHED)
        val stats = e.stat?.let { listOf(it) } ?: Stat.entries
        val xp = if (e.xp > 0) stats.associateWith { (e.xp / stats.size).coerceAtLeast(1) } else emptyMap()
        val ev = Event(id, day, now, title = title, source = Source.AUTO, xp = xp, gold = e.gold)
        val d = Rules.record(s, ev)
        var next = d.state.copy(granted = d.state.granted + key(day), chests = d.state.chests + e.chests, eggs = d.state.eggs + e.eggs)
        if (e.cost > 0) next = next.copy(purchases = next.purchases + Purchase("$id-p", "event:${e.code}", title, e.cost, now))
        return d.copy(state = next)
    }

    /** Events taken so far, by kind, for the chronicle and titles. */
    fun claimedCount(s: GameState) = s.granted.count { it.startsWith("ev:") }
}
