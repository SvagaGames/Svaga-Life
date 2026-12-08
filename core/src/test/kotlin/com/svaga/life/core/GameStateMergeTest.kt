package com.svaga.life.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameStateMergeTest {
    private val day = LocalDate.of(2026, 12, 8)
    private val hero = Hero("Hero", createdDay = day)

    private fun event(id: String, ritual: String? = null, quest: String? = null, xp: Int = 10, gold: Int = 1) =
        Event(id, day, id.hashCode().toLong(), ritualId = ritual, questId = quest, title = id,
            source = Source.PHOTO, xp = if (xp == 0) emptyMap() else mapOf(Stat.INT to xp), gold = gold)

    private fun base() = GameState(hero = hero)

    @Test fun mergesIndependentAppendOnlyEventsAndPurchases() {
        val local = base().copy(
            events = listOf(event("local")),
            purchases = listOf(Purchase("buy-local", "r1", "Reward 1", 1, 10)),
            seenLevel = 2,
        )
        val remote = base().copy(
            events = listOf(event("remote")),
            purchases = listOf(Purchase("buy-remote", "r2", "Reward 2", 1, 20)),
            seenLevel = 3,
        )

        val merged = GameStateMerge.merge(local, remote)!!

        assertEquals(setOf("local", "remote"), merged.events.map { it.id }.toSet())
        assertEquals(setOf("buy-local", "buy-remote"), merged.purchases.map { it.id }.toSet())
        assertEquals(3, merged.seenLevel)
    }

    @Test fun identicalRecordsAreDeduplicated() {
        val same = event("same")
        val merged = GameStateMerge.merge(base().copy(events = listOf(same)), base().copy(events = listOf(same)))!!
        assertEquals(listOf(same), merged.events)
    }

    @Test fun sameEventIdWithDifferentPayloadIsAConflict() {
        val local = event("same", xp = 10)
        val remote = event("same", xp = 20)
        assertNull(GameStateMerge.merge(base().copy(events = listOf(local)), base().copy(events = listOf(remote))))
    }

    @Test fun duplicateRitualCompletionIsAConflictEvenWithDifferentIds() {
        val local = event("local", ritual = "read")
        val remote = event("remote", ritual = "read")
        assertNull(GameStateMerge.merge(base().copy(events = listOf(local)), base().copy(events = listOf(remote))))
    }

    @Test fun duplicateQuestCompletionIsAConflictEvenWithDifferentIds() {
        val local = event("local", quest = "daily")
        val remote = event("remote", quest = "daily")
        assertNull(GameStateMerge.merge(base().copy(events = listOf(local)), base().copy(events = listOf(remote))))
    }

    @Test fun duplicatePerfectDayRewardIsAConflict() {
        val local = Event("local", day, 1, title = "Идеальный день", source = Source.AUTO,
            xp = emptyMap(), gold = Rules.PERFECT_GOLD)
        val remote = Event("remote", day, 2, title = "Perfect day", source = Source.AUTO,
            xp = emptyMap(), gold = Rules.PERFECT_GOLD)
        assertNull(GameStateMerge.merge(base().copy(events = listOf(local)), base().copy(events = listOf(remote))))
    }

    @Test fun distinctAutomaticRewardsWithIdenticalPayloadAreNotMistakenForDuplicates() {
        val local = Event("party-a", day, 1, title = "Party A", source = Source.AUTO,
            xp = emptyMap(), gold = Rules.PARTY_GOLD)
        val remote = Event("party-b", day.plusDays(1), 2, title = "Party B", source = Source.AUTO,
            xp = emptyMap(), gold = Rules.PARTY_GOLD)
        val grants = setOf("party:a", "party:b")
        val merged = GameStateMerge.merge(
            base().copy(events = listOf(local), granted = grants),
            base().copy(events = listOf(remote), granted = grants),
        )
        assertEquals(setOf("party-a", "party-b"), merged?.events?.map { it.id }?.toSet())
    }

    @Test fun mutableGameStateDifferencesAreNotGuessed() {
        val local = base().copy(chests = 1)
        val remote = base().copy(chests = 2)
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun dailyStepsMergeByMaximumPerDayWithoutDoubleCounting() {
        val yesterday = day.minusDays(1)
        val local = base().copy(dailySteps = mapOf(day to 12_000, yesterday to 8_000))
        val remote = base().copy(dailySteps = mapOf(day to 15_000, yesterday to 6_000))

        val merged = GameStateMerge.merge(local, remote)!!

        assertEquals(mapOf(day to 15_000, yesterday to 8_000), merged.dailySteps)
    }

    @Test fun independentDailyStepDatesAreCombined() {
        val yesterday = day.minusDays(1)
        val local = base().copy(dailySteps = mapOf(day to 12_000))
        val remote = base().copy(dailySteps = mapOf(yesterday to 8_000))

        val merged = GameStateMerge.merge(local, remote)!!

        assertEquals(mapOf(day to 12_000, yesterday to 8_000), merged.dailySteps)
    }

    @Test fun challengeMembershipDifferencesAreNotGuessed() {
        val local = base().copy(joinedChallenges = setOf("2026_12_december"))
        val remote = base()
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun challengeClaimsAndRewardCountersMustStillMatch() {
        val local = base().copy(claimedChallenges = setOf("2026_12_december"), chests = 1)
        val remote = base().copy(chests = 1)
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun negativeStepTotalsAreRejected() {
        val local = base().copy(dailySteps = mapOf(day to -1))
        val remote = base()
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun heroDifferencesAreNotGuessed() {
        val local = base()
        val remote = base().copy(hero = hero.copy(name = "Other"))
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun mergeThatWouldCreateUnclaimedLevelChestIsRejected() {
        val local = base().copy(events = listOf(event("a", xp = 60)))
        val remote = base().copy(events = listOf(event("b", xp = 60)))
        assertNull(GameStateMerge.merge(local, remote))
    }

    @Test fun mergeThatWouldOverspendGoldIsRejected() {
        val local = base().copy(purchases = listOf(Purchase("a", "r1", "A", 5, 1)))
        val remote = base().copy(purchases = listOf(Purchase("b", "r2", "B", 5, 2)))
        assertNull(GameStateMerge.merge(local, remote))
    }
}
