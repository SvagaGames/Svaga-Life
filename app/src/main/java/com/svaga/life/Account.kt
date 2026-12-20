package com.svaga.life

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

fun providerTitle(p: String) = when (p) {
    "google" -> "Google"
    "vk" -> "VK ID"
    "yandex" -> tr("Яндекс ID", "Yandex ID")
    "telegram" -> "Telegram"
    else -> p
}

/** Svaga ID sign-in (the same account as in Svaga Archive): Google, VK, Telegram, or email — sign in or create one. */
@Composable
fun SignInForm(vm: Vm, onDone: () -> Unit = {}) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.loadProviders() }
    // a sign-in through Google / VK / Telegram finished
    LaunchedEffect(vm.signedIn) { if (vm.signedIn) onDone() }

    val prov = vm.providers
    val waiting = vm.waitingFor
    if (waiting != null) {
        Card(Modifier.fillMaxWidth(), padding = 14.dp) {
            Small(tr(
                "Заверши вход через ${providerTitle(waiting)} в открывшемся окне и вернись сюда — Life подхватит героя сам.",
                "Finish signing in with ${providerTitle(waiting)} in the window that opened and come back — Life picks your hero up by itself.",
            ))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton(tr("ОТКРЫТЬ СНОВА", "OPEN AGAIN"), { vm.signInWith(waiting) }, Modifier.weight(1f), filled = false)
                PixelButton(tr("ОТМЕНА", "CANCEL"), { vm.cancelSignInWith() }, Modifier.weight(1f), color = Muted, filled = false)
            }
        }
        Spacer(Modifier.height(12.dp))
    } else if (prov != null) {
        prov.first.filter { it == "google" || it == "vk" }.forEach { p ->
            PixelButton(tr("ВОЙТИ ЧЕРЕЗ ", "SIGN IN WITH ") + providerTitle(p).uppercase(), { vm.signInWith(p) }, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                color = if (p == "vk") androidx.compose.ui.graphics.Color(0xFF0077FF) else Ink)
        }
        if (vm.tgBot != null) {
            PixelButton(tr("ВОЙТИ ЧЕРЕЗ TELEGRAM", "SIGN IN WITH TELEGRAM"), { vm.signInWith("telegram") }, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                color = androidx.compose.ui.graphics.Color(0xFF2AABEE))
        }
        prov.second.forEach { p ->
            Small(tr("Вход через ${providerTitle(p)} пока не подключён на сервере.", "Sign-in with ${providerTitle(p)} is not connected on the server yet."), color = Gold)
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(6.dp))
    }
    vm.accountMsg?.let { Small(it, color = Red); Spacer(Modifier.height(8.dp)) }

    Small(tr(if (register) "Или создай аккаунт по почте:" else "Или по почте и паролю:", if (register) "Or create an account with email:" else "Or with email and password:"))
    Spacer(Modifier.height(8.dp))
    SvField(email, { email = it.take(120) }, tr("Почта", "Email"))
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        pass, { pass = it.take(100) }, Modifier.fillMaxWidth(), label = { Text(tr("Пароль", "Password"), fontFamily = BodyFont) },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink, unfocusedTextColor = Ink, focusedBorderColor = Cyan, unfocusedBorderColor = Line,
            focusedLabelColor = Cyan, unfocusedLabelColor = Muted, cursorColor = Cyan,
        ),
    )
    if (register) {
        Spacer(Modifier.height(10.dp))
        SvField(nick, { nick = it.take(40) }, tr("Ник (необязательно)", "Nickname (optional)"))
    }
    error?.let { Spacer(Modifier.height(8.dp)); Small(it, color = Red) }
    Spacer(Modifier.height(12.dp))
    if (busy) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Cyan) }
    else PixelButton(if (register) tr("СОЗДАТЬ АККАУНТ", "CREATE ACCOUNT") else tr("ВОЙТИ", "SIGN IN"), {
        busy = true
        error = null
        scope.launch {
            error = if (register) vm.register(email, pass, nick) else vm.signIn(email, pass)
            busy = false
        }
    }, Modifier.fillMaxWidth(), enabled = email.contains('@') && (if (register) pass.length >= 8 else pass.isNotEmpty()))
    Spacer(Modifier.height(6.dp))
    Small(
        if (register) tr("Уже есть аккаунт? Войти", "Have an account? Sign in") else tr("Нет аккаунта? Создать", "No account? Create one"),
        Modifier.clickable { register = !register; error = null }.padding(vertical = 6.dp), color = Cyan,
    )
    Small(tr(
        "Аккаунт Svaga ID общий с Svaga Archive: тот же вход на телефоне, ПК, в браузере и в Telegram.",
        "The Svaga ID account is shared with Svaga Archive: the same sign-in on the phone, PC, web and Telegram.",
    ))
}

/** Linked Google / VK / Telegram (sign in with any of them), link more or unlink. */
@Composable
fun SignInMethods(vm: Vm) {
    LaunchedEffect(Unit) { vm.loadProviders(); vm.loadIdentities(); vm.loadEmailState() }
    EmailConfirmBox(vm)
    val ids = vm.identities ?: return
    val prov = vm.providers ?: return
    val linked = ids.second.associateBy { it.provider }
    val rows = listOf("google", "vk", "telegram").filter { it in linked || (if (it == "telegram") vm.tgBot != null else it in prov.first) }
    Spacer(Modifier.height(14.dp))
    Body(tr("Способы входа", "Sign-in methods"), weight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Small(tr("Почта и пароль: ", "Email and password: ") + if (ids.first) tr("заданы", "set") else tr("не заданы", "not set"))
    rows.forEach { p ->
        val li = linked[p]
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Body(providerTitle(p))
                Small(li?.let { it.name ?: tr("привязан", "linked") } ?: tr("не привязан", "not linked"), color = if (li != null) Green else Muted)
            }
            if (li != null) PixelButton(tr("ОТВЯЗАТЬ", "UNLINK"), { vm.unlink(p) }, color = Red, filled = false)
            else PixelButton(tr("ПРИВЯЗАТЬ", "LINK"), { vm.link(p) })
        }
    }
    prov.second.forEach { p ->
        Spacer(Modifier.height(8.dp))
        Small(tr("Вход через ${providerTitle(p)} пока не подключён на сервере.", "Sign-in with ${providerTitle(p)} is not connected on the server yet."), color = Gold)
    }
    if (vm.linking) { Spacer(Modifier.height(8.dp)); Small(tr("Заверши привязку в открывшемся окне и вернись сюда.", "Finish linking in the window that opened and come back here.")) }
}

/** Settings card: who is signed in, when the hero was last saved to the cloud. */
@Composable
fun SvagaIdCard(vm: Vm) {
    Card(Modifier.fillMaxWidth()) {
        Body("Svaga ID", weight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        if (!vm.signedIn) {
            Small(tr(
                "Войди, чтобы герой хранился в облаке, переезжал на новый телефон и был виден друзьям.",
                "Sign in to keep your hero in the cloud, move it to a new phone and show it to friends.",
            ))
            Spacer(Modifier.height(12.dp))
            SignInForm(vm)
        } else {
            val mail = vm.sync.email?.takeUnless { it.endsWith("@id.svaga.invalid") }
            Small(listOfNotNull(vm.sync.displayName, mail).joinToString(" · "))
            Spacer(Modifier.height(4.dp))
            val last = vm.sync.lastSync
            Small(
                when {
                    vm.syncing -> tr("Сохраняю…", "Saving…")
                    vm.syncError == "offline" -> tr("Нет связи — сохраню, когда появится сеть", "Offline — will save when back online")
                    vm.syncError == "sync_conflict" -> tr("Разные сохранения: обе копии сохранены. Автозамена остановлена.", "Different saves: both copies retained. Automatic overwrite stopped.")
                    vm.syncError != null -> tr("Ошибка: ${vm.syncError}", "Error: ${vm.syncError}")
                    last > 0 -> tr("Сохранено в облаке: ", "Saved to the cloud: ") + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(last))
                    else -> tr("Ещё не сохранялось", "Not saved yet")
                },
                color = if (vm.syncError != null && vm.syncError != "offline") Red else Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton(tr("СОХРАНИТЬ", "SYNC"), { vm.syncNow(loadFriends = true) }, Modifier.weight(1f), enabled = !vm.syncing)
                PixelButton(tr("ВЫЙТИ", "SIGN OUT"), { vm.signOut() }, Modifier.weight(1f), color = Muted, filled = false)
            }
            SignInMethods(vm)
        }
    }
}

/** "Зима 2026/27": the season's name for the leaderboard. */
private fun seasonName(s: com.svaga.life.core.Rules.Season): String = when (s.code) {
    "winter" -> tr("Зима ${s.year}/${(s.year + 1) % 100}", "Winter ${s.year}/${(s.year + 1) % 100}")
    "spring" -> tr("Весна ${s.year}", "Spring ${s.year}")
    "summer" -> tr("Лето ${s.year}", "Summer ${s.year}")
    else -> tr("Осень ${s.year}", "Autumn ${s.year}")
}

/** The season leaderboard: me and friends by experience earned since the season began. */
@Composable
private fun SeasonBoard(vm: Vm) {
    val rows = vm.seasonBoard
    if (rows.size < 2) return // alone it is no race yet
    val season = com.svaga.life.core.Rules.seasonOf(vm.today)
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(vm.today, season.end)
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), border = Gold.copy(alpha = 0.5f), padding = 14.dp) {
        Body(tr("🏆 Сезон «${seasonName(season)}»", "🏆 Season “${seasonName(season)}”"), weight = FontWeight.SemiBold)
        Small(tr("Опыт за сезон среди друзей · до конца $daysLeft дн. · ❄️ — Основатель", "Season XP among friends · $daysLeft days left · ❄️ — Founder"))
        Spacer(Modifier.height(8.dp))
        rows.take(10).forEachIndexed { i, r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}" },
                    fontSize = 15.sp, modifier = Modifier.width(30.dp), color = Muted,
                )
                Sprite(r.race ?: "fox", r.color, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Body(
                        r.heroName + (if (r.founder) " ❄️" else "") + (com.svaga.life.core.HeroClass.of(r.heroClass)?.let { " " + classEmoji(it) } ?: "") +
                            if (r.me) tr(" (ты)", " (you)") else "",
                        weight = if (r.me) FontWeight.Bold else FontWeight.Normal, color = if (r.me) Cyan else Ink,
                    )
                    Small(r.displayName + tr(" · ур. ${r.level}", " · lv ${r.level}") + if (r.step > 0) tr(" · ступень ${r.step}", " · step ${r.step}") else "")
                }
                Text("${r.xp}", color = Gold, fontSize = 11.sp, fontFamily = Pixel)
            }
        }
        val mine = rows.indexOfFirst { it.me }
        if (mine >= 10) Small(tr("Твоё место: ${mine + 1} из ${rows.size}", "Your place: ${mine + 1} of ${rows.size}"), color = Cyan)
    }
}

/** Hero screen: friends from Svaga ID who also play Life, by level. */
@Composable
fun FriendsSection(vm: Vm) {
    Section(tr("Друзья", "Friends"))
    Column(Modifier.padding(horizontal = 20.dp)) {
        SeasonTrackCard(vm)
        if (vm.signedIn) SeasonBoard(vm)
        when {
            !vm.signedIn -> Small(tr(
                "Войди в Svaga ID в настройках — здесь появятся друзья и их герои.",
                "Sign in to Svaga ID in settings to see your friends and their heroes here.",
            ))
            vm.friends.isEmpty() -> Small(tr(
                "Пока никого. Добавляй друзей в Svaga Archive — те, кто играет в Life, появятся здесь.",
                "Nobody yet. Add friends in Svaga Archive — those who play Life will show up here.",
            ))
            else -> vm.friends.forEach { f ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).clickable { vm.openFriend(f) }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(f.race ?: "fox", f.color, Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Body(f.heroName, weight = FontWeight.SemiBold)
                            Small(f.displayName + (if (f.streak > 1) tr(" · серия ${f.streak} дн.", " · ${f.streak}-day streak") else ""))
                        }
                        Body(tr("УР. ${f.level}", "LV ${f.level}"), color = Gold, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


/** Until the account's e-mail is confirmed with the code from the letter. */
@Composable
fun EmailConfirmBox(vm: Vm) {
    val mail = vm.unconfirmedEmail ?: return
    var code by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    Spacer(Modifier.height(12.dp))
    Small(tr("Подтверди почту: мы отправили код на $mail.", "Confirm your e-mail: we sent a code to $mail."))
    Spacer(Modifier.height(6.dp))
    SvField(code, { v -> code = v.filter { it.isDigit() }.take(6) }, tr("Код из письма", "Code from the letter"))
    msg?.let { Small(it) }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(tr("ПОДТВЕРДИТЬ", "CONFIRM"), { vm.confirmEmail(code) { e -> msg = e ?: tr("Почта подтверждена", "E-mail confirmed") } },
            Modifier.weight(1f), enabled = code.length == 6)
        PixelButton(tr("ЕЩЁ КОД", "NEW CODE"), { vm.resendEmailCode { m -> msg = m } }, Modifier.weight(1f))
    }
    Small(tr("Письма нет? Проверь папку «Спам».", "No letter? Check the Spam folder."))
}

private val avatarCache = HashMap<String, android.graphics.Bitmap>()

/** A round picture of a Svaga ID account; the first letter while it loads or when there is none. */
@Composable
fun AvatarImage(vm: Vm, id: String?, version: Int, name: String, size: androidx.compose.ui.unit.Dp) {
    val key = "$id/$version"
    var bmp by remember(key) { mutableStateOf(avatarCache[key]) }
    LaunchedEffect(key) {
        if (id != null && version > 0 && bmp == null) {
            val b = withContext(Dispatchers.IO) { vm.sync.fetchAvatar(id, version) }
            if (b != null) { avatarCache[key] = b; bmp = b }
        }
    }
    Box(Modifier.size(size).clip(CircleShape).background(Panel2).border(2.dp, Cyan, CircleShape), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(name.trim().take(1).uppercase().ifEmpty { "?" }, color = Cyan, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold)
    }
}

/** The avatar is kept in the Svaga ID account, so it changes in every Svaga app at once. */
@Composable
private fun AvatarRow(vm: Vm) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.uploadAvatar(uri) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarImage(vm, vm.myId, vm.avatarVersion, vm.sync.displayName ?: "?", 64.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Small(tr("Аватар один для всех приложений Svaga", "One avatar for every Svaga app"))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton(tr("ФОТО", "PHOTO"), { picker.launch("image/*") }, Modifier.weight(1f), enabled = !vm.avatarBusy)
                if (vm.avatarVersion > 0) PixelButton(tr("УБРАТЬ", "REMOVE"), { vm.removeAvatar() }, Modifier.weight(1f), color = Muted, filled = false, enabled = !vm.avatarBusy)
            }
            vm.avatarError?.let { Spacer(Modifier.height(6.dp)); Small(it, color = Red) }
        }
    }
}

/** "People": everyone registered in Svaga ID, newest first or by name, with search; add a friend in one tap. */
@Composable
fun AllPeopleSection(vm: Vm) {
    if (!vm.signedIn) return
    var open by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    var byName by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf<List<Sync.Person>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var more by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    fun load(reset: Boolean) {
        loading = true
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { vm.sync.people(q.trim(), if (reset) 0 else list.size, if (byName) "name" else "new") } }
                .onSuccess { p -> list = if (reset) p.items else list + p.items; total = p.total; more = p.more; failed = false }
                .onFailure { failed = true }
            loading = false
        }
    }
    LaunchedEffect(open, q, byName, tick) { if (open) { if (q.isNotEmpty()) kotlinx.coroutines.delay(350); load(true) } }
    Section(tr("Люди", "People") + if (total > 0 && open) " · $total" else "")
    Column(Modifier.padding(horizontal = 20.dp)) {
        if (!open) {
            Small(tr("Все, кто зарегистрирован в Svaga ID: ищи по имени и добавляй в друзья.", "Everyone registered in Svaga ID: search by name and add friends."))
            Spacer(Modifier.height(8.dp))
            PixelButton(tr("ПОКАЗАТЬ ВСЕХ", "SHOW EVERYONE"), { open = true }, Modifier.fillMaxWidth())
            return@Column
        }
        SvField(q, { q = it.take(40) }, tr("Поиск по имени", "Search by name"))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton(tr("НОВЫЕ", "NEWEST"), { byName = false }, Modifier.weight(1f), filled = !byName)
            PixelButton(tr("ПО ИМЕНИ", "BY NAME"), { byName = true }, Modifier.weight(1f), filled = byName)
        }
        Spacer(Modifier.height(8.dp))
        if (failed) Small(tr("Не удалось загрузить список.", "Could not load the list."), color = Red)
        if (loading && list.isEmpty()) Small(tr("Загружаю…", "Loading…"))
        else if (list.isEmpty() && !failed) Small(tr("Никого не нашли.", "Nobody found."))
        list.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarImage(vm, p.id, p.avatarVersion, p.name, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Body(p.name, weight = FontWeight.SemiBold) }
                when (p.relation) {
                    "friends" -> Small(tr("друг", "friend"))
                    "outgoing" -> Small(tr("заявка отправлена", "request sent"))
                    "incoming" -> PixelButton(tr("ПРИНЯТЬ", "ACCEPT"), { scope.launch { runCatching { withContext(Dispatchers.IO) { vm.sync.acceptFriend(p.id) } }; tick++ } })
                    else -> PixelButton(tr("ДОБАВИТЬ", "ADD"), { scope.launch { runCatching { withContext(Dispatchers.IO) { vm.sync.befriend(p.id) } }; tick++ } }, color = Muted, filled = false)
                }
            }
        }
        if (more) {
            Spacer(Modifier.height(6.dp))
            PixelButton(tr("ПОКАЗАТЬ ЕЩЁ", "SHOW MORE"), { load(false) }, Modifier.fillMaxWidth(), enabled = !loading)
        }
        Spacer(Modifier.height(6.dp))
        PixelButton(tr("СВЕРНУТЬ", "COLLAPSE"), { open = false }, Modifier.fillMaxWidth(), color = Muted, filled = false)
    }
}
