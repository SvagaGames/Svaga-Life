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

    @Test fun laterChaptersOpenInOrder() {
        var s = base()
        assertTrue(!Rules.chapterOpen(2, s))
        assertEquals(Refusal.NOT_REACHED, Rules.claimChapter(2, s, d0, 0, id(), "Глава 2").refused)
        // a week of reading in a row gives the 3- and 7-day streak steps
        for (i in 0 until 7) s = Rules.completeRitual(s, read, d0.plusDays(i.toLong()), Source.PHOTO, 0, id()).state
        assertTrue(Rules.longestStreak(s) >= 7)
        assertTrue(Rules.chapter2(s).first { it.code == "streak3" }.done)
        assertTrue(Rules.chapter3(s).first { it.code == "streak7" }.done)
        // pretend chapter 1 is claimed and everything for chapter 2 is reached
        s = s.copy(granted = s.granted + "chapter1", rituals = listOf(read, steps.copy(target = 7000)))
        for (i in 0 until 8) s = Rules.completeRitual(s, s.rituals[1], d0.plusDays(10L + i), Source.AUTO, 0, id(), amount = 7000).state
        s = Rules.addBoss(s, Boss("b", "Лень", "👹", null, 100, 0))
        s = Rules.defeatBoss(s, s.bosses[0], 1, d0, id(), "Победа").let { if (it.refused == null) it.state else s }
        while ((Rules.statLevels(s)[Stat.AGI]?.level ?: 1) < 3 || Rules.heroLevel(s).level < 6) s = Rules.focus(s, Stat.AGI, 120, d0, 0, id(), "Фокус").state
        assertTrue(Rules.chapter2(s).all { it.done }, Rules.chapter2(s).toString())
        val chests = s.chests
        val c = Rules.claimChapter(2, s, d0, 0, id(), "Глава 2")
        assertNull(c.refused)
        assertTrue(c.state.chests >= chests + 1) // +1 for the chapter, more if the reward levels the hero up
        assertTrue("wanderer" in Rules.titles(c.state))
        assertTrue(Rules.chapterOpen(3, c.state))
    }

    @Test fun foundersAreHeroesOfTheFirstSeason() {
        val s = base()
        val h = s.hero!!
        assertTrue("founder" in Rules.titles(s.copy(hero = h.copy(createdDay = LocalDate.of(2026, 12, 1)))))
        assertTrue("founder" !in Rules.titles(s.copy(hero = h.copy(createdDay = LocalDate.of(2027, 3, 1)))))
    }

    @Test fun aboutOneDeedInTenIsCritical() {
        val n = (0 until 10_000).count { Rules.isCrit("e$it") }
        assertTrue(n in 800..1200, "crits: $n")
        // a critical tick gives twice the experience of a normal one
        val critId = (0 until 1000).map { "c$it" }.first { Rules.isCrit(it) }
        val plainId = (0 until 1000).map { "p$it" }.first { !Rules.isCrit(it) }
        val a = Rules.completeRitual(base(), read, d0, Source.PHOTO, 0, critId).event!!
        val b = Rules.completeRitual(base(), read, d0, Source.PHOTO, 0, plainId).event!!
        assertTrue(a.crit && !b.crit)
        assertTrue(kotlin.math.abs(b.totalXp * 2 - a.totalXp) <= 1, "${a.totalXp} vs ${b.totalXp}") // rounding per stat
    }

    @Test fun perfectDayOncePerDay() {
        var s = base().copy(rituals = listOf(read))
        assertEquals(Refusal.NOT_REACHED, Rules.claimPerfectDay(s, d0, 0, id(), "Идеальный день").refused)
        s = Rules.completeRitual(s, read, d0, Source.PHOTO, 0, id()).state
        for (q in Rules.questsOf(d0)) s = Rules.completeQuest(s, q, d0, Source.PHOTO, 0, id(), q.title.ru).state
        assertTrue(Rules.isPerfect(s, d0))
        val c = Rules.claimPerfectDay(s, d0, 0, id(), "Идеальный день")
        assertNull(c.refused)
        assertEquals(s.chests + 1, c.state.chests)
        assertEquals(Rules.gold(s) + Rules.PERFECT_GOLD, Rules.gold(c.state))
        assertEquals(Refusal.ALREADY_DONE, Rules.claimPerfectDay(c.state, d0, 0, id(), "Идеальный день").refused)
    }

    @Test fun winterLightsGivesTheScarf() {
        assertTrue(Rules.winterOn(LocalDate.of(2026, 12, 20)) && Rules.winterOn(LocalDate.of(2027, 1, 10)))
        assertTrue(!Rules.winterOn(LocalDate.of(2026, 12, 19)) && !Rules.winterOn(LocalDate.of(2027, 1, 11)))
        assertEquals("winter2026", Rules.winterKey(LocalDate.of(2027, 1, 5)))
        var s = base().copy(rituals = listOf(read))
        var day = LocalDate.of(2026, 12, 20)
        for (i in 0 until 4) {
            s = Rules.completeRitual(s, read, day, Source.PHOTO, 0, id()).state
            s = Rules.completeQuest(s, Rules.winterQuest(day)!!, day, Source.PHOTO, 0, id(), "Зима").state
            day = day.plusDays(1)
        }
        assertEquals(16, Rules.snowflakes(s, day))
        val got = Rules.claimWinter(s, day, "scarf")!!
        assertTrue(got.items.any { it.base == Content.WINTER_SCARF && it.rarity == Rarity.LEGENDARY })
        assertTrue("winter_keeper" in Rules.titles(got))
        assertNull(Rules.claimWinter(got, day, "scarf2"))
        assertEquals(0, Rules.snowflakes(s, LocalDate.of(2027, 2, 1)))
    }

    @Test fun seasonsFollowTheArchiveCalendar() {
        assertEquals("2026-winter", Rules.seasonOf(LocalDate.of(2026, 12, 4)).key)
        assertEquals("2026-winter", Rules.seasonOf(LocalDate.of(2027, 2, 28)).key)
        assertEquals("2027-spring", Rules.seasonOf(LocalDate.of(2027, 3, 1)).key)
        assertEquals("2027-autumn", Rules.seasonOf(LocalDate.of(2027, 11, 30)).key)
        assertEquals(LocalDate.of(2027, 3, 1), Rules.seasonOf(LocalDate.of(2027, 1, 15)).end)
        var s = base().copy(rituals = listOf(read))
        s = Rules.completeRitual(s, read, LocalDate.of(2026, 11, 30), Source.PHOTO, 0, id()).state
        val before = Rules.seasonXp(s, LocalDate.of(2026, 12, 2))
        assertEquals(0, before)
        s = Rules.completeRitual(s, read, LocalDate.of(2026, 12, 2), Source.PHOTO, 0, id()).state
        assertTrue(Rules.seasonXp(s, LocalDate.of(2026, 12, 2)) > 0)
        assertEquals(0, Rules.seasonXp(s, LocalDate.of(2027, 3, 1)))
    }

    @Test fun festivalsSwitchByTheDate() {
        assertEquals("spring", Rules.festivalOn(LocalDate.of(2027, 3, 20))?.code)
        assertEquals("spring", Rules.festivalOn(LocalDate.of(2027, 4, 10))?.code)
        assertNull(Rules.festivalOn(LocalDate.of(2027, 4, 11)))
        assertEquals("summer", Rules.festivalOn(LocalDate.of(2027, 7, 1))?.code)
        assertEquals("autumn", Rules.festivalOn(LocalDate.of(2027, 10, 10))?.code)
        assertEquals("winter", Rules.festivalOn(LocalDate.of(2027, 1, 3))?.code)
        assertNull(Rules.festivalOn(LocalDate.of(2027, 2, 14)))
        val (next, start) = Rules.nextFestival(LocalDate.of(2027, 2, 14))
        assertEquals("spring", next.code); assertEquals(LocalDate.of(2027, 3, 20), start)
        assertEquals("winter", Rules.nextFestival(LocalDate.of(2027, 10, 11)).first.code)
        // a spring festival: rituals and its quests give petals, the wreath once a year
        var s = base().copy(rituals = listOf(read))
        var day = LocalDate.of(2027, 3, 20)
        for (i in 0 until 4) {
            s = Rules.completeRitual(s, read, day, Source.PHOTO, 0, id()).state
            val q = Rules.festivalQuest(day)!!
            assertTrue(q.id.startsWith("sp_"))
            s = Rules.completeQuest(s, q, day, Source.PHOTO, 0, id(), "Весна").state
            day = day.plusDays(1)
        }
        assertEquals(16, Rules.festivalTokens(s, day))
        val got = Rules.claimFestival(s, day, "wreath")!!
        assertTrue(got.items.any { it.base == Content.SPRING_WREATH && it.rarity == Rarity.LEGENDARY })
        assertTrue("spring_keeper" in Rules.titles(got))
        assertNull(Rules.claimFestival(got, day, "wreath2"))
        assertEquals("spring2027", Rules.festivalKey(Content.FESTIVALS[1], day))
    }

    @Test fun storyPlaysInOrderAndOnce() {
        var s = GameState()
        assertNull(Story.next(s, d0))
        s = base()
        assertEquals("prologue", Story.next(s, d0)?.code)
        s = Story.markSeen(s, "prologue")
        assertNull(Story.next(s, d0))
        s = Rules.completeRitual(s, read, d0, Source.PHOTO, 0, id()).state
        assertEquals("first_deed", Story.next(s, d0)?.code)
        // claiming chapter 1 brings its ending first, then the next chapter's intro
        s = Story.markSeen(s.copy(granted = s.granted + "chapter1" + "scene:first_crit"), "first_deed")
        assertEquals("ch1_end", Story.next(s, d0)?.code)
        s = Story.markSeen(s, "ch1_end")
        assertEquals("ch2_intro", Story.next(s, d0)?.code)
        // every scene has lines, and every speaker line is filled in both languages
        assertTrue(Story.SCENES.all { sc -> sc.lines.isNotEmpty() && sc.lines.all { it.text.ru.isNotBlank() && it.text.en.isNotBlank() } })
        assertEquals(Story.SCENES.size, Story.SCENES.map { it.code }.toSet().size)
    }

    @Test fun welcomeBackAfterThreeQuietDays() {
        var s = Rules.completeRitual(base(), read, d0, Source.PHOTO, 0, id()).state
        assertNull(Story.returnScene(s, d0.plusDays(2)))
        val day = d0.plusDays(3)
        assertTrue(Story.returnScene(s, day) != null)
        s = Story.markReturn(s, day)
        assertNull(Story.returnScene(s, day))
    }

    @Test fun sixChaptersEndTheStory() {
        assertEquals(7, Rules.CHAPTERS)
        var s = base()
        for (n in 1..5) s = s.copy(granted = s.granted + "chapter$n")
        assertTrue(Rules.chapterOpen(6, s))
        assertEquals(5, Rules.chapter(6, s).size)
        s = s.copy(granted = s.granted + "chapter6")
        assertTrue("fogbreaker" in Rules.titles(s))
        assertTrue(Story.SCENES.first { it.code == "epilogue" }.trigger(s, d0))
    }

    @Test fun petsHatchGrowAndHelp() {
        var s = base().copy(eggs = 2)
        val (a, p) = Home.hatch(s, 2, "pet1", 0)!!   // owl: Mind
        s = a
        assertEquals("owl", p.kind)
        assertEquals("pet1", s.activePet)
        assertEquals(1, s.eggs)
        assertEquals(2, Home.bonus(s)[Stat.INT])
        // the same kind again gives growth instead of a twin
        val (b, again) = Home.hatch(s, 2 + Home.PETS.size, "pet2", 0)!!
        assertEquals(1, b.pets.size)
        assertEquals(15, Home.growth(b, again))
        // 25 deeds later it is a youngster: +4%
        var t = b
        for (i in 0 until 10) t = Rules.completeRitual(t, read, d0.plusDays(i.toLong()), Source.PHOTO, 0, id()).state
        assertEquals("Подросток", Home.stage(t, Home.active(t)!!).name.ru)
        assertEquals(4, Home.bonus(t)[Stat.INT])
        // a pet bed makes it ×1.5
        assertEquals(6, Home.bonus(t.copy(furniture = listOf("petbed")))[Stat.INT])
    }

    @Test fun homeUpgradesAndFurniture() {
        var s = base()
        val rich = Event("g", d0, 0, title = "клад", source = Source.AUTO, xp = emptyMap(), gold = 1000)
        s = s.copy(events = s.events + rich)
        assertEquals(2, Home.slots(s))
        s = Home.place(s, "shelf", 0, id(), "Полка")!!
        s = Home.place(s, "fireplace", 0, id(), "Камин")!!
        assertNull(Home.place(s, "bed", 0, id(), "Кровать"))          // shelter holds 2
        s = Home.upgrade(s, 0, id(), "Хижина")!!
        assertEquals(4, Home.slots(s))
        assertEquals(1000 - 200 - 400 - 300, Rules.gold(s))
        assertEquals(5, Home.bonus(s)[Stat.INT])
        assertEquals(10, Home.goldBonus(s))
        // home purchases don't count as treating yourself (chapter 5)
        assertTrue(!Rules.chapter5(s).first { it.code == "rewards3" }.done)
        val back = Home.remove(s, "shelf", 0, d0, id(), "Убрать")
        assertEquals(Rules.gold(s) + 100, Rules.gold(back))
    }

    @Test fun forgeMeltsThreeIntoOneBetter() {
        val items = (1..4).map { Item("i$it", Slot.HEAD, Rarity.COMMON, Stat.STR, 0) }
        var s = base().copy(items = items, equipped = mapOf(Slot.HEAD to "i4"))
        assertNull(Home.forge(s, listOf("i1", "i2", "i4"), 5, "x"))      // a worn one can't be melted
        val (n, it) = Home.forge(s, listOf("i1", "i2", "i3"), 5, "x")!!
        assertEquals(Rarity.RARE, it.rarity)
        assertEquals(2, n.items.size)
    }

    @Test fun weeklyChestForFiveActiveDays() {
        var s = base()
        val monday = Home.weekStart(d0)
        for (i in 0 until 4) s = Rules.completeRitual(s, read, monday.plusDays(i.toLong()), Source.PHOTO, 0, id()).state
        assertNull(Home.claimWeek(s, monday.plusDays(4)))
        s = Rules.completeRitual(s, read, monday.plusDays(4), Source.PHOTO, 0, id()).state
        val c = Home.claimWeek(s, monday.plusDays(6))!!
        assertEquals(s.chests + 1, c.chests)
        assertNull(Home.claimWeek(c, monday.plusDays(6)))
    }

    @Test fun bossesLeaveEggs() {
        var s = base()
        s = Rules.addBoss(s, Boss("b", "Лень", "👹", null, 50, 0))
        for (i in 0 until 5) s = Rules.completeRitual(s, read, d0.plusDays(i.toLong()), Source.PHOTO, 0, id()).state
        val d = Rules.defeatBoss(s, s.bosses[0], 1, d0, id(), "Победа")
        assertNull(d.refused)
        assertEquals(s.eggs + 1, d.state.eggs)
    }

    @Test fun levelUpIsReported() {
        val d = Rules.focus(base(), Stat.CRA, 60, d0, 0, id(), "Фокус")
        assertEquals(1, d.levelBefore)
        assertEquals(2, d.levelAfter)
        assertTrue(d.leveledUp)
    }

    @Test fun levelUpGivesChest() {
        val d = Rules.focus(base(), Stat.CRA, 60, d0, 0, id(), "Фокус")
        assertEquals(1, d.state.chests)
        assertEquals(2, d.state.chestLevel)
    }

    @Test fun bossTakesDamageFromItsStatOnly() {
        val boss = Boss("b", "Дракон", "🐉", Stat.CRA, 200, createdAt = 10)
        var s = Rules.addBoss(base(), boss)
        s = Rules.focus(s, Stat.INT, 60, d0, 5, id(), "до босса").state // before it appeared
        s = Rules.focus(s, Stat.INT, 60, d0, 20, id(), "ум").state // other stat
        assertEquals(0, Rules.bossDamage(s, boss))
        s = Rules.focus(s, Stat.CRA, 60, d0, 30, id(), "мастерство").state
        assertEquals(120, Rules.bossDamage(s, boss))
        assertEquals(Refusal.NOT_REACHED, Rules.defeatBoss(s, boss, 40, d0, id(), "x").refused)
        s = Rules.focus(s, Stat.CRA, 60, d0, 50, id(), "мастерство").state
        val chestsBefore = s.chests
        val d = Rules.defeatBoss(s, s.bosses.first(), 60, d0, id(), "Победа")
        assertNull(d.refused)
        assertEquals(chestsBefore + 1, d.state.chests)
        assertEquals(20, d.event!!.gold)
        assertEquals(Refusal.ALREADY_DONE, Rules.defeatBoss(d.state, d.state.bosses.first(), 70, d0, id(), "x").refused)
    }

    @Test fun lootAndGearBonus() {
        var s = base().copy(chests = 2)
        val (s1, item) = Rules.openChest(s, 100, "i1")!! // roll 100 -> legendary
        assertEquals(Rarity.LEGENDARY, item.rarity)
        assertEquals(1, s1.chests)
        assertEquals("i1", s1.equipped[item.slot]) // empty slot: worn at once
        s = s1
        val bonus = Rules.gearBonus(s)
        assertEquals(10, bonus[item.stat])
        // a quest in that stat gets +10%
        val q = Quest("t", item.stat, 100, "x", Text2("", ""))
        assertEquals(88, Rules.completeQuest(s, q, d0, Source.MANUAL, 0, id(), "t").event!!.totalXp) // 100*0.8*1.1
        assertNull(Rules.openChest(s.copy(chests = 0), 5, "i2"))
        val (s2, second) = Rules.openChest(s, 9999 - (9999 % 7) , "i2")!!
        assertEquals(Rarity.COMMON, second.rarity)
        assertTrue(Rules.sell(s2, item, 0, d0, id(), "sell").items.any { it.id == "i1" }) // worn: not sold
    }

    @Test fun vowsCountDaysPayMilestonesAndForgiveSlips() {
        var s = Vows.add(base(), "v1", "Без сладкого", "🍬", d0)!!
        val v = s.vows.first()
        assertEquals(0, Vows.days(v, d0))
        val c = Vows.check(s, v, d0, 0, id())
        assertNull(c.refused)
        assertEquals(8, c.event!!.totalXp) // 10 Spirit * 0.8
        assertEquals(Refusal.ALREADY_DONE, Vows.check(c.state, v, d0, 1, id()).refused)
        assertTrue(!Rules.isDailyQuest(c.event!!)) // a vow check is not one of the daily quests
        s = c.state
        val day8 = d0.plusDays(8)
        assertEquals(listOf(3 to 50, 7 to 100), Vows.due(s, v, day8))
        val goldBefore = Rules.gold(s)
        s = Vows.claim(s, v, day8, 0, id(), "Вехи")
        assertEquals(goldBefore + 150, Rules.gold(s))
        assertTrue(Vows.due(s, v, day8).isEmpty())
        assertEquals(14, Vows.nextMilestone(v, day8))
        s = Vows.slip(s, s.vows.first(), day8)
        val after = s.vows.first()
        assertEquals(0, Vows.days(after, day8))
        assertEquals(8, after.bestDays)
        assertEquals(1, after.slips)
        val day31 = day8.plusDays(31)
        s = Vows.claim(s, after, day31, 0, id(), "Вехи")
        assertTrue("unbending" in Rules.titles(s))
        assertEquals(1, s.chests - base().chests)
    }

    @Test fun vowLimit() {
        var s = base()
        repeat(Vows.MAX_ACTIVE) { s = Vows.add(s, "v$it", "x$it", "🍬", d0)!! }
        assertNull(Vows.add(s, "v9", "лишний", "🍬", d0))
        s = Vows.archive(s, s.vows.first(), d0)
        assertTrue(Vows.add(s, "v9", "теперь можно", "🍬", d0) != null)
    }

    @Test fun yearReview() {
        var s = base()
        for (k in 0 until 5) s = Rules.completeRitual(s, read, d0.plusDays(k.toLong()), Source.MANUAL, 0, id()).state
        s = Rules.completeRitual(s, read, d0.plusDays(10), Source.MANUAL, 0, id()).state
        val y = Year.review(s, 2026)
        assertEquals(6, y.deeds)
        assertEquals(6, y.activeDays)
        assertEquals(5, y.longestRun)
        assertEquals(Stat.INT, y.topStat)
        assertEquals(6, y.months[11])
        assertEquals(0, Year.review(s, 2025).deeds)
    }

    @Test
    fun skillTreeSpendsPointsAndBoosts() {
        var s = base()
        assertEquals(0, Skills.points(s, Stat.INT))
        assertTrue(Skills.learn(s, "int_learning") == null)
        // pump Mind to level 4: three points
        var day = d0
        while ((Rules.statLevels(s)[Stat.INT]?.level ?: 1) < 4) {
            s = Rules.focus(s, Stat.INT, 120, day, 0, id(), "f").state; day = day.plusDays(1)
        }
        assertEquals(3, Skills.points(s, Stat.INT))
        s = Skills.learn(s, "int_learning")!!
        assertEquals(2, Skills.points(s, Stat.INT))
        s = Skills.learn(s, "int_learning")!!
        assertEquals(0, Skills.points(s, Stat.INT))
        assertEquals(2, Skills.rank(s, "int_learning"))
        assertEquals(10, Skills.xpBonus(s)[Stat.INT])
        assertEquals(10, Home.bonus(s)[Stat.INT])
        assertTrue(Skills.learn(s, "int_logic") == null)
        assertEquals(18, Skills.BRANCHES.size)
        Stat.entries.forEach { assertEquals(3, Skills.of(it).size) }
    }

    @Test
    fun randomEventsAreStableAndClaimable() {
        val s0 = base()
        assertTrue(Events.of(s0, d0) == null, "quiet first days")
        var found = 0
        var day = d0.plusDays(2)
        repeat(200) {
            val a = Events.of(s0, day); val b = Events.of(s0, day)
            assertEquals(a, b)
            if (a != null) found++
            day = day.plusDays(1)
        }
        assertTrue(found in 100..170, "about two days in three: $found")
        // find a day with an event that needs any deed or nothing, and claim it
        var d = d0.plusDays(2)
        while (Events.of(s0, d)?.let { it.cost > 0 || it.stat != null } != false) d = d.plusDays(1)
        val ev = Events.of(s0, d)!!
        var s = s0
        repeat(ev.need) { i -> s = Rules.completeQuest(s, Content.QUESTS[i], d, Source.MANUAL, 0, id(), "q").state }
        val gold = Rules.gold(s); val chests = s.chests
        val done = Events.claim(s, d, 0, id(), "ev")
        assertTrue(done.refused == null)
        assertEquals(gold + ev.gold, Rules.gold(done.state))
        assertTrue(done.state.chests >= chests + ev.chests)
        assertEquals(Refusal.ALREADY_DONE, Events.claim(done.state, d, 0, id(), "ev").refused)
    }

    @Test
    fun travelOpensAfterStoryAndFindsPlaces() {
        var s = base()
        assertTrue(Travel.start(s, 0, 0) == null)
        s = s.copy(granted = s.granted + "chapter6")
        s = Travel.start(s, 0, 1000)!!
        assertEquals(5, s.travel!!.need)
        assertEquals(Refusal.NOT_REACHED, Travel.arrive(s, d0, 1000, id(), "t").first.refused)
        var day = d0
        repeat(5) { s = Rules.completeQuest(s, Content.QUESTS[0], day, Source.MANUAL, 2000, id(), "q").state; day = day.plusDays(1) }
        val (done, place) = Travel.arrive(s, day, 3000, id(), "t")
        assertTrue(place != null && done.refused == null)
        assertEquals(1, Travel.found(done.state, 0))
        assertTrue(done.state.travel == null)
        assertEquals(8, Travel.need(done.state, 0))
    }

    @Test fun newbieWeekGivesClearRewards() {
        var s = base()
        assertEquals(1, Newbie.current(s, d0)!!.day)
        s = Rules.completeRitual(s, read, d0, Source.MANUAL, 0, id()).state
        val g = Rules.gold(s)
        s = Newbie.claim(s, d0, 1, 1L, id(), "Новичок")!!
        assertEquals(g + 50, Rules.gold(s))
        assertNull(Newbie.claim(s, d0, 1, 1L, id(), "Новичок"))
        // day 2 is not open on day 1
        assertNull(Newbie.current(s, d0))
        assertEquals(2, Newbie.current(s, d0.plusDays(1))!!.day)
        assertNull(Newbie.current(s, d0.plusDays(20)))
    }

    @Test fun seasonTrackOpensByXp() {
        val big = Event("x", d0, 1L, ritualId = "r1", title = "x", source = Source.AUTO, xp = mapOf(Stat.INT to 1600), gold = 0)
        val s = base().copy(events = listOf(big))
        assertEquals(2, SeasonTrack.reached(s, d0))
        val a = SeasonTrack.claim(s, d0, 1, 1L, id(), "Сезон")!!
        assertEquals(1, a.chests)
        assertNull(SeasonTrack.claim(a, d0, 1, 1L, id(), "Сезон"))
        assertNull(SeasonTrack.claim(a, d0, 2, 1L, id(), "Сезон"))
    }

    @Test fun chapterSevenWaitsForSpring() {
        val s = base().copy(granted = (1..6).map { "chapter$it" }.toSet())
        assertTrue(!Rules.chapterOpen(7, s, LocalDate.of(2027, 3, 19)))
        assertTrue(Rules.chapterOpen(7, s, LocalDate.of(2027, 3, 20)))
        assertEquals("ch7_tease", Story.next(s.copy(granted = s.granted + Story.SCENES.map { "scene:" + it.code }.filter { it != "scene:ch7_tease" }), LocalDate.of(2027, 1, 5))?.code)
    }

    @Test fun starryEggGivesANewPet() {
        val s = base().copy(rareEggs = 1, pets = listOf(Pet("p1", "dragon", "Д", 0L, 0)))
        val (next, p) = Home.hatchRare(s, 0, "p2", 1L)!!
        assertNotEquals("dragon", p.kind)
        assertEquals(0, next.rareEggs)
        assertEquals("Подросток", Home.stage(next, p).name.ru)
    }

    @Test fun bonusesAreCapped() {
        val xp = Rules.spread(100, listOf(Stat.STR), Source.AUTO, 1.0, HeroClass.WARRIOR, mapOf(Stat.STR to 200))
        assertEquals(180, xp[Stat.STR])
    }

    @Test fun giftsUnderTheTree() {
        val s = base()
        val eve = LocalDate.of(2026, 12, 31)
        assertNull(NewYear.take(s, LocalDate.of(2026, 12, 24), 1, 1L, id(), "Подарок"))
        val g7 = NewYear.GIFTS_LIST.first { it.date == eve }
        val a = NewYear.take(s, eve, g7.n, 1L, id(), "Подарок")!!
        assertTrue(a.items.any { it.base == NewYear.HAT })
        assertNull(NewYear.take(a, eve, g7.n, 1L, id(), "Подарок"))
        // a missed gift can be taken later, but not after the last one
        assertTrue(NewYear.take(a, eve, 1, 1L, id(), "Подарок") != null)
        assertNull(NewYear.take(a, LocalDate.of(2027, 1, 9), 2, 1L, id(), "Подарок"))
        assertTrue(NewYear.decorOn(LocalDate.of(2027, 1, 14)))
        assertTrue(!NewYear.decorOn(LocalDate.of(2027, 1, 15)))
    }
}
