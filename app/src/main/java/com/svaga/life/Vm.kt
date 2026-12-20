package com.svaga.life

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.svaga.life.core.Boss
import com.svaga.life.core.Check
import com.svaga.life.core.Item
import com.svaga.life.core.Slot
import com.svaga.life.core.Content
import com.svaga.life.core.Done
import com.svaga.life.core.GameState
import com.svaga.life.core.Hero
import com.svaga.life.core.HeroClass
import com.svaga.life.core.Quest
import com.svaga.life.core.Refusal
import com.svaga.life.core.Reward
import com.svaga.life.core.Ritual
import com.svaga.life.core.Rules
import com.svaga.life.core.Source
import com.svaga.life.core.Stat
import com.svaga.life.core.Template
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** "Text" in Russian or English by the phone language. */
val RU: Boolean get() = Locale.getDefault().language == "ru"
fun tr(ru: String, en: String) = if (RU) ru else en

class Vm(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    val health = Health(app)

    var state by mutableStateOf(store.load())
        private set
    /** The day the screens show; refreshed when the app comes back to the front. */
    var today by mutableStateOf(LocalDate.now())
        private set

    init {
        // the date moves on by itself: a new day, a new month, a new season's festival — without reopening the app
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(30_000)
                val now = LocalDate.now()
                if (now != today) today = now
            }
        }
    }

    /** Shown once per new level, then marked seen. */
    var levelUp by mutableStateOf<Int?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
    var steps by mutableStateOf<Long?>(null)
        private set
    var sleepMinutes by mutableStateOf<Long?>(null)
        private set
    var healthGranted by mutableStateOf(false)
        private set

    private fun newId() = UUID.randomUUID().toString().take(12)

    /** Last change of the save file this screen knows about; a newer one came from the widget. */
    @Volatile private var known = store.modified()

    private fun commit(next: GameState) {
        state = next
        val s = next
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(Store.lock) {
                store.save(s)
                known = store.modified()
            }
            DayWidget.refresh(getApplication())
        }
        schedulePush()
        refreshScene()
    }

    // ---------------- story ----------------

    /** The scene waiting to be shown (after level-up and perfect-day windows). */
    var scene by mutableStateOf<com.svaga.life.core.Scene?>(null)
        private set

    private fun refreshScene() {
        if (scene == null) scene = com.svaga.life.core.Story.next(state, today)
    }

    fun sceneDone() {
        val sc = scene ?: return
        scene = null
        commit(
            if (sc.code.startsWith("return:")) com.svaga.life.core.Story.markReturn(state, today)
            else com.svaga.life.core.Story.markSeen(state, sc.code),
        )
    }

    private suspend fun reloadIfWidgetChanged() {
        val fresh = withContext(Dispatchers.IO) {
            synchronized(Store.lock) {
                val m = store.modified()
                if (m > known) { known = m; store.load() } else null
            }
        }
        if (fresh != null) {
            state = fresh
            schedulePush()
        }
    }

    // ---------------- Svaga ID & cloud copy ----------------

    val sync = Sync(app)
    var signedIn by mutableStateOf(sync.signedIn)
        private set
    var syncing by mutableStateOf(false)
        private set
    var syncError by mutableStateOf<String?>(null)
        private set
    var friends by mutableStateOf<List<Friend>>(emptyList())
        private set
    /** This season's leaderboard among friends (with me in it). */
    var seasonBoard by mutableStateOf<List<Sync.SeasonRow>>(emptyList())
        private set
    private var pushJob: Job? = null
    var party by mutableStateOf<Party?>(null)
        private set

    private fun partyError(e: Exception) = when ((e as? ApiError)?.code) {
        "already_in_party" -> tr("Этот герой уже сражается в другой компании", "This hero is already in another party")
        "party_full" -> tr("В компании уже 5 героев", "The party already has 5 heroes")
        "no_hero" -> tr("У друга ещё нет героя в облаке", "Your friend has no hero in the cloud yet")
        "not_friends" -> tr("Позвать можно только друзей", "You can only invite friends")
        "party_over" -> tr("Бой уже закончен", "The fight is already over")
        null -> tr("Нет связи с сервером", "Can't reach the server")
        else -> tr("Сервер ответил: ${(e as ApiError).code}", "Server said: ${(e as ApiError).code}")
    }

    /** Runs a party request; the hero is saved first, so the server counts the newest experience. */
    private fun partyCall(block: () -> Party?) {
        viewModelScope.launch {
            try {
                val local = state
                withContext(Dispatchers.IO) { runCatching { if (sync.syncNow(local) != null) sync.invalidateRevision() } }
                party = withContext(Dispatchers.IO) { block() }
                claimPartyIfWon()
            } catch (e: Exception) {
                toast = partyError(e)
            }
        }
    }

    fun refreshParty() = partyCall { sync.party() }
    fun createParty(title: String, emoji: String, hp: Int, days: Int) = partyCall { sync.createParty(title, emoji, hp, days) }
    fun inviteToParty(f: Friend) { val p = party ?: return; partyCall { sync.addMember(p.id, f.id) } }
    fun leaveParty() { val p = party ?: return; partyCall { sync.leaveParty(p.id); sync.party() } }

    /** Games completed in Svaga Archive turn into the hero's deeds: +30 XP and 10 gold each, once per game. */
    private suspend fun claimArchiveGames() {
        if (state.hero == null) return
        val games = runCatching { withContext(Dispatchers.IO) { sync.archiveGames() } }.getOrDefault(emptyList())
        var s = state
        val got = mutableListOf<String>()
        for ((id, name) in games) {
            val d = Rules.claimArchiveGame(s, id, today, System.currentTimeMillis(), newId(), tr("Пройдена игра: $name", "Game completed: $name"))
            if (d.refused == null) {
                s = d.state
                got += name
                if (d.leveledUp) levelUp = d.levelAfter
            }
        }
        if (got.isEmpty()) return
        commit(s)
        val xp = Rules.GAME_XP_INT + Rules.GAME_XP_AGI + Rules.GAME_XP_CHA
        toast = if (got.size == 1) tr("🎮 «${got[0]}» пройдена в Svaga Archive: +$xp опыта · +${Rules.GAME_GOLD} 🪙", "🎮 \"${got[0]}\" completed in Svaga Archive: +$xp XP · +${Rules.GAME_GOLD} 🪙")
        else tr("🎮 Пройдено игр в Svaga Archive: ${got.size} · +${xp * got.size} опыта", "🎮 Games completed in Svaga Archive: ${got.size} · +${xp * got.size} XP")
    }

    private fun claimPartyIfWon() {
        val p = party ?: return
        if (p.status != "defeated" || "party:${p.id}" in state.granted) return
        apply(
            Rules.claimParty(state, p.id, today, System.currentTimeMillis(), newId(), tr("Победа компании: ${p.title}", "Party win: ${p.title}")),
            tr("${p.emoji} повержен всей компанией! Сундуки: +${Rules.PARTY_CHESTS}", "${p.emoji} beaten by the party! Chests: +${Rules.PARTY_CHESTS}"),
        )
    }

    /** Changes are sent a few seconds after the last tap, so a burst of ticks is one request. */
    private fun schedulePush() {
        if (!sync.signedIn) return
        pushJob?.cancel()
        pushJob = viewModelScope.launch {
            delay(4000)
            syncNow()
        }
    }

    private fun adopt(remote: GameState) {
        state = remote
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(Store.lock) { store.save(remote); known = store.modified() }
            DayWidget.refresh(getApplication())
        }
        toast = tr("Герой загружен из Svaga ID", "Hero loaded from Svaga ID")
    }

    fun syncNow(loadFriends: Boolean = false) {
        if (!sync.signedIn || syncing) return
        syncing = true
        viewModelScope.launch {
            try {
                val local = state
                val remote = withContext(Dispatchers.IO) { sync.syncNow(local) }
                if (remote != null) {
                    if (state != local) { sync.invalidateRevision(); syncError = "sync_conflict"; return@launch }
                    adopt(remote)
                }
                claimArchiveGames()
                if (loadFriends) {
                    friends = withContext(Dispatchers.IO) { sync.friends() }
                    seasonBoard = runCatching { withContext(Dispatchers.IO) { sync.seasonBoard() } }.getOrDefault(seasonBoard)
                    party = withContext(Dispatchers.IO) { sync.party() }
                    claimPartyIfWon()
                }
                syncError = null
            } catch (e: ApiError) {
                syncError = e.code
            } catch (e: Exception) {
                syncError = "offline" // no network: the game keeps going, the next change tries again
            } finally {
                syncing = false
                signedIn = sync.signedIn
            }
        }
    }

    suspend fun signIn(email: String, password: String): String? = account { sync.signIn(email, password) }

    suspend fun register(email: String, password: String, name: String): String? = account { sync.register(email, password, name) }

    /** Signs in by [action], then brings the hero from the cloud. Returns an error text or null. */
    private suspend fun account(action: () -> Unit): String? = try {
        withContext(Dispatchers.IO) { action() }
        afterAccount()
        null
    } catch (e: ApiError) {
        accountError(e)
    } catch (e: Exception) {
        tr("Нет связи с сервером", "Can't reach the server")
    }

    private suspend fun afterAccount() {
        val local = state
        signedIn = true
        try {
            val remote = withContext(Dispatchers.IO) { sync.afterSignIn(local) }
            if (remote != null) {
                if (state == local) adopt(remote) else { sync.invalidateRevision(); syncError = "sync_conflict" }
            }
        } catch (e: ApiError) {
            if (e.code != "sync_conflict") throw e
            syncError = e.code
        }
        loadAvatar()
        friends = runCatching { withContext(Dispatchers.IO) { sync.friends() } }.getOrDefault(emptyList())
        loadIdentities()
    }

    fun sendFeedback(kind: String, text: String, log: String?, done: (String?) -> Unit) {
        viewModelScope.launch {
            val err = try {
                withContext(Dispatchers.IO) { sync.feedback(kind, text, log) }
                null
            } catch (e: ApiError) {
                if (e.code == "too_short") tr("Напиши чуть подробнее", "Write a few more words")
                else if (e.status == 429) tr("Слишком часто — попробуй позже", "Too often — try later") else accountError(e)
            } catch (e: Exception) {
                tr("Нет связи с сервером", "Can't reach the server")
            }
            done(err)
        }
    }

    private fun accountError(e: ApiError) = when (e.code) {
        "invalid_credentials" -> tr("Неверная почта или пароль", "Wrong email or password")
        "email_taken" -> tr("Эта почта уже занята — войди с ней", "This email is taken — sign in with it")
        "invalid_password" -> tr("Пароль — минимум 8 символов", "The password needs at least 8 characters")
        "invalid_email" -> tr("Проверь почту", "Check the email")
        "banned" -> tr("Аккаунт заблокирован", "This account is banned")
        "last_method" -> tr("Это единственный способ входа — сначала привяжи другой", "This is the only way to sign in — link another one first")
        else -> tr("Сервер ответил: ${e.code}", "Server said: ${e.code}")
    }

    // ---- Google, VK, Telegram ----
    /** Enabled services, the ones not connected on the server yet, and the Telegram bot. */
    var providers by mutableStateOf<Pair<List<String>, List<String>>?>(null)
        private set
    var tgBot by mutableStateOf<String?>(null)
        private set
    /** The sign-in being confirmed in a browser or in Telegram right now. */
    var waitingFor by mutableStateOf<String?>(null)
        private set
    var accountMsg by mutableStateOf<String?>(null)
    private var extJob: Job? = null

    fun loadProviders() {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { sync.providers() } }.getOrNull()?.let { providers = it }
            tgBot = runCatching { withContext(Dispatchers.IO) { sync.telegramBot() } }.getOrNull()
        }
    }

    private fun openUrl(url: String) {
        runCatching {
            getApplication<Application>().startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Google / VK open the browser, Telegram opens the bot; Life waits until the sign-in is confirmed there. */
    fun signInWith(provider: String) {
        extJob?.cancel()
        accountMsg = null
        extJob = viewModelScope.launch {
            val c = try { withContext(Dispatchers.IO) { sync.deviceStart() } } catch (e: Exception) {
                accountMsg = if (e is ApiError) accountError(e) else tr("Нет связи с сервером", "Can't reach the server"); return@launch
            }
            waitingFor = provider
            openUrl(if (provider == "telegram") "https://t.me/$tgBot?start=login_${c.code.replace("-", "")}" else sync.oauthUrl(provider, c.code))
            try {
                val until = System.currentTimeMillis() + c.expiresIn * 1000L
                while (System.currentTimeMillis() < until) {
                    delay(c.interval.coerceAtLeast(2) * 1000L)
                    val st = try { withContext(Dispatchers.IO) { sync.devicePoll(c.poll) } } catch (e: ApiError) {
                        if (e.code == "banned") { accountMsg = accountError(e); return@launch }
                        "pending"
                    } catch (e: Exception) { "pending" }
                    if (st == "ok") {
                        waitingFor = null
                        runCatching { afterAccount() }
                        toast = tr("Вход выполнен", "Signed in")
                        return@launch
                    }
                    if (st == "expired") break
                }
                accountMsg = tr("Код входа устарел. Попробуй ещё раз.", "The sign-in code expired. Try again.")
            } finally {
                waitingFor = null
            }
        }
    }

    fun cancelSignInWith() { extJob?.cancel(); waitingFor = null }

    // ---- linked sign-in methods ----
    var identities by mutableStateOf<Pair<Boolean, List<Sync.Identity>>?>(null)
        private set
    var linking by mutableStateOf(false)
        private set

    var unconfirmedEmail by mutableStateOf<String?>(null)
        private set

    fun loadEmailState() {
        if (!sync.signedIn) return
        viewModelScope.launch { unconfirmedEmail = runCatching { withContext(Dispatchers.IO) { sync.unconfirmedEmail() } }.getOrNull() }
    }

    fun confirmEmail(code: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            val err = try {
                withContext(Dispatchers.IO) { sync.emailConfirm(code) }
                unconfirmedEmail = null
                null
            } catch (e: ApiError) {
                if (e.code == "invalid_code") tr("Неверный или просроченный код", "Wrong or expired code") else accountError(e)
            } catch (e: Exception) { tr("Нет связи с сервером", "Can't reach the server") }
            done(err)
        }
    }

    fun resendEmailCode(done: (String?) -> Unit) {
        viewModelScope.launch {
            val err = try {
                withContext(Dispatchers.IO) { sync.emailSendCode() }
                null
            } catch (e: ApiError) {
                if (e.code == "too_soon") tr("Новый код можно запросить через минуту", "You can ask for a new code in a minute") else accountError(e)
            } catch (e: Exception) { tr("Нет связи с сервером", "Can't reach the server") }
            done(err ?: tr("Новый код отправлен", "A new code is sent"))
        }
    }

    fun loadIdentities() {
        if (!sync.signedIn) return
        viewModelScope.launch { runCatching { withContext(Dispatchers.IO) { sync.identities() } }.getOrNull()?.let { identities = it } }
    }

    fun link(provider: String) {
        viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) { sync.linkUrl(provider) }
                openUrl(url)
                linking = true
                repeat(30) {
                    delay(4000)
                    val ids = runCatching { withContext(Dispatchers.IO) { sync.identities() } }.getOrNull() ?: return@repeat
                    identities = ids
                    if (ids.second.any { it.provider == provider }) { toast = tr("Привязано", "Linked"); linking = false; return@launch }
                }
            } catch (e: ApiError) { toast = accountError(e) } catch (e: Exception) { toast = tr("Нет связи с сервером", "Can't reach the server") }
            linking = false
        }
    }

    fun unlink(provider: String) {
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { sync.unlink(provider) }; loadIdentities() }
            catch (e: ApiError) { toast = accountError(e) } catch (e: Exception) { toast = tr("Нет связи с сервером", "Can't reach the server") }
        }
    }

    // ---- avatar (shared by every Svaga app through the account)
    var myId by mutableStateOf<String?>(null)
        private set
    var avatarVersion by mutableStateOf(0)
        private set
    var avatarBusy by mutableStateOf(false)
        private set
    var avatarError by mutableStateOf<String?>(null)

    fun loadAvatar() {
        if (!sync.signedIn) return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { sync.myProfile() } }.onSuccess { myId = it.id; avatarVersion = it.avatarVersion }
        }
    }

    fun uploadAvatar(uri: android.net.Uri) {
        viewModelScope.launch {
            avatarBusy = true
            avatarError = null
            try {
                val bytes = withContext(Dispatchers.Default) { squareJpeg(uri) }
                if (bytes == null) avatarError = tr("Не удалось открыть картинку", "Couldn't open the picture")
                else avatarVersion = withContext(Dispatchers.IO) { sync.uploadAvatar(bytes) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                avatarError = tr("Не получилось сохранить аватар", "Couldn't save the avatar")
            }
            avatarBusy = false
        }
    }

    fun removeAvatar() {
        viewModelScope.launch {
            avatarBusy = true
            try {
                withContext(Dispatchers.IO) { sync.deleteAvatar() }
                avatarVersion = 0
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                avatarError = tr("Нет связи с сервером", "Can't reach the server")
            }
            avatarBusy = false
        }
    }

    /** The picture cut to a centred square of 256 px as JPEG, turned the right way up. */
    private fun squareJpeg(uri: android.net.Uri): ByteArray? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL) }
        }.getOrNull() ?: android.media.ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val bmp = if (degrees != 0f) android.graphics.Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, android.graphics.Matrix().apply { postRotate(degrees) }, true) else decoded
        val side = minOf(bmp.width, bmp.height)
        val square = android.graphics.Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val out = java.io.ByteArrayOutputStream()
        android.graphics.Bitmap.createScaledBitmap(square, 256, 256, true).compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
        return out.toByteArray()
    }

    fun signOut() {
        pushJob?.cancel()
        sync.signOut()
        signedIn = false
        myId = null
        avatarVersion = 0
        friends = emptyList()
        seasonBoard = emptyList()
        party = null
        identities = null
    }

    private fun apply(d: Done, okText: String? = null) {
        when (d.refused) {
            null -> {
                commit(d.state)
                d.event?.let { e ->
                    toast = okText ?: if (e.crit) tr("⚡ КРИТ! ×2: +${e.totalXp} опыта · +${e.gold} 🪙", "⚡ CRIT! ×2: +${e.totalXp} XP · +${e.gold} 🪙")
                    else "+${e.totalXp} ${tr("опыта", "XP")} · +${e.gold} 🪙"
                }
                if (d.leveledUp) levelUp = d.levelAfter
                checkPerfectDay()
            }
            Refusal.DAILY_CAP -> toast = tr("Лимит отметок на сегодня. Шаги, таймер и фото всё ещё дают опыт.", "Today's tick limit is reached. Steps, timer and photos still count.")
            Refusal.NO_GOLD -> toast = tr("Не хватает золота", "Not enough gold")
            Refusal.NOT_REACHED -> toast = tr("Цель ещё не достигнута", "Goal not reached yet")
            Refusal.ALREADY_DONE -> Unit
            Refusal.NO_HERO -> Unit
        }
    }

    /** Shown once when the day becomes perfect (all rituals and quests). */
    var perfectDay by mutableStateOf(false)

    private fun checkPerfectDay() {
        val d = Rules.claimPerfectDay(state, today, System.currentTimeMillis(), newId(), tr("Идеальный день", "Perfect day"))
        if (d.refused != null) return
        commit(d.state)
        perfectDay = true
    }

    // ---------------- seasonal festivals (switch on and off by the date) ----------------

    fun festival() = Rules.festivalOn(today)
    fun nextFestival() = Rules.nextFestival(today)
    fun festivalQuest() = Rules.festivalQuest(today)
    fun festivalTokens() = Rules.festivalTokens(state, today)
    fun festivalClaimed() = Rules.festivalOn(today)?.let { Rules.festivalKey(it, today) in state.granted } ?: false

    fun claimFestival() {
        val f = Rules.festivalOn(today) ?: return
        val next = Rules.claimFestival(state, today, newId()) ?: return
        commit(next)
        val title = com.svaga.life.core.Content.TITLES.firstOrNull { it.code == f.title }?.name?.get(RU) ?: ""
        toast = tr("🎆 ${f.itemName.get(true)} твой! Титул «$title»", "🎆 The ${f.itemName.get(false)} is yours! Title “$title”")
    }

    fun dismissLevelUp() {
        val l = levelUp ?: return
        levelUp = null
        commit(state.copy(seenLevel = maxOf(state.seenLevel, l)))
    }

    fun onResume() {
        today = LocalDate.now()
        if (scene == null && state.hero != null) scene = com.svaga.life.core.Story.returnScene(state, today) ?: com.svaga.life.core.Story.next(state, today)
        viewModelScope.launch { reloadIfWidgetChanged() }
        syncHealth()
        syncNow(loadFriends = true)
    }

    // ---------------- hero ----------------

    fun createHero(name: String, race: String, color: Int, templates: List<Template>) {
        val d = LocalDate.now()
        val rituals = templates.map { t ->
            Ritual(newId(), t.title.get(RU), t.emoji, t.stats, t.xp, t.check, t.target, d)
        }
        commit(GameState(hero = Hero(name.trim().ifBlank { tr("Герой", "Hero") }, race, color, createdDay = d), rituals = rituals))
    }

    fun pickClass(c: HeroClass) {
        val h = state.hero ?: return
        if (Rules.heroLevel(state).level < HeroClass.UNLOCK_LEVEL) return
        commit(state.copy(hero = h.copy(heroClass = c, classChangedSeason = seasonKey(today))))
    }

    fun canChangeClass(): Boolean = state.hero?.let { it.heroClass == null || it.classChangedSeason != seasonKey(today) } ?: false

    /** Seasons are the same as in Svaga Archive: winter Dec–Feb, spring Mar–May, summer Jun–Aug, autumn Sep–Nov. */
    private fun seasonKey(d: LocalDate): String {
        val m = d.monthValue
        val y = if (m <= 2) d.year - 1 else d.year
        return "$y-" + when (m) { 12, 1, 2 -> "winter"; in 3..5 -> "spring"; in 6..8 -> "summer"; else -> "autumn" }
    }

    fun rename(name: String) {
        val h = state.hero ?: return
        commit(state.copy(hero = h.copy(name = name.trim().ifBlank { h.name })))
    }

    fun restyle(race: String, color: Int) {
        val h = state.hero ?: return
        commit(state.copy(hero = h.copy(race = race, color = color)))
    }

    fun resetGame() {
        synchronized(Store.lock) { store.reset() }
        DayWidget.refresh(getApplication())
        state = GameState()
        // the cloud copy goes too, otherwise the old hero would come back on the next sync
        if (sync.signedIn) viewModelScope.launch(Dispatchers.IO) { runCatching { sync.deleteCloud() } }
    }

    // ---------------- rituals ----------------

    fun addRitual(title: String, emoji: String, stats: List<Stat>, xp: Int, check: Check = Check.MANUAL, target: Int = 0) {
        if (title.isBlank() || stats.isEmpty()) return
        commit(state.copy(rituals = state.rituals + Ritual(newId(), title.trim(), emoji.ifBlank { "⭐" }, stats, xp, check, target, today)))
    }

    fun addTemplate(t: Template) = addRitual(t.title.get(RU), t.emoji, t.stats, t.xp, t.check, t.target)

    fun archiveRitual(r: Ritual) {
        commit(state.copy(rituals = state.rituals.map { if (it.id == r.id) it.copy(archived = true) else it }))
    }

    fun tickRitual(r: Ritual, photo: Boolean = false) {
        if (r.check != Check.MANUAL) {
            // automatic rituals are done by steps, sleep or the focus timer; a tick still counts, as a plain tick
            apply(Rules.completeRitual(state, r, today, Source.MANUAL, System.currentTimeMillis(), newId()))
            return
        }
        apply(Rules.completeRitual(state, r, today, if (photo) Source.PHOTO else Source.MANUAL, System.currentTimeMillis(), newId()))
    }

    // ---------------- quests ----------------

    fun quests(): List<Quest> = Rules.questsOf(today, state.swaps[today] ?: 0)
    fun canSwap(): Boolean = (state.swaps[today] ?: 0) < Rules.SWAPS_PER_DAY

    fun tickQuest(q: Quest, photo: Boolean = false) =
        apply(Rules.completeQuest(state, q, today, if (photo) Source.PHOTO else Source.MANUAL, System.currentTimeMillis(), newId(), q.title.get(RU)))

    fun swapQuest() = commit(Rules.swap(state, today))

    // ---------------- focus ----------------

    fun finishFocus(stat: Stat, minutes: Int) {
        val title = tr("Фокус: $minutes мин", "Focus: $minutes min")
        val d = Rules.focus(state, stat, minutes, today, System.currentTimeMillis(), newId(), title)
        apply(d)
        if (d.refused != null) return
        // a focus ritual of this length is done by the same session
        var s = state
        for (r in s.rituals.filter { !it.archived && it.check == Check.FOCUS && minutes >= it.target && !Rules.doneOn(s, it.id, today) }) {
            val dr = Rules.completeRitual(s, r, today, Source.TIMER, System.currentTimeMillis(), newId(), minutes)
            if (dr.refused == null) {
                s = dr.state
                if (dr.leveledUp) levelUp = dr.levelAfter
            }
        }
        if (s !== state) {
            commit(s)
            checkPerfectDay()
        }
    }

    // ---------------- health ----------------

    fun syncHealth() {
        if (!health.available) return
        viewModelScope.launch {
            try {
                healthGranted = health.granted()
                if (!healthGranted) return@launch
                val st = withContext(Dispatchers.IO) { health.stepsOn(today) }
                val sl = withContext(Dispatchers.IO) { health.sleepMinutesFor(today) }
                steps = st
                sleepMinutes = sl
                autoComplete(st, sl)
            } catch (e: Exception) {
                // Health Connect can throw when it updates or the permission is revoked mid-way; try again next time
            }
        }
    }

    fun onHealthPermissions(granted: Set<String>) {
        healthGranted = granted.containsAll(health.permissions)
        if (healthGranted) syncHealth()
    }

    private fun autoComplete(stepCount: Long, sleepMin: Long) {
        var s = state
        var gained = 0
        for (r in s.rituals.filter { !it.archived && !Rules.doneOn(s, it.id, today) }) {
            val amount = when (r.check) {
                Check.STEPS -> stepCount.toInt()
                Check.SLEEP -> (sleepMin / 6).toInt() // hours x10, like the target
                else -> continue
            }
            val d = Rules.completeRitual(s, r, today, Source.AUTO, System.currentTimeMillis(), newId(), amount)
            if (d.refused == null) {
                s = d.state
                gained += d.event?.totalXp ?: 0
                if (d.leveledUp) levelUp = d.levelAfter
            }
        }
        if (gained > 0) {
            commit(s)
            toast = tr("Засчитано автоматически: +$gained опыта", "Counted automatically: +$gained XP")
            checkPerfectDay()
        }
    }

    // ---------------- chapter & shop ----------------

    fun claimChapter(n: Int) = apply(
        Rules.claimChapter(n, state, today, System.currentTimeMillis(), newId(), tr("Глава $n: ", "Chapter $n: ") + chapterTitle(n)),
        tr("Глава $n пройдена! ", "Chapter $n complete! ") + when (n) {
            1 -> tr("Кузничные горы свободны от тумана.", "The Forge Mountains are free of fog.")
            2 -> tr("Ветреные степи свободны. В награду — сундук.", "The Windy Steppes are free. A chest is yours.")
            3 -> tr("Звёздная библиотека сияет. В награду — сундук.", "The Star Library shines. A chest is yours.")
            4 -> tr("Тихая роща уснула спокойным сном. В награду — сундук.", "The Quiet Grove sleeps peacefully. A chest is yours.")
            5 -> tr("Карусели Ярмарочного города снова крутятся. В награду — сундук.", "Fair Town's carousels spin again. A chest is yours.")
            6 -> tr("Сердце Тумана найдено. Шесть земель свободны!", "The heart of the Fog is found. All six lands are free!")
            else -> tr("Ярило проснулся! Венец Ярилы — твой.", "Yarilo is awake! Yarilo's Crown is yours.")
        },
    )

    fun addReward(title: String, emoji: String, cost: Int) {
        if (title.isBlank() || cost <= 0) return
        commit(state.copy(rewards = state.rewards + Reward(newId(), title.trim(), emoji.ifBlank { "🎁" }, cost)))
    }

    fun removeReward(r: Reward) = commit(state.copy(rewards = state.rewards.filter { it.id != r.id }))

    fun buy(r: Reward) = apply(Rules.buy(state, r, System.currentTimeMillis(), newId())).also {
        if (state.purchases.lastOrNull()?.rewardId == r.id) toast = tr("Награда твоя: ${r.title} ${r.emoji}", "Enjoy: ${r.title} ${r.emoji}")
    }

    // ---------------- bosses ----------------

    fun addBoss(title: String, emoji: String, stat: Stat?, hp: Int) {
        if (title.isBlank() || hp <= 0) return
        val next = Rules.addBoss(state, Boss(newId(), title.trim(), emoji.ifBlank { "👹" }, stat, hp, System.currentTimeMillis()))
        if (next === state) toast = tr("Одновременно можно сражаться с ${Rules.MAX_ACTIVE_BOSSES} боссами", "You can fight ${Rules.MAX_ACTIVE_BOSSES} bosses at once")
        else commit(next)
    }

    fun defeatBoss(b: Boss) = apply(
        Rules.defeatBoss(state, b, System.currentTimeMillis(), today, newId(), tr("Победа: ${b.title}", "Defeated: ${b.title}")),
        tr("${b.emoji} повержен! Сундуки: +${Rules.chestsFor(b.hp)}", "${b.emoji} defeated! Chests: +${Rules.chestsFor(b.hp)}"),
    )

    fun dropBoss(b: Boss) = commit(Rules.removeBoss(state, b))

    // ---------------- loot ----------------

    var lastLoot by mutableStateOf<Item?>(null)

    fun openChest() {
        val eggs = state.eggs
        val r = Rules.openChest(state, (Math.random() * 10_000_000).toInt(), newId()) ?: return
        commit(r.first)
        lastLoot = r.second
        if (r.first.eggs > eggs) toast = tr("🥚 В сундуке было ещё и яйцо! Загляни в Дом.", "🥚 There was an egg in the chest too! Check your Home.")
    }

    // ---------------- home, pets, forge ----------------

    var newPet by mutableStateOf<com.svaga.life.core.Pet?>(null)

    private fun spend(next: GameState?, ok: String) {
        if (next == null) {
            toast = tr("Не хватает золота", "Not enough gold")
            return
        }
        commit(next)
        toast = ok
    }

    fun upgradeHome() {
        val n = com.svaga.life.core.Home.LEVELS.getOrNull(state.homeLevel + 1) ?: return
        spend(com.svaga.life.core.Home.upgrade(state, System.currentTimeMillis(), newId(), tr("Дом: ", "Home: ") + n.name.get(RU)),
            tr("${n.emoji} Новоселье! Теперь у тебя ${n.name.ru.lowercase()}.", "${n.emoji} Housewarming! You now have a ${n.name.en.lowercase()}."))
    }

    fun placeFurniture(code: String) {
        val f = com.svaga.life.core.Home.furniture(code) ?: return
        spend(com.svaga.life.core.Home.place(state, code, System.currentTimeMillis(), newId(), tr("Мебель: ", "Furniture: ") + f.name.get(RU)),
            "${f.emoji} " + tr("Теперь в доме: ", "Now at home: ") + f.name.get(RU))
    }

    fun removeFurniture(code: String) {
        val f = com.svaga.life.core.Home.furniture(code) ?: return
        commit(com.svaga.life.core.Home.remove(state, code, System.currentTimeMillis(), today, newId(), tr("Убрано: ", "Taken out: ") + f.name.get(RU)))
    }

    // ---------- "Holding on" ----------
    fun addVow(title: String, emoji: String) {
        val n = com.svaga.life.core.Vows.add(state, newId(), title, emoji, today)
        if (n == null) { toast = tr("Не больше ${com.svaga.life.core.Vows.MAX_ACTIVE} обетов сразу", "No more than ${com.svaga.life.core.Vows.MAX_ACTIVE} at once"); return }
        commit(n)
    }

    fun checkVow(v: com.svaga.life.core.Vow) {
        apply(com.svaga.life.core.Vows.check(state, v, today, System.currentTimeMillis(), newId()),
            tr("🛡️ Держишься! +Дух", "🛡️ Holding on! +Spirit"))
        claimVow(v)
    }

    /** Pays the reached milestones (called on check and when the screen opens). */
    fun claimVow(v: com.svaga.life.core.Vow) {
        val cur = state.vows.firstOrNull { it.id == v.id } ?: return
        val due = com.svaga.life.core.Vows.due(state, cur, today)
        if (due.isEmpty()) return
        commit(com.svaga.life.core.Vows.claim(state, cur, today, System.currentTimeMillis(), newId(), cur.emoji + " " + tr("Веха: ", "Milestone: ") + cur.title))
        val top = due.maxOf { it.first }
        toast = tr("🏅 $top дней «${cur.title}»! +${due.sumOf { it.second }} 🪙", "🏅 $top days of \"${cur.title}\"! +${due.sumOf { it.second }} 🪙") +
            (if (due.any { it.first in com.svaga.life.core.Vows.CHEST_AT }) tr(" и сундук", " and a chest") else "")
    }

    fun slipVow(v: com.svaga.life.core.Vow) {
        commit(com.svaga.life.core.Vows.slip(state, v, today))
        toast = tr("Бывает. Начинаем заново — рекорд остаётся с тобой.", "It happens. Starting again — your record stays.")
    }

    fun archiveVow(v: com.svaga.life.core.Vow) = commit(com.svaga.life.core.Vows.archive(state, v, today))

    fun buyEgg() = spend(com.svaga.life.core.Home.buyEgg(state, System.currentTimeMillis(), newId(), tr("Яйцо питомца", "Pet egg")), tr("🥚 Яйцо твоё!", "🥚 The egg is yours!"))

    fun hatchEgg(name: String) {
        val r = com.svaga.life.core.Home.hatch(state, (Math.random() * 1_000_000).toInt(), newId(), System.currentTimeMillis(), name) ?: return
        commit(r.first)
        newPet = r.second
    }

    fun hatchRareEgg(name: String) {
        val r = com.svaga.life.core.Home.hatchRare(state, (Math.random() * 1_000_000).toInt(), newId(), System.currentTimeMillis(), name) ?: return
        commit(r.first)
        newPet = r.second
    }

    // ---------------- newcomer week and the season track ----------------

    private fun prizeText(p: com.svaga.life.core.Prize) = listOfNotNull(
        if (p.gold > 0) "+${p.gold} 🪙" else null,
        if (p.chests > 0) "🎁×${p.chests}" else null,
        if (p.eggs > 0) "🥚×${p.eggs}" else null,
        if (p.rareEggs > 0) tr("🌟 звёздное яйцо", "🌟 starry egg") else null,
    ).joinToString(" · ")

    fun takeGift(n: Int) {
        val g = com.svaga.life.core.NewYear.GIFTS_LIST.firstOrNull { it.n == n } ?: return
        val next = com.svaga.life.core.NewYear.take(state, today, n, System.currentTimeMillis(), newId(), tr("Подарок под ёлкой", "Gift under the tree")) ?: return
        commit(next)
        toast = "🎁 " + prizeText(g.prize) + if (g.hat) tr(" · 🎅 Шапка Деда Мороза!", " · 🎅 Grandfather Frost's Hat!") else ""
    }

    fun claimNewbie(day: Int) {
        val g = com.svaga.life.core.Newbie.GOALS.firstOrNull { it.day == day } ?: return
        val next = com.svaga.life.core.Newbie.claim(state, today, day, System.currentTimeMillis(), newId(), tr("Неделя новичка: день $day", "Newcomer week: day $day")) ?: return
        commit(next)
        toast = tr("🐣 День $day пройден! ", "🐣 Day $day done! ") + prizeText(g.prize)
    }

    fun claimSeasonMark(i: Int) {
        val m = com.svaga.life.core.SeasonTrack.MARKS.getOrNull(i) ?: return
        val next = com.svaga.life.core.SeasonTrack.claim(state, today, i, System.currentTimeMillis(), newId(), tr("Сезон: ступень ${i + 1}", "Season: step ${i + 1}")) ?: return
        commit(next)
        toast = tr("🏆 Ступень сезона ${i + 1}! ", "🏆 Season step ${i + 1}! ") + prizeText(m.prize)
    }

    fun setActivePet(id: String) = commit(com.svaga.life.core.Home.setActive(state, id))

    // ---------------- skill tree ----------------

    fun learnSkill(id: String) {
        val b = com.svaga.life.core.Skills.branch(id) ?: return
        val next = com.svaga.life.core.Skills.learn(state, id)
        if (next == null) { toast = tr("Не хватает очков навыков", "Not enough skill points"); return }
        commit(next)
        toast = b.emoji + " " + b.name.get(RU) + tr(": ранг ", ": rank ") + com.svaga.life.core.Skills.rank(next, id)
    }

    fun resetSkills(stat: Stat) = spend(
        com.svaga.life.core.Skills.reset(state, stat, System.currentTimeMillis(), newId(), tr("Сброс навыков: ", "Skill reset: ") + look(stat).name),
        tr("Очки навыков возвращены", "Skill points refunded"),
    )

    // ---------------- random events ----------------

    fun dayEvent() = com.svaga.life.core.Events.of(state, today)

    fun claimEvent() {
        val e = dayEvent() ?: return
        val d = com.svaga.life.core.Events.claim(state, today, System.currentTimeMillis(), newId(), e.emoji + " " + e.title.get(RU))
        if (d.refused == Refusal.NOT_REACHED && e.cost > 0 && Rules.gold(state) < e.cost) { toast = tr("Не хватает золота", "Not enough gold"); return }
        val extra = listOfNotNull(
            if (e.chests > 0) "🎁×${e.chests}" else null,
            if (e.eggs > 0) "🥚×${e.eggs}" else null,
            if (e.rareEggs > 0) "🌟🥚" else null,
            com.svaga.life.core.Content.eventItem(e.item)?.let { "✨ " + it.name.get(RU) },
            if (e.gold > 0) "+${e.gold} 🪙" else null,
            if (e.xp > 0) "+${e.xp} ${tr("опыта", "XP")}" else null,
        ).joinToString(" · ")
        apply(d, e.emoji + " " + e.title.get(RU) + ": " + extra)
    }

    // ---------------- travel ----------------

    fun startTravel(land: Int) {
        val next = com.svaga.life.core.Travel.start(state, land, System.currentTimeMillis()) ?: return
        commit(next)
        toast = tr("🧭 В путь!", "🧭 Off we go!")
    }

    fun cancelTravel() = commit(com.svaga.life.core.Travel.cancel(state))

    fun arriveTravel() {
        val t = state.travel ?: return
        val n = com.svaga.life.core.Travel.found(state, t.land)
        val place = com.svaga.life.core.Travel.PLACES[t.land][n]
        val (d, p) = com.svaga.life.core.Travel.arrive(state, today, System.currentTimeMillis(), newId(), tr("Найдено место: ", "Place found: ") + place.name.get(RU))
        if (p == null) { apply(d); return }
        apply(d, place.emoji + " " + p.name.get(RU) + tr("! Сундук и золото твои.", "! A chest and gold are yours."))
    }

    // ---------------- friends ----------------

    var friendCard by mutableStateOf<Friend?>(null)

    fun openFriend(f: Friend) {
        friendCard = f
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { sync.friendCard(f.id) } }.onSuccess { if (friendCard?.id == it.id) friendCard = it }
        }
    }

    fun claimWeek() {
        val n = com.svaga.life.core.Home.claimWeek(state, today) ?: return
        commit(n)
        toast = tr("🎁 Сундук недели! Открой его в снаряжении героя.", "🎁 Weekly chest! Open it in the hero's gear.")
    }

    /** Melts the first three unworn items of [rarity] into one of the next rarity. */
    fun forge(rarity: com.svaga.life.core.Rarity) {
        val ids = state.items.filter { it.rarity == rarity && state.equipped[it.slot] != it.id }.take(3).map { it.id }
        val r = com.svaga.life.core.Home.forge(state, ids, (Math.random() * 1_000_000).toInt(), newId()) ?: return
        commit(r.first)
        lastLoot = r.second
    }

    fun equip(i: Item) = commit(Rules.equip(state, i))
    fun unequip(slot: Slot) = commit(Rules.unequip(state, slot))
    fun sell(i: Item) = commit(Rules.sell(state, i, System.currentTimeMillis(), today, newId(), tr("Продано: ", "Sold: ") + itemName(i)))

    fun svagaLine(): String {
        val done = state.events.count { it.day == today && (it.ritualId != null || it.questId != null) }
        val total = state.rituals.count { !it.archived } + Rules.QUESTS_PER_DAY
        val list = when {
            done == 0 -> Content.SVAGA_MORNING
            done >= total -> Content.SVAGA_DONE
            else -> Content.SVAGA_PROGRESS
        }
        return list[(today.toEpochDay() % list.size).toInt()].get(RU)
    }
}

fun itemName(i: Item) = Content.itemName(i, RU)

fun chapterTitle(n: Int) = when (n) {
    1 -> tr("Пробуждение", "Awakening")
    2 -> tr("Ветер перемен", "Wind of Change")
    3 -> tr("Свет знаний", "Light of Knowledge")
    4 -> tr("Тишина", "Silence")
    5 -> tr("Ярмарка", "The Fair")
    6 -> tr("Сердце Тумана", "Heart of the Fog")
    else -> tr("Тридевятое царство", "The Thrice-Nine Kingdom")
}
