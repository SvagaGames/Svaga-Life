package com.svaga.life.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * New Year 2027: the festive look (15 December – 14 January) and "Gifts under the tree": one gift a day from
 * 25 December to 8 January. A missed gift can still be taken later while the gifts last. On 31 December the
 * tree holds Grandfather Frost's hat, on 1 January a starry egg.
 */
object NewYear {
    val DECOR_FROM: LocalDate = LocalDate.of(2026, 12, 15)
    val DECOR_TO: LocalDate = LocalDate.of(2027, 1, 14)
    val GIFTS_FROM: LocalDate = LocalDate.of(2026, 12, 25)
    const val GIFTS = 15
    const val HAT = 117

    fun decorOn(day: LocalDate) = !day.isBefore(DECOR_FROM) && !day.isAfter(DECOR_TO)

    data class Gift(val n: Int, val date: LocalDate, val prize: Prize, val hat: Boolean = false, val emoji: String = "🎁")

    val GIFTS_LIST: List<Gift> = (1..GIFTS).map { n ->
        val d = GIFTS_FROM.plusDays((n - 1).toLong())
        when {
            d == LocalDate.of(2026, 12, 31) -> Gift(n, d, Prize(gold = 202), hat = true, emoji = "🎅")
            d == LocalDate.of(2027, 1, 1) -> Gift(n, d, Prize(gold = 207, rareEggs = 1), emoji = "🌟")
            d == LocalDate.of(2027, 1, 7) -> Gift(n, d, Prize(chests = 2), emoji = "⭐")
            n % 4 == 0 -> Gift(n, d, Prize(eggs = 1), emoji = "🥚")
            n % 3 == 0 -> Gift(n, d, Prize(chests = 1))
            else -> Gift(n, d, Prize(gold = 50 + 10 * n), emoji = "🍬")
        }
    }

    val GIFTS_TO: LocalDate = GIFTS_LIST.last().date

    private fun key(g: Gift) = "ny27:${g.n}"
    fun taken(s: GameState, g: Gift) = key(g) in s.granted
    fun open(g: Gift, today: LocalDate) = !g.date.isAfter(today) && !today.isAfter(GIFTS_TO)
    fun takenCount(s: GameState) = GIFTS_LIST.count { taken(s, it) }
    fun waiting(s: GameState, today: LocalDate) = GIFTS_LIST.count { open(it, today) && !taken(s, it) }
    fun showTree(today: LocalDate) = decorOn(today)
    fun daysToGifts(today: LocalDate) = ChronoUnit.DAYS.between(today, GIFTS_FROM).toInt()

    fun take(s: GameState, today: LocalDate, n: Int, now: Long, id: String, title: String): GameState? {
        val g = GIFTS_LIST.firstOrNull { it.n == n } ?: return null
        if (!open(g, today) || taken(s, g)) return null
        val p = g.prize
        var next = s.copy(
            granted = s.granted + key(g), chests = s.chests + p.chests, eggs = s.eggs + p.eggs, rareEggs = s.rareEggs + p.rareEggs,
            events = if (p.gold > 0) s.events + Event(id, today, now, title = title, source = Source.AUTO, xp = emptyMap(), gold = p.gold) else s.events,
        )
        if (g.hat && next.items.none { it.base == HAT }) Content.eventItem(HAT)?.let { e ->
            val item = Item("$id-hat", e.slot, e.rarity, e.stat, e.base)
            next = next.copy(items = next.items + item, equipped = next.equipped + (e.slot to item.id))
        }
        return next
    }
}
