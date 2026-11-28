package com.svaga.life.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {
    private val d0 = LocalDate.of(2026, 12, 1)
    private val hero = Hero("Гарик", createdDay = d0)
    private val read = Ritual("r1", "Чтение", "📖", listOf(Stat.INT), 20, createdDay = d0)
    private val steps = Ritual("r2", "Шаги", "👣", listOf(Stat.AGI), 30, Check.STEPS, 10_000, d0)
    private var n = 0
    private fun id() = "e${n++}"
    private fun base() = GameState(hero = hero, rituals = listOf(read, steps))

    @Test fun levelCurve() {
        assertEquals(1, Leveling.of(0).level)
        assertEquals(1, Leveling.of(99).level)
        assertEquals(2, Leveling.of(100).level)
        assertEquals(112, Leveling.cost(2, 100))
        assertEquals(3, Leveling.of(212).level)
    }

    @Test fun manualGives80Percent() {
        val d = Rules.completeRitual(base(), read, d0, Source.MANUAL, 0, id())
        // streak 1 -> x(1 + 1/30); 20 * 0.8 * 1.0333 = 16.5 -> 17
        assertEquals(17, d.event!!.totalXp)
        assertEquals(1, d.event!!.gold)
    }

    @Test fun cannotDoTwiceADay() {
        val a = Rules.completeRitual(base(), read, d0, Source.MANUAL, 0, id()).state
        val b = Rules.completeRitual(a, read, d0, Source.MANUAL, 0, id())
        assertEquals(Refusal.ALREADY_DONE, b.refused)
    }

    @Test fun stepsNeedTarget() {
        val low = Rules.completeRitual(base(), steps, d0, Source.AUTO, 0, id(), amount = 8000)
        assertEquals(Refusal.NOT_REACHED, low.refused)
        val ok = Rules.completeRitual(base(), steps, d0, Source.AUTO, 0, id(), amount = 12000)
        assertNull(ok.refused)
        assertEquals(31, ok.event!!.totalXp) // 30 * 1.0 * 1.0333
    }

    @Test fun streakGrowsAndShieldsCoverMisses() {
        var s = base()
        for (i in 0 until 5) s = Rules.completeRitual(s, read, d0.plusDays(i.toLong()), Source.MANUAL, 0, id()).state
        assertEquals(5, Rules.streak(s, read, d0.plusDays(4)))
        // today not done yet: streak stays
        assertEquals(5, Rules.streak(s, read, d0.plusDays(5)))
        // two missed days (5, 6) are covered by the two December shields
        assertEquals(5, Rules.streak(s, read, d0.plusDays(7)))
        assertEquals(0, Rules.streakInfo(s, read, d0.plusDays(7)).shieldsLeft)
        // the third miss halves it
        assertEquals(2, Rules.streak(s, read, d0.plusDays(8)))
    }

    @Test fun manualCapPerDay() {
        val big = Ritual("big", "Big", "x", listOf(Stat.CRA), 1000, createdDay = d0)
        val big2 = big.copy(id = "big2")
        val big3 = big.copy(id = "big3")
        var s = base().copy(rituals = listOf(big, big2, big3))
        s = Rules.completeRitual(s, big, d0, Source.MANUAL, 0, id()).state
        s = Rules.completeRitual(s, big2, d0, Source.MANUAL, 0, id()).state
        assertEquals(1500, s.events.sumOf { it.totalXp })
        assertEquals(Refusal.DAILY_CAP, Rules.completeRitual(s, big3, d0, Source.MANUAL, 0, id()).refused)
        // a photo still counts
        assertNull(Rules.completeRitual(s, big3, d0, Source.PHOTO, 0, id()).refused)
    }

    @Test fun classBonus() {
        val s = base().copy(hero = hero.copy(heroClass = HeroClass.SAGE))
        assertEquals(20, Rules.completeRitual(s, read, d0, Source.MANUAL, 0, id()).event!!.totalXp) // 16.5 * 1.2
    }

    @Test fun questsAreStableAndSwap() {
        val q = Rules.questsOf(d0)
        assertEquals(3, q.size)
        assertEquals(q, Rules.questsOf(d0))
        assertEquals(3, q.map { it.id }.toSet().size)
        assertNotEquals(q.last(), Rules.questsOf(d0, 1).last())
        assertEquals(q.take(2), Rules.questsOf(d0, 1).take(2))
        assertNotEquals(q, Rules.questsOf(d0.plusDays(1)))
    }

    @Test fun focusAndGoldAndShop() {
        var s = Rules.focus(base(), Stat.CRA, 50, d0, 0, id(), "Фокус").state
        assertEquals(100, Rules.heroXp(s))
        assertEquals(10, Rules.gold(s))
        assertEquals(Refusal.NOT_REACHED, Rules.focus(s, Stat.CRA, 10, d0, 0, id(), "x").refused)
        val pizza = Reward("p", "Пицца", "🍕", 8)
        s = Rules.buy(s, pizza, 0, id()).state
        assertEquals(2, Rules.gold(s))
        assertEquals(Refusal.NO_GOLD, Rules.buy(s, pizza, 0, id()).refused)
    }

    @Test fun chapterOne() {
        var s = base()
        assertTrue(Rules.chapter1(s).none { it.done })
        assertEquals(Refusal.NOT_REACHED, Rules.claimChapter1(s, d0, 0, id(), "Глава 1").refused)
        for (i in 0 until 3) s = Rules.completeRitual(s, read, d0.plusDays(i.toLong()), Source.PHOTO, 0, id()).state
        s = Rules.completeRitual(s, steps, d0, Source.AUTO, 0, id(), amount = 7500).let { if (it.refused == null) it.state else s }
        s = s.copy(rituals = listOf(read, steps.copy(target = 7000)))
        s = Rules.completeRitual(s, s.rituals[1], d0, Source.AUTO, 0, id(), amount = 7500).state
        s = Rules.focus(s, Stat.CRA, 30, d0, 0, id(), "Фокус").state
        for (q in Rules.questsOf(d0)) s = Rules.completeQuest(s, q, d0, Source.PHOTO, 0, id(), q.title.ru).state
        while (Rules.heroLevel(s).level < 3) s = Rules.focus(s, Stat.INT, 120, d0, 0, id(), "Фокус").state
        assertTrue(Rules.chapter1(s).all { it.done }, Rules.chapter1(s).toString())
        val c = Rules.claimChapter1(s, d0, 0, id(), "Глава 1")
        assertNull(c.refused)
        assertEquals(Refusal.ALREADY_DONE, Rules.claimChapter1(c.state, d0, 0, id(), "Глава 1").refused)
        assertTrue("awakened" in Rules.titles(c.state))
    }

    @Test fun levelUpIsReported() {
        val d = Rules.focus(base(), Stat.CRA, 60, d0, 0, id(), "Фокус")
        assertEquals(1, d.levelBefore)
        assertEquals(2, d.levelAfter)
        assertTrue(d.leveledUp)
    }
}
