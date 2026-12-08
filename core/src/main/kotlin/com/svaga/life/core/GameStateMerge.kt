package com.svaga.life.core

import java.time.LocalDate

/**
 * Conservative merge for two offline-first saves.
 *
 * Append-only event and purchase records can be combined, and daily step totals use the
 * same max-per-day rule as Health Connect. All reward-bearing mutable state must still
 * agree exactly: challenge participation/claims, chests, inventory and hero progression
 * are never inferred from two snapshots without a common base revision.
 */
object GameStateMerge {
    fun merge(local: GameState, remote: GameState): GameState? {
        if (local == remote) return local

        // Daily step totals are monotonic: each device already stores the maximum observed
        // value for a date, so max(local, remote) avoids double-counting the same day.
        // Challenge membership and all reward-bearing state remain strict-equality fields.
        if (local.dailySteps.values.any { it < 0 } || remote.dailySteps.values.any { it < 0 }) return null
        if (local.copy(
                events = remote.events,
                purchases = remote.purchases,
                seenLevel = remote.seenLevel,
                dailySteps = remote.dailySteps,
            ) != remote
        ) return null

        val events = mergeById(local.events, remote.events, Event::id) ?: return null
        val purchases = mergeById(local.purchases, remote.purchases, Purchase::id) ?: return null

        // A ritual or daily quest can only be completed once per day. Two devices may have
        // generated different random event IDs for the same action while offline.
        val ritualDays = HashSet<Pair<String, LocalDate>>()
        val questDays = HashSet<Pair<String, LocalDate>>()
        val oneTimeRewards = HashSet<RewardSignature>()
        for (event in events) {
            event.ritualId?.let { if (!ritualDays.add(it to event.day)) return null }
            event.questId?.let { if (!questDays.add(it to event.day)) return null }

            // One-time automatic rewards (perfect day, party, chapter, Archive game, boss)
            // may be claimed on both offline devices with different random event IDs.
            // Their grant markers can be identical on both copies, so detect the duplicate
            // by the immutable event payload rather than counting the reward twice.
            if (event.source == Source.AUTO && event.ritualId == null && event.questId == null && event.amount == 0) {
                val signature = RewardSignature(event.xp, event.gold, event.crit)
                if (!oneTimeRewards.add(signature)) return null
            }
        }

        val allStepDays = local.dailySteps.keys + remote.dailySteps.keys
        val dailySteps = allStepDays.associateWith { day ->
            maxOf(local.dailySteps[day] ?: 0, remote.dailySteps[day] ?: 0)
        }

        val merged = local.copy(
            events = events.sortedWith(compareBy<Event> { it.at }.thenBy { it.id }),
            purchases = purchases.sortedWith(compareBy<Purchase> { it.at }.thenBy { it.id }),
            seenLevel = maxOf(local.seenLevel, remote.seenLevel),
            dailySteps = dailySteps,
        )

        // A merge must not silently create an unclaimed level-up chest or an overspent balance.
        if (Rules.heroLevel(merged).level > merged.chestLevel) return null
        if (Rules.gold(merged) < 0) return null

        return merged
    }

    private data class RewardSignature(
        val xp: Map<Stat, Int>,
        val gold: Int,
        val crit: Boolean,
    )

    private fun <T> mergeById(
        local: List<T>,
        remote: List<T>,
        id: (T) -> String,
    ): List<T>? {
        val result = LinkedHashMap<String, T>()
        for (item in local + remote) {
            val key = id(item)
            val previous = result[key]
            if (previous != null && previous != item) return null
            result[key] = item
        }
        return result.values.toList()
    }
}
