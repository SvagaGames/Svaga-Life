package com.svaga.life.core

/**
 * Conservative merge for two offline-first saves.
 *
 * Only append-only event and purchase records can be combined automatically. All mutable
 * game configuration, reward counters and challenge claims must match exactly. If they do
 * not, callers must preserve both snapshots and ask for recovery rather than guess.
 */
object GameStateMerge {
    fun merge(local: GameState, remote: GameState): GameState? {
        if (local == remote) return local

        // Everything except append-only records and the "seen level" marker must agree.
        if (local.copy(events = remote.events, purchases = remote.purchases, seenLevel = remote.seenLevel) != remote) {
            return null
        }

        val events = mergeById(local.events, remote.events, Event::id) ?: return null
        val purchases = mergeById(local.purchases, remote.purchases, Purchase::id) ?: return null

        // A ritual or daily quest can only be completed once per day. Two devices may have
        // generated different random event IDs for the same action while offline.
        val ritualDays = HashSet<Pair<String, java.time.LocalDate>>()
        val questDays = HashSet<Pair<String, java.time.LocalDate>>()
        val oneTimeRewards = HashSet<RewardSignature>()
        for (event in events) {
            event.ritualId?.let { if (!ritualDays.add(it to event.day)) return null }
            event.questId?.let { if (!questDays.add(it to event.day)) return null }

            // One-time automatic rewards (perfect day, party, chapter, Archive game, boss)
            // may be claimed on both offline devices with different random event IDs.
            // Their grant markers can be identical on both copies, so detect the duplicate
            // by the immutable event payload rather than counting the reward twice.
            if (event.source == Source.AUTO && event.ritualId == null && event.questId == null && event.amount == 0) {
                val signature = RewardSignature(event.day, event.title, event.xp, event.gold, event.crit)
                if (!oneTimeRewards.add(signature)) return null
            }
        }

        val merged = local.copy(
            events = events.sortedWith(compareBy<Event> { it.at }.thenBy { it.id }),
            purchases = purchases.sortedWith(compareBy<Purchase> { it.at }.thenBy { it.id }),
            seenLevel = maxOf(local.seenLevel, remote.seenLevel),
        )

        // A merge must not silently create an unclaimed level-up chest or an overspent balance.
        if (Rules.heroLevel(merged).level > merged.chestLevel) return null
        if (Rules.gold(merged) < 0) return null

        return merged
    }

    private data class RewardSignature(
        val day: java.time.LocalDate,
        val title: String,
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
