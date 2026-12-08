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
    val rareEggs: Int = 0,
    /** A unique item from [Content.EVENT_ITEMS] (its base), or 0. Already owned: gold instead. */
    val item: Int = 0,
    val rarity: Rarity = Rarity.COMMON,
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

    private fun world(day: LocalDate): DayEvent = when (roll(day, "w", 6)) {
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
        2 -> DayEvent("chest", EventKind.WORLD, "🎁", Text2("Найденный сундук", "A found chest"),
            Text2("У дороги лежит сундук. Сделай любое дело — и он твой.", "A chest lies by the road. Do any deed and it's yours."),
            need = 1, chests = 1)
        3 -> DayEvent("well", EventKind.WORLD, "⛲", Text2("Колодец желаний", "The wishing well"),
            Text2("Брось в колодец 80 золотых — и со дна поднимется тёплое яйцо.", "Throw 80 gold into the well and a warm egg rises from the bottom."),
            cost = 80, eggs = 1, rarity = Rarity.RARE)
        4 -> DayEvent("smith", EventKind.WORLD, "⚒️", Text2("Подмастерье Боруна", "Borun's apprentice"),
            Text2("Подмастерье выковал молот, но отдаст его только сильному: 3 дела Силы сегодня.", "The apprentice forged a hammer and will give it only to the strong: 3 Strength deeds today."),
            need = 3, stat = Stat.STR, item = 111, rarity = Rarity.EPIC)
        else -> DayEvent("fair_stall", EventKind.WORLD, "🧲", Text2("Лоток на ярмарке", "A fair stall"),
            Text2("Мира прячет на лотке подкову удачи. Поболтай с людьми: 2 дела Обаяния.", "Mira hides a lucky horseshoe at her stall. Chat with people: 2 Charm deeds."),
            need = 2, stat = Stat.CHA, item = 112, rarity = Rarity.EPIC)
    }

    private fun pet(day: LocalDate): DayEvent = when (roll(day, "p", 3)) {
        0 -> DayEvent("pet_find", EventKind.PET, "🐾", Text2("Питомец что-то нашёл", "Your pet found something"),
            Text2("Питомец притащил из кустов свёрток. Похвали его — сделай одно дело — и посмотри, что внутри.",
                "Your pet dragged a bundle out of the bushes. Praise it with one deed and see what's inside."),
            need = 1, chests = 1)
        1 -> DayEvent("pet_trail", EventKind.PET, "👣", Text2("Питомец взял след", "Your pet found a trail"),
            Text2("Питомец рвётся по следу в лес. Догони его: 2 дела Ловкости — и узнаешь, что он нашёл.", "Your pet dashes into the woods on a trail. Catch up: 2 Agility deeds and see what it found."),
            need = 2, stat = Stat.AGI, item = 114, rarity = Rarity.RARE)
        else -> DayEvent("pet_gift", EventKind.PET, "💝", Text2("Подарок от питомца", "A gift from your pet"),
            Text2("Питомец принёс тебе подарок. Просто так.", "Your pet brought you a gift. Just because."),
            gold = 60)
    }

    private fun hero(day: LocalDate): DayEvent {
        val st = Stat.entries[roll(day, "hs", 6)]
        val n = STAT_NAME.getValue(st)
        return when (roll(day, "h", 4)) {
            0 -> DayEvent("trial", EventKind.HERO, "⚔️", Text2("Особое испытание", "A special trial"),
                Text2("Испытание ${n.ru}: сделай 3 дела ${n.ru} до конца дня.", "Trial of ${n.en}: do 3 ${n.en} deeds before the day ends."),
                need = 3, stat = st, gold = 120, xp = 150)
            1 -> DayEvent("duel", EventKind.HERO, "🌑", Text2("Поединок с тенью", "A duel with the shadow"),
                Text2("Твоя тень бросает вызов: 5 любых дел сегодня. Победишь — сундук и много опыта.", "Your shadow challenges you: any 5 deeds today. Win and get a chest and lots of XP."),
                need = 5, chests = 1, xp = 220, rarity = Rarity.RARE)
            2 -> DayEvent("stargazer", EventKind.HERO, "🔭", Text2("Звездочёт", "The stargazer"),
                Text2("Совень одолжит шапку звездочёта тому, кто сегодня сделает 2 дела Ума.", "Soven will lend the stargazer's cap to whoever does 2 Mind deeds today."),
                need = 2, stat = Stat.INT, item = 113, rarity = Rarity.EPIC)
            else -> DayEvent("errand", EventKind.HERO, "📜", Text2("Временное задание", "A timed task"),
                Text2("Гонец просит помощи: 4 любых дела сегодня, и награда твоя.", "A messenger asks for help: any 4 deeds today and the reward is yours."),
                need = 4, gold = 100, xp = 100)
        }
    }

    private fun seasonal(day: LocalDate): DayEvent = if (roll(day, "s2", 2) == 0) seasonal2(day) else when (season(day)) {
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

    private fun seasonal2(day: LocalDate): DayEvent = when (season(day)) {
        0 -> DayEvent("kolyada", EventKind.SEASON, "🎶", Text2("Колядки", "Carolling"),
            Text2("Ряженые ходят по дворам с песнями. Подпой им: 3 дела Обаяния — и угостят на славу.", "Mummers go from house to house singing. Join in: 3 Charm deeds and they'll treat you well."),
            need = 3, stat = Stat.CHA, gold = 150, eggs = 1, rarity = Rarity.RARE)
        1 -> DayEvent("birch", EventKind.SEASON, "🌿", Text2("Берёзовый сок", "Birch sap"),
            Text2("Берёзы проснулись. Смастери из бересты щит: 2 дела Мастерства.", "The birches woke up. Make a shield from the bark: 2 Mastery deeds."),
            need = 2, stat = Stat.CRA, item = 115, rarity = Rarity.RARE)
        2 -> DayEvent("kupala", EventKind.SEASON, "🔥", Text2("Купальская ночь", "Kupala night"),
            Text2("Костры до неба, венки на воде. Говорят, в эту ночь цветёт папоротник: 3 дела — и ищи клад.", "Bonfires to the sky, wreaths on the water. They say the fern blooms tonight: 3 deeds and go treasure hunting."),
            need = 3, gold = 200, chests = 1, rarity = Rarity.EPIC)
        else -> DayEvent("mushrooms", EventKind.SEASON, "🍄", Text2("Грибная охота", "Mushroom hunt"),
            Text2("После дождя лес полон грибов. 2 дела Ловкости — и полное лукошко, а под ним что-то круглое…", "After the rain the woods are full of mushrooms. 2 Agility deeds for a full basket, and something round under it…"),
            need = 2, stat = Stat.AGI, gold = 120, eggs = 1, rarity = Rarity.RARE)
    }

    private fun legendary(day: LocalDate): DayEvent = if (roll(day, "l", 2) == 0)
        DayEvent("firebird", EventKind.RARE, "🪶", Text2("Жар-птица", "The Firebird"),
            Text2("Ночью над садом пролетела Жар-птица и обронила перо. Оно светится! 3 дела — и перо твоё.", "At night the Firebird flew over the garden and dropped a feather. It glows! 3 deeds and the feather is yours."),
            need = 3, item = 110, rarity = Rarity.LEGENDARY)
    else
        DayEvent("star_egg", EventKind.RARE, "🌟", Text2("Звёздное яйцо", "A starry egg"),
            Text2("С неба упала звезда — и это яйцо! Из него вылупится тот, кого у тебя ещё нет. 2 дела, чтобы донести его домой.", "A star fell from the sky, and it's an egg! It hatches a pet you don't have yet. 2 deeds to carry it home."),
            need = 2, rareEggs = 1, rarity = Rarity.LEGENDARY)

    private fun rare(day: LocalDate): DayEvent = when (roll(day, "r", 3)) {
        0 -> DayEvent("star_fox", EventKind.RARE, "🌠", Text2("Звёздный лис", "The star fox"),
            Text2("Ночью мимо пробежал лис из звёздного света и обронил яйцо. Сделай одно дело, чтобы поднять его.",
                "A fox made of starlight ran by and dropped an egg. Do one deed to pick it up."),
            need = 1, eggs = 1, rarity = Rarity.EPIC)
        1 -> DayEvent("old_map", EventKind.RARE, "🗺️", Text2("Старая карта", "An old map"),
            Text2("В книге нашлась карта с крестиком. 3 дела сегодня — и клад откопан.", "A map with an X fell out of a book. 3 deeds today and the treasure is dug up."),
            need = 3, gold = 250, chests = 2, rarity = Rarity.EPIC)
        else -> DayEvent("fog_spirit", EventKind.RARE, "🕯️", Text2("Добрый дух тумана", "A kind fog spirit"),
            Text2("Не весь туман зол. Этот дух дарит тайную награду — просто забери её.", "Not all fog is evil. This spirit gives a secret reward: just take it."),
            gold = 200, xp = 200, rarity = Rarity.EPIC)
    }

    /** Today's event, or null on a quiet day. About two days in three bring something. */
    fun of(s: GameState, day: LocalDate): DayEvent? {
        val h = s.hero ?: return null
        if (day.isBefore(h.createdDay.plusDays(QUIET_DAYS.toLong()))) return null
        val r = roll(day, "kind:" + h.createdDay, 100)
        return when {
            r < 1 -> legendary(day)
            r < 4 -> rare(day)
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
        var next = d.state.copy(
            granted = d.state.granted + key(day), chests = d.state.chests + e.chests, eggs = d.state.eggs + e.eggs,
            rareEggs = d.state.rareEggs + e.rareEggs,
        )
        Content.eventItem(e.item)?.let { it ->
            next = if (next.items.any { i -> i.base == it.base }) {
                // a second copy turns into gold
                next.copy(events = next.events + Event("$id-g", day, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = 150))
            } else {
                val item = Item("$id-i", it.slot, it.rarity, it.stat, it.base)
                next.copy(items = next.items + item, equipped = if (it.slot in next.equipped) next.equipped else next.equipped + (it.slot to item.id))
            }
        }
        if (e.cost > 0) next = next.copy(purchases = next.purchases + Purchase("$id-p", "event:${e.code}", title, e.cost, now))
        return d.copy(state = next)
    }

    /** Events taken so far, by kind, for the chronicle and titles. */
    fun claimedCount(s: GameState) = s.granted.count { it.startsWith("ev:") }
}
