package com.svaga.life

import android.content.Context
import com.svaga.life.core.GameState
import com.svaga.life.core.Rules
import com.svaga.life.core.Stat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The same server and the same accounts as Svaga Archive (Svaga ID). */
const val SVAGA_API = "https://45-151-106-142.sslip.io:8443"

data class PartyMember(val id: String, val displayName: String, val heroName: String?, val race: String?, val level: Int, val damage: Int)
data class Party(
    val id: String, val title: String, val emoji: String, val hp: Int, val damage: Int, val status: String,
    val isOwner: Boolean, val deadline: String, val members: List<PartyMember>,
)

class ApiError(val status: Int, val code: String, val body: JSONObject?) : Exception(code)

data class Friend(
    val id: String, val displayName: String, val heroName: String, val level: Int, val heroClass: String?, val race: String?, val streak: Int,
    val color: Int = 0, val title: String? = null, val stats: Map<Stat, Int> = emptyMap(), val petEmoji: String? = null, val petName: String? = null,
    val titles: List<String> = emptyList(), val bosses: Int = 0, val chapters: Int = 0, val places: Int = 0, val ranks: Int = 0, val deeds: Int = 0,
    val home: Int = 0,
)

/**
 * Svaga ID login and the hero's cloud copy. The phone stays the main copy: the game works offline,
 * and each change is sent a few seconds later. Safe append-only changes can be merged;
 * conflicting mutable state is preserved on both sides until it can be reviewed.
 */
class Sync(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("svaga_id", Context.MODE_PRIVATE)

    val signedIn: Boolean get() = prefs.getString("refresh", null) != null
    val email: String? get() = prefs.getString("email", null)
    val displayName: String? get() = prefs.getString("name", null)
    var rev: Int
        get() = prefs.getInt("rev", 0)
        private set(v) { prefs.edit().putInt("rev", v).apply() }
    var lastSync: Long
        get() = prefs.getLong("last", 0)
        private set(v) { prefs.edit().putLong("last", v).apply() }

    // ------------------------------------------------------------ http

    private fun call(method: String, path: String, body: JSONObject? = null, auth: Boolean = true, retried: Boolean = false): JSONObject {
        val c = URL(SVAGA_API + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("accept", "application/json")
        c.setRequestProperty("X-Client", "svaga-life/${BuildConfig.VERSION_NAME}")
        if (auth) prefs.getString("access", null)?.let { c.setRequestProperty("authorization", "Bearer $it") }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val status = c.responseCode
        val text = (if (status < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (status == 401 && auth && !retried && refresh()) return call(method, path, body, true, true)
        if (status >= 400) throw ApiError(status, json?.optString("error") ?: "http_$status", json)
        return json ?: JSONObject()
    }

    /** A bug report or an idea to the creator; works without an account too. */
    fun feedback(kind: String, text: String, log: String?) {
        val b = JSONObject().put("kind", kind).put("text", text).put("version", BuildConfig.VERSION_NAME)
            .put("device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}".take(80))
        if (!log.isNullOrBlank()) b.put("log", log)
        call("POST", "/v1/feedback", b, auth = signedIn)
    }

    private fun refresh(): Boolean {
        val r = prefs.getString("refresh", null) ?: return false
        return try {
            keepTokens(call("POST", "/v1/auth/refresh", JSONObject().put("refreshToken", r), auth = false))
            true
        } catch (e: ApiError) {
            if (e.status == 401 || e.status == 403) signOut()
            false
        }
    }

    private fun keepTokens(o: JSONObject) {
        prefs.edit().putString("access", o.getString("accessToken")).putString("refresh", o.getString("refreshToken")).apply()
    }

    // ------------------------------------------------------------ account

    fun signIn(email: String, password: String) {
        val o = call("POST", "/v1/auth/login", JSONObject().put("email", email.trim()).put("password", password), auth = false)
        keepTokens(o)
        val u = o.optJSONObject("user")
        prefs.edit().putString("email", u?.optString("email") ?: email.trim())
            .putString("name", u?.optString("displayName")?.takeIf { it.isNotBlank() && it != "null" }).putInt("rev", 0).apply()
    }

    private fun keepUser(o: JSONObject, fallbackEmail: String? = null) {
        keepTokens(o)
        val u = o.optJSONObject("user")
        prefs.edit().putString("email", u?.optString("email")?.takeIf { it.isNotBlank() && it != "null" } ?: fallbackEmail)
            .putString("name", u?.optString("displayName")?.takeIf { it.isNotBlank() && it != "null" }).putInt("rev", 0).apply()
    }

    /** A new Svaga ID account (the same as in Svaga Archive). */
    fun register(email: String, password: String, name: String) {
        val b = JSONObject().put("email", email.trim()).put("password", password)
        if (name.isNotBlank()) b.put("displayName", name.trim())
        keepUser(call("POST", "/v1/auth/register", b, auth = false), email.trim())
    }

    // Google, VK and Telegram: Life asks for a one-time code, the browser or the Telegram bot confirms it, Life polls.
    data class DeviceCode(val code: String, val poll: String, val interval: Int, val expiresIn: Int)

    fun deviceStart(): DeviceCode {
        val o = call("POST", "/v1/auth/device/start", JSONObject().put("name", "Svaga Life"), auth = false)
        return DeviceCode(o.getString("code"), o.getString("pollToken"), o.optInt("interval", 3), o.optInt("expiresIn", 600))
    }

    /** "pending", "expired" or "ok" (then the account is saved). */
    fun devicePoll(poll: String): String {
        val o = call("POST", "/v1/auth/device/poll", JSONObject().put("pollToken", poll), auth = false)
        val st = o.optString("status", "pending")
        if (st == "ok") keepUser(o)
        return st
    }

    fun oauthUrl(provider: String, code: String) = "$SVAGA_API/v1/auth/oauth/$provider/start?device=${code.replace("-", "")}"

    /** Sign-in services on the server: enabled ones and the ones not connected yet (Yandex). */
    fun providers(): Pair<List<String>, List<String>> {
        val o = call("GET", "/v1/auth/providers", auth = false)
        fun list(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
        return list("providers") to list("paused")
    }

    fun telegramBot(): String? {
        val o = call("GET", "/v1/telegram/info", auth = false)
        return if (o.optBoolean("enabled")) o.optString("bot").takeIf { it.isNotBlank() && it != "null" } else null
    }

    data class Identity(val provider: String, val name: String?)

    /** Linked Google / VK / Telegram and whether the account has a password. */
    fun identities(): Pair<Boolean, List<Identity>> {
        val o = call("GET", "/v1/me/identities")
        val a = o.optJSONArray("items")
        val items = List(a?.length() ?: 0) {
            val x = a!!.getJSONObject(it)
            Identity(x.optString("provider"), (x.optString("name").takeIf { n -> n.isNotBlank() && n != "null" } ?: x.optString("email").takeIf { e -> e.isNotBlank() && e != "null" }))
        }
        return o.optBoolean("hasPassword", true) to items
    }

    fun linkUrl(provider: String): String =
        if (provider == "telegram") call("POST", "/v1/telegram/link-start", JSONObject()).getString("url")
        else call("POST", "/v1/me/identities/$provider/start", JSONObject().put("ret", "page")).getString("url")

    fun unlink(provider: String) { call("DELETE", "/v1/me/identities/$provider") }

    fun signOut() {
        prefs.edit().clear().apply()
    }

    // ------------------------------------------------------------ hero

    private fun summary(s: GameState): JSONObject {
        val h = s.hero
        val titles = Rules.titles(s)
        return JSONObject().put("name", h?.name).put("race", h?.race).put("heroClass", h?.heroClass?.code)
            .put("level", Rules.heroLevel(s).level).put("xp", Rules.heroXp(s)).put("title", titles.lastOrNull())
            .put("bosses", s.bosses.count { it.defeatedAt != null })
            .put("streak", s.rituals.filter { !it.archived }.maxOfOrNull { Rules.streakInfo(s, it, java.time.LocalDate.now()).streak } ?: 0)
            .put("color", h?.color ?: 0)
            .put("stats", JSONObject().apply { Rules.statLevels(s).forEach { (k, v) -> put(k.code, v.level) } })
            .put("pet", com.svaga.life.core.Home.active(s)?.let { p -> JSONObject().put("emoji", com.svaga.life.core.Home.kind(p.kind).emoji).put("name", p.name) })
            .put("titles", org.json.JSONArray(titles))
            .put("chapters", (1..Rules.CHAPTERS).count { "chapter$it" in s.granted })
            .put("places", com.svaga.life.core.Travel.foundTotal(s))
            .put("ranks", com.svaga.life.core.Skills.totalRanks(s))
            .put("deeds", com.svaga.life.core.Home.deeds(s))
            .put("home", s.homeLevel)
            .put("season", Rules.seasonOf(java.time.LocalDate.now()).key)
            .put("seasonXp", Rules.seasonXp(s, java.time.LocalDate.now()))
    }

    data class SeasonRow(val id: String, val displayName: String, val heroName: String, val race: String?, val color: Int, val level: Int, val xp: Int, val me: Boolean)

    /** The season leaderboard: me and my friends who play Life, by experience earned this season. */
    fun seasonBoard(): List<SeasonRow> {
        val a = call("GET", "/v1/life/season").optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { f ->
            fun str(k: String) = f.optString(k).takeIf { it.isNotBlank() && it != "null" }
            SeasonRow(f.getString("id"), str("displayName") ?: "?", str("name") ?: str("displayName") ?: "?", str("race"), f.optInt("color"),
                f.optInt("level", 1), f.optInt("seasonXp"), f.optBoolean("me"))
        }
    }

    private fun push(s: GameState, base: Int): Int {
        // Always use revision checks. A client must never bypass a newer cloud save.
        val o = call("PUT", "/v1/life/state", JSONObject().put("state", Store.encode(s)).put("baseRev", base).put("summary", summary(s)).put("force", false))
        rev = o.getInt("rev")
        lastSync = System.currentTimeMillis()
        return rev
    }

    /**
     * Brings the phone and cloud together. Returns a cloud/merged snapshot when the UI must
     * adopt it, or null when the current local state is already the accepted copy.
     */
    fun syncNow(
        local: GameState,
        persistMerged: (GameState) -> GameState,
        onConflict: (GameState, JSONObject?) -> Unit = { _, _ -> },
    ): GameState? {
        if (!signedIn) return null
        if (local == GameState()) return pullOnly(persistMerged)
        // Never upload a populated save without a hero over an existing cloud hero.
        if (local.hero == null) {
            onConflict(local, null)
            throw ApiError(409, "sync_conflict", null)
        }
        return try {
            push(local, rev)
            null
        } catch (e: ApiError) {
            if (e.status != 409) throw e
            resolve(local, e.body?.optJSONObject("server") ?: e.body, persistMerged, onConflict)
        }
    }

    private fun pullOnly(persistMerged: (GameState) -> GameState): GameState? {
        val o = call("GET", "/v1/life/state")
        val st = o.optJSONObject("state") ?: return null
        val remote = runCatching { Store.decode(st) }.getOrNull()
            ?: throw ApiError(409, "sync_conflict", o)
        val durable = persistMerged(remote)
        rev = o.optInt("rev")
        lastSync = System.currentTimeMillis()
        return durable
    }

    private fun resolve(
        local: GameState,
        server: JSONObject?,
        persistMerged: (GameState) -> GameState,
        onConflict: (GameState, JSONObject?) -> Unit,
        retryDepth: Int = 0,
    ): GameState? {
        fun conflict(snapshot: JSONObject? = server): Nothing {
            onConflict(local, snapshot)
            throw ApiError(409, "sync_conflict", snapshot)
        }
        val hasState = server?.has("state") == true && !server.isNull("state")
        val st = server?.optJSONObject("state")
        val remote = st?.let { runCatching { Store.decode(it) }.getOrNull() }
        val serverRev = server?.optInt("rev") ?: 0

        // A genuinely empty cloud slot can be initialized without bypassing revision checks.
        if (!hasState && server != null) {
            if (local == GameState()) return null
            if (local.hero == null) conflict()
            val durable = persistMerged(local)
            try {
                push(durable, serverRev)
            } catch (e: ApiError) {
                if (e.status != 409) throw e
                if (retryDepth >= 2) conflict(e.body?.optJSONObject("server") ?: e.body)
                return resolve(
                    durable,
                    e.body?.optJSONObject("server") ?: e.body,
                    persistMerged,
                    onConflict,
                    retryDepth + 1,
                )
            }
            return if (durable != local) durable else null
        }
        if (remote == null) conflict()

        if (local == remote) {
            rev = serverRev
            lastSync = System.currentTimeMillis()
            return null
        }

        // Reconcile the cloud snapshot with the newest in-memory save. This also protects a
        // newly-created local hero if the player starts playing while sign-in is in flight.
        val merged = if (local == GameState()) remote else
            com.svaga.life.core.GameStateMerge.merge(local, remote)
                ?: conflict()

        // Persist even when the original snapshot already matched the cloud: the player may
        // have made additional local changes while the request was in flight.
        val durable = persistMerged(merged)
        if (durable == remote) {
            rev = serverRev
            lastSync = System.currentTimeMillis()
            return remote
        }

        // Use the observed server revision (compare-and-swap); never force-overwrite a newer copy.
        try {
            push(durable, serverRev)
        } catch (e: ApiError) {
            if (e.status != 409) throw e
            if (retryDepth >= 2) conflict(e.body?.optJSONObject("server") ?: e.body)
            return resolve(
                durable,
                e.body?.optJSONObject("server") ?: e.body,
                persistMerged,
                onConflict,
                retryDepth + 1,
            )
        }
        return if (durable != local) durable else null
    }

    /** First sign-in: adopt an empty cloud save, merge safe additions, or preserve a conflict. */
    fun afterSignIn(
        local: GameState,
        persistMerged: (GameState) -> GameState,
        onConflict: (GameState, JSONObject?) -> Unit = { _, _ -> },
    ): GameState? {
        val o = call("GET", "/v1/life/state")
        return resolve(local, o, persistMerged, onConflict)
    }

    /** Games completed in Svaga Archive (from 3 December 2026): id and name. */
    fun archiveGames(): List<Pair<Int, String>> {
        val a = call("GET", "/v1/life/archive-games").optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { it.optInt("id") to it.optString("name") }.filter { it.first > 0 }
    }

    fun deleteCloud() {
        call("DELETE", "/v1/life/state")
        rev = 0
    }

    private fun friend(f: JSONObject): Friend {
        fun s(k: String) = f.optString(k).takeIf { it.isNotBlank() && it != "null" }
        val st = f.optJSONObject("stats") ?: JSONObject()
        val pet = f.optJSONObject("pet")
        val t = f.optJSONArray("titles")
        return Friend(
            f.getString("id"), s("displayName") ?: "?", s("name") ?: s("displayName") ?: "?", f.optInt("level", 1),
            s("heroClass"), s("race"), f.optInt("streak"), f.optInt("color"), s("title"),
            st.keys().asSequence().mapNotNull { k -> Stat.of(k)?.let { it to st.optInt(k, 1) } }.toMap(),
            pet?.optString("emoji")?.takeIf { it.isNotBlank() }, pet?.optString("name")?.takeIf { it.isNotBlank() && it != "null" },
            if (t == null) emptyList() else (0 until t.length()).map { t.getString(it) },
            f.optInt("bosses"), f.optInt("chapters"), f.optInt("places"), f.optInt("ranks"), f.optInt("deeds"), f.optInt("home"),
        )
    }

    fun friends(): List<Friend> {
        val a = call("GET", "/v1/life/friends").optJSONArray("friends") ?: return emptyList()
        return (0 until a.length()).map { friend(a.getJSONObject(it)) }
    }

    fun friendCard(id: String): Friend = friend(call("GET", "/v1/life/friends/$id"))

    // ------------------------------------------------------------ party boss

    private fun party(o: JSONObject?): Party? = o?.let { p ->
        val m = p.optJSONArray("members")
        fun JSONObject.s(k: String) = optString(k).takeIf { it.isNotBlank() && it != "null" }
        Party(
            p.getString("id"), p.optString("title"), p.optString("emoji", "🐉"), p.optInt("hp"), p.optInt("damage"), p.optString("status"),
            p.optBoolean("isOwner"), p.optString("deadline"),
            (0 until (m?.length() ?: 0)).map { i ->
                val x = m!!.getJSONObject(i)
                PartyMember(x.getString("id"), x.s("displayName") ?: "?", x.s("heroName"), x.s("race"), x.optInt("level", 1), x.optInt("damage"))
            },
        )
    }

    fun party(): Party? = party(call("GET", "/v1/life/party").optJSONObject("party"))

    fun createParty(title: String, emoji: String, hp: Int, days: Int): Party? =
        party(call("POST", "/v1/life/party", JSONObject().put("title", title).put("emoji", emoji).put("hp", hp).put("days", days)).optJSONObject("party"))

    fun addMember(partyId: String, userId: String): Party? =
        party(call("POST", "/v1/life/party/$partyId/members", JSONObject().put("userId", userId)).optJSONObject("party"))

    fun leaveParty(partyId: String) {
        call("DELETE", "/v1/life/party/$partyId/members/me")
    }
}
