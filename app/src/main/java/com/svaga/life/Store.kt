package com.svaga.life

import android.content.Context
import com.svaga.life.core.Boss
import com.svaga.life.core.Check
import com.svaga.life.core.Item
import com.svaga.life.core.Pet
import com.svaga.life.core.Rarity
import com.svaga.life.core.Rules
import com.svaga.life.core.Slot
import com.svaga.life.core.Vow
import com.svaga.life.core.Event
import com.svaga.life.core.GameState
import com.svaga.life.core.Hero
import com.svaga.life.core.HeroClass
import com.svaga.life.core.Purchase
import com.svaga.life.core.Reward
import com.svaga.life.core.Ritual
import com.svaga.life.core.Source
import com.svaga.life.core.Stat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class ConflictSnapshot(
    val fileName: String,
    val createdAt: Long,
    val serverRev: Int,
    val local: GameState,
    val cloud: GameState?,
)

/** The whole game lives in one JSON file on the phone (works offline and syncs with Svaga ID). */
class Store(ctx: Context) {
    private val file = File(ctx.filesDir, "life.json")

    fun load(): GameState = try {
        if (file.exists()) decode(JSONObject(file.readText())) else GameState()
    } catch (e: Exception) {
        // a broken file must not lock the player out: keep a copy and start clean
        file.copyTo(File(file.parentFile, "life.broken.json"), overwrite = true)
        GameState()
    }

    fun save(s: GameState) {
        val tmp = File(file.parentFile, "life.json.tmp")
        tmp.writeText(encode(s).toString())
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw IllegalStateException("Could not replace active save")
        }
    }

    /**
     * Keeps both sides of an unresolved sync conflict outside the active save.
     * These snapshots are recovery material only; they never change life.json or the cloud.
     */
    fun saveConflictSnapshot(local: GameState, server: JSONObject?) {
        val dir = file.parentFile ?: return
        val cloudState = server?.optJSONObject("state")
        val snapshot = JSONObject()
            .put("version", 1)
            .put("createdAt", System.currentTimeMillis())
            .put("serverRev", server?.optInt("rev") ?: 0)
            .put("local", encode(local))
            .put("cloud", cloudState)
        var stamp = System.currentTimeMillis()
        var target = File(dir, "life-conflict-$stamp.json")
        while (target.exists()) {
            stamp += 1
            target = File(dir, "life-conflict-$stamp.json")
        }
        val tmp = File(dir, "life-conflict-$stamp.json.tmp")
        tmp.writeText(snapshot.toString())
        if (!tmp.renameTo(target)) {
            tmp.delete()
            throw IllegalStateException("Could not preserve conflict snapshot")
        }
        // Retain the five newest conflict pairs; never touch the active save.
        dir.listFiles { f -> f.name.startsWith("life-conflict-") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)?.forEach { it.delete() }
    }

    /** Lists readable recovery snapshots, newest first. Invalid files are ignored, never deleted. */
    fun conflictSnapshots(): List<ConflictSnapshot> {
        val dir = file.parentFile ?: return emptyList()
        return dir.listFiles { f -> f.name.matches(Regex("life-conflict-\\d+\\.json")) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .mapNotNull { snapshotFile ->
                runCatching {
                    val json = JSONObject(snapshotFile.readText())
                    val localJson = json.optJSONObject("local") ?: return@runCatching null
                    val cloudJson = json.optJSONObject("cloud")
                    ConflictSnapshot(
                        fileName = snapshotFile.name,
                        createdAt = json.optLong("createdAt", snapshotFile.lastModified()),
                        serverRev = json.optInt("serverRev"),
                        local = decode(localJson),
                        cloud = cloudJson?.let(::decode),
                    )
                }.getOrNull()
            }
    }

    /**
     * Restores only the local side of a selected snapshot. The caller must first preserve
     * the current active save and obtain explicit player confirmation.
     */
    fun restoreConflictLocal(fileName: String, current: GameState): GameState {
        require(fileName.matches(Regex("life-conflict-\\d+\\.json"))) { "Invalid conflict snapshot" }
        // Read the selected data before adding the current-save backup: retention may prune
        // an older snapshot, but must never invalidate the user's explicit selection.
        val selected = conflictSnapshots().firstOrNull { it.fileName == fileName }
            ?: throw IllegalArgumentException("Conflict snapshot is unavailable")
        saveConflictSnapshot(current, null)
        save(selected.local)
        return selected.local
    }

    fun reset() {
        file.delete()
    }

    /** When the save file last changed (the widget may tick a ritual while the app sleeps). */
    fun modified(): Long = file.lastModified()

    companion object {
        /** The app and the widget write the same file; one writer at a time. */
        val lock = Any()

        private fun stats(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { Stat.of(a!!.getString(it)) }

        fun encode(s: GameState): JSONObject = JSONObject().apply {
            put("v", 1)
            s.hero?.let { h ->
                put("hero", JSONObject().put("name", h.name).put("race", h.race).put("color", h.color)
                    .put("class", h.heroClass?.code).put("classSeason", h.classChangedSeason).put("created", h.createdDay.toString()))
            }
            put("rituals", JSONArray(s.rituals.map { r ->
                JSONObject().put("id", r.id).put("title", r.title).put("emoji", r.emoji).put("stats", JSONArray(r.stats.map { it.code }))
                    .put("xp", r.xp).put("check", r.check.code).put("target", r.target).put("created", r.createdDay.toString()).put("archived", r.archived)
            }))
            put("events", JSONArray(s.events.map { e ->
                JSONObject().put("id", e.id).put("day", e.day.toString()).put("at", e.at).put("ritual", e.ritualId).put("quest", e.questId)
                    .put("title", e.title).put("source", e.source.code).put("gold", e.gold).put("amount", e.amount).put("crit", e.crit)
                    .put("xp", JSONObject().apply { e.xp.forEach { (k, v) -> put(k.code, v) } })
            }))
            put("rewards", JSONArray(s.rewards.map { JSONObject().put("id", it.id).put("title", it.title).put("emoji", it.emoji).put("cost", it.cost) }))
            put("purchases", JSONArray(s.purchases.map {
                JSONObject().put("id", it.id).put("reward", it.rewardId).put("title", it.title).put("cost", it.cost).put("at", it.at)
            }))
            put("swaps", JSONObject().apply { s.swaps.forEach { (d, n) -> put(d.toString(), n) } })
            put("seenLevel", s.seenLevel)
            put("granted", JSONArray(s.granted.toList()))
            put("bosses", JSONArray(s.bosses.map { b ->
                JSONObject().put("id", b.id).put("title", b.title).put("emoji", b.emoji).put("stat", b.stat?.code).put("hp", b.hp)
                    .put("createdAt", b.createdAt).put("deadline", b.deadline?.toString()).put("defeatedAt", b.defeatedAt)
            }))
            put("items", JSONArray(s.items.map { i ->
                JSONObject().put("id", i.id).put("slot", i.slot.code).put("rarity", i.rarity.code).put("stat", i.stat.code).put("base", i.base)
            }))
            put("equipped", JSONObject().apply { s.equipped.forEach { (k, v) -> put(k.code, v) } })
            put("chests", s.chests)
            put("chestLevel", s.chestLevel)
            put("pets", JSONArray(s.pets.map { p ->
                JSONObject().put("id", p.id).put("kind", p.kind).put("name", p.name).put("at", p.adoptedAt).put("deeds", p.deedsAtAdoption).put("bonus", p.bonusDeeds)
            }))
            put("activePet", s.activePet)
            put("eggs", s.eggs)
            put("homeLevel", s.homeLevel)
            put("furniture", JSONArray(s.furniture))
            put("vows", JSONArray(s.vows.map { v ->
                JSONObject().put("id", v.id).put("title", v.title).put("emoji", v.emoji).put("start", v.startedDay.toString())
                    .put("best", v.bestDays).put("slips", v.slips).put("archived", v.archived)
            }))
            put("skills", JSONObject().apply { s.skills.forEach { (k, v) -> put(k, v) } })
            put("dailySteps", JSONObject().apply { s.dailySteps.forEach { (d, n) -> put(d.toString(), n) } })
            put("joinedChallenges", JSONArray(s.joinedChallenges.toList()))
            put("claimedChallenges", JSONArray(s.claimedChallenges.toList()))
            s.travel?.let { t -> put("travel", JSONObject().put("land", t.land).put("at", t.startedAt).put("need", t.need)) }
        }

        fun decode(o: JSONObject): GameState {
            val h = o.optJSONObject("hero")?.let {
                Hero(
                    it.getString("name"), it.optString("race", "fox"), it.optInt("color"),
                    HeroClass.of(it.optString("class").ifBlank { null }), it.optString("classSeason").ifBlank { null },
                    LocalDate.parse(it.getString("created")),
                )
            }
            fun arr(k: String) = o.optJSONArray(k) ?: JSONArray()
            fun <T> JSONArray.list(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }
            return GameState(
                hero = h,
                rituals = arr("rituals").list { r ->
                    Ritual(
                        r.getString("id"), r.getString("title"), r.optString("emoji"), stats(r.optJSONArray("stats")), r.optInt("xp", 20),
                        Check.of(r.optString("check")), r.optInt("target"), LocalDate.parse(r.getString("created")), r.optBoolean("archived"),
                    )
                },
                events = arr("events").list { e ->
                    val xo = e.optJSONObject("xp") ?: JSONObject()
                    Event(
                        e.getString("id"), LocalDate.parse(e.getString("day")), e.optLong("at"),
                        e.optString("ritual").ifBlank { null }?.takeIf { it != "null" }, e.optString("quest").ifBlank { null }?.takeIf { it != "null" },
                        e.optString("title"), Source.of(e.optString("source")),
                        xo.keys().asSequence().mapNotNull { k -> Stat.of(k)?.let { it to xo.getInt(k) } }.toMap(),
                        e.optInt("gold"), e.optInt("amount"), e.optBoolean("crit"),
                    )
                },
                rewards = arr("rewards").list { Reward(it.getString("id"), it.getString("title"), it.optString("emoji"), it.getInt("cost")) },
                purchases = arr("purchases").list { Purchase(it.getString("id"), it.optString("reward"), it.optString("title"), it.getInt("cost"), it.optLong("at")) },
                swaps = (o.optJSONObject("swaps") ?: JSONObject()).let { sw -> sw.keys().asSequence().associate { LocalDate.parse(it) to sw.getInt(it) } },
                seenLevel = o.optInt("seenLevel", 1),
                granted = arr("granted").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
                bosses = arr("bosses").list { b ->
                    Boss(
                        b.getString("id"), b.getString("title"), b.optString("emoji"), Stat.of(b.optString("stat")), b.getInt("hp"), b.optLong("createdAt"),
                        b.optString("deadline").takeIf { it.length == 10 }?.let { LocalDate.parse(it) },
                        if (b.has("defeatedAt") && !b.isNull("defeatedAt")) b.getLong("defeatedAt") else null,
                    )
                },
                items = arr("items").list { i ->
                    Item(i.getString("id"), Slot.of(i.optString("slot")) ?: Slot.HEAD, Rarity.of(i.optString("rarity")), Stat.of(i.optString("stat")) ?: Stat.STR, i.optInt("base"))
                },
                equipped = (o.optJSONObject("equipped") ?: JSONObject()).let { e -> e.keys().asSequence().mapNotNull { k -> Slot.of(k)?.let { it to e.getString(k) } }.toMap() },
                chests = o.optInt("chests"),
                pets = arr("pets").list { p ->
                    Pet(p.getString("id"), p.optString("kind", "cat"), p.optString("name"), p.optLong("at"), p.optInt("deeds"), p.optInt("bonus"))
                },
                activePet = o.optString("activePet").ifBlank { null }?.takeIf { it != "null" },
                eggs = o.optInt("eggs"),
                homeLevel = o.optInt("homeLevel"),
                furniture = arr("furniture").let { a -> (0 until a.length()).map { a.getString(it) } },
                vows = arr("vows").list { v ->
                    Vow(v.getString("id"), v.optString("title"), v.optString("emoji", "🛡️"), LocalDate.parse(v.getString("start")),
                        v.optInt("best"), v.optInt("slips"), v.optBoolean("archived"))
                },
                skills = (o.optJSONObject("skills") ?: JSONObject()).let { k -> k.keys().asSequence().associateWith { k.getInt(it) } },
                travel = o.optJSONObject("travel")?.let { com.svaga.life.core.Expedition(it.optInt("land"), it.optLong("at"), it.optInt("need", 5)) },
                  dailySteps = (o.optJSONObject("dailySteps") ?: JSONObject()).let { ds -> ds.keys().asSequence().associate { LocalDate.parse(it) to ds.getInt(it) } },
                joinedChallenges = arr("joinedChallenges").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
                claimedChallenges = arr("claimedChallenges").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
            ).let { st ->
                // saves from 0.1 have no chest counter: start it at the current level, so old levels don't pour out chests
                st.copy(chestLevel = if (o.has("chestLevel")) o.getInt("chestLevel") else Rules.heroLevel(st).level)
            }
        }
    }
}
