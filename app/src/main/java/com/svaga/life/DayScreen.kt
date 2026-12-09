package com.svaga.life

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.health.connect.client.PermissionController
import com.svaga.life.core.Check
import com.svaga.life.core.Content
import com.svaga.life.core.Quest
import com.svaga.life.core.Ritual
import com.svaga.life.core.Rules
import com.svaga.life.core.Stat
import com.svaga.life.core.Text2

@Composable
fun HeroHeader(vm: Vm) {
    val h = vm.state.hero ?: return
    val p = Rules.heroLevel(vm.state)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Sprite(h.race, h.color, Modifier.size(52.dp))
            ClassOverlay(h.heroClass, Modifier.size(52.dp))
            if (Festive.on(vm.today) && com.svaga.life.core.Slot.HEAD !in vm.state.equipped) SantaHat(Modifier.size(52.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                H2(h.name, Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Text("LV ${p.level}", color = Cyan, fontSize = 11.sp, fontFamily = Pixel)
            }
            Spacer(Modifier.height(6.dp))
            Bar(p.fraction, Cyan)
            Spacer(Modifier.height(4.dp))
            Small("${p.into} / ${p.need} ${tr("опыта", "XP")}" + (h.heroClass?.let { " · " + className(it) } ?: ""))
        }
        Spacer(Modifier.width(12.dp))
        Text("🪙 ${Rules.gold(vm.state)}", color = Gold, fontSize = 12.sp, fontFamily = Pixel)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayScreen(vm: Vm, onFocus: () -> Unit) {
    val s = vm.state
    val today = vm.today
    var adding by remember { mutableStateOf(false) }
    var photoFor by remember { mutableStateOf<Any?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        val target = photoFor
        photoFor = null
        if (bmp == null) return@rememberLauncherForActivityResult
        when (target) {
            is Ritual -> vm.tickRitual(target, photo = true)
            is Quest -> vm.tickQuest(target, photo = true)
        }
    }
    val hc = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { vm.onHealthPermissions(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HeroHeader(vm)
        Dialogue(vm.svagaLine(), Modifier.padding(horizontal = 16.dp))

        // ---------- the newcomer's first week ----------
        NewbieCard(vm)

        // ---------- steps and sleep ----------
        if (vm.health.available) {
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
                if (!vm.healthGranted) {
                    Body(tr("Подключи шаги и сон — я буду засчитывать их сам.", "Connect steps and sleep — I'll count them myself."), size = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    PixelButton(tr("ПОДКЛЮЧИТЬ", "CONNECT"), { hc.launch(vm.health.permissions) }, color = Green)
                } else {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Small(tr("Шаги сегодня", "Steps today"))
                            Text("👣 ${vm.steps ?: "…"}", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Small(tr("Сон ночью", "Sleep last night"))
                            val m = vm.sleepMinutes
                            Text("🌙 " + (m?.let { tr("${it / 60} ч ${it % 60} мин", "${it / 60} h ${it % 60} min") } ?: "…"), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Filled.Refresh, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable { vm.syncHealth() }.padding(6.dp))
                    }
                }
            }
        }

        // ---------- rituals ----------
        val rituals = s.rituals.filter { !it.archived }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Section(tr("Ритуалы", "Rituals"))
            Spacer(Modifier.weight(1f))
            val total = rituals.size + Rules.QUESTS_PER_DAY
            val doneCount = rituals.count { Rules.doneOn(s, it.id, today) } + vm.quests().count { Rules.questDoneOn(s, it.id, today) }
            val perfect = "perfect:$today" in s.granted
            Small(if (perfect) tr("💎 Идеальный день!", "💎 Perfect day!") else "💎 $doneCount/$total", Modifier.padding(end = 20.dp, top = 10.dp), color = if (perfect) Cyan else Muted)
        }
        if (rituals.isEmpty()) Small(tr("Пока нет ритуалов — добавь первый.", "No rituals yet — add the first one."), Modifier.padding(horizontal = 20.dp))
        rituals.forEach { r ->
            var menu by remember(r.id) { mutableStateOf(false) }
            val done = Rules.doneOn(s, r.id, today)
            val info = Rules.streakInfo(s, r, today)
            Box {
                DeedRow(
                    emoji = r.emoji, title = r.title,
                    subtitle = r.stats.joinToString(" ") { look(it).emoji } + checkHint(r.check) +
                        (if (info.streak > 0) "  🔥${info.streak}" else "") + "  🛡${info.shieldsLeft}",
                    xp = r.xp, done = done, color = look(r.stats.first()).color,
                    onTick = { vm.tickRitual(r) },
                    onLong = { menu = true },
                )
                DropdownMenu(menu, { menu = false }) {
                    if (!done) DropdownMenuItem(text = { Text(tr("Отметить с фото (100% опыта)", "Tick with a photo (100% XP)")) }, onClick = {
                        menu = false; photoFor = r; camera.launch(null)
                    }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) })
                    DropdownMenuItem(text = { Text(tr("Убрать ритуал", "Remove ritual")) }, onClick = { menu = false; vm.archiveRitual(r) })
                }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).clickable { adding = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, tint = Cyan)
            Spacer(Modifier.width(6.dp))
            Body(tr("Добавить ритуал", "Add ritual"), color = Cyan)
        }
        Small(tr("Долгое нажатие — отметить с фото или убрать. Отметка без фото даёт 80% опыта.", "Long-press: tick with a photo or remove. A plain tick gives 80% XP."), Modifier.padding(horizontal = 20.dp))

        // ---------- daily quests ----------
        Row(verticalAlignment = Alignment.CenterVertically) {
            Section(tr("Задания дня", "Daily quests"))
            Spacer(Modifier.weight(1f))
            if (vm.canSwap()) Small(tr("Заменить одно ↻", "Swap one ↻"), Modifier.padding(end = 20.dp, top = 10.dp).clickable { vm.swapQuest() }, color = Cyan)
        }
        vm.quests().forEach { q ->
            var menu by remember(q.id) { mutableStateOf(false) }
            val done = Rules.questDoneOn(s, q.id, today)
            Box {
                DeedRow(q.emoji, q.title.get(RU), look(q.stat).emoji + " " + look(q.stat).name, q.xp, done, look(q.stat).color, { vm.tickQuest(q) }, { menu = true })
                DropdownMenu(menu, { menu = false }) {
                    if (!done) DropdownMenuItem(text = { Text(tr("Отметить с фото (100% опыта)", "Tick with a photo (100% XP)")) }, onClick = {
                        menu = false; photoFor = q; camera.launch(null)
                    }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) })
                }
            }
        }

        // ---------- holding on ----------
        VowsSection(vm)

        // ---------- random event of the day ----------
        DayEventCard(vm)

        // ---------- seasonal festival: turns on and off by the date ----------
        val fest = vm.festival()
        val fq = vm.festivalQuest()
        if (fest != null && fq != null) FestivalCard(vm, fest, fq, onPhoto = { photoFor = fq; camera.launch(null) })
        else UpcomingFestival(vm)

        // ---------- focus ----------
        Spacer(Modifier.height(16.dp))
        PixelButton(tr("⏱ ФОКУС-СЕССИЯ", "⏱ FOCUS SESSION"), onFocus, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Color(0xFFFFB547))
        Small(tr("Учёба или работа без отвлечений: 2 опыта в минуту, от 15 минут.", "Study or work without distractions: 2 XP a minute, from 15 minutes."), Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        Spacer(Modifier.height(24.dp))
    }

    if (adding) AddRitualDialog(vm) { adding = false }
}

private fun festColor(f: Content.Festival) = when (f.code) {
    "winter" -> Color(0xFF9FDBFF)
    "spring" -> Color(0xFFFF9ECF)
    "summer" -> Color(0xFFFFD25A)
    else -> Color(0xFFFF9F4A)
}

private fun festItemEmoji(f: Content.Festival) = when (f.code) { "winter" -> "🧣"; "spring" -> "💐"; "summer" -> "📿"; else -> "🧥" }

private val STAT_GEN = mapOf(
    Stat.STR to Text2("Силы", "Strength"), Stat.AGI to Text2("Ловкости", "Agility"), Stat.INT to Text2("Ума", "Mind"),
    Stat.SPI to Text2("Духа", "Spirit"), Stat.CHA to Text2("Обаяния", "Charm"), Stat.CRA to Text2("Мастерства", "Mastery"),
)

private fun endDay(f: Content.Festival, ru: Boolean): String {
    val m = f.startMonth % 12 + 1
    val ruM = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
    val enM = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    return if (ru) "10 ${ruM[m - 1]}" else "10 ${enM[m - 1]}"
}

/** The season's festival (20th of a season's first month – 10th of the next): a quest a day and tokens for a legendary item. */
@Composable
private fun FestivalCard(vm: Vm, f: Content.Festival, q: Quest, onPhoto: () -> Unit) {
    val tokens = vm.festivalTokens()
    val claimed = vm.festivalClaimed()
    val goal = Rules.FESTIVAL_GOAL
    val c = festColor(f)
    val stat = STAT_GEN.getValue(f.stat)
    Section("${f.emoji} ${f.name.get(RU)}")
    Small(
        tr("До ${endDay(f, true)}: ритуал — 1 ${f.token}, ${f.quest.ru.lowercase()} — 3. Собери $goal ${f.tokens.ru} — получишь легендарную вещь.",
            "Until ${endDay(f, false)}: a ritual is 1 ${f.token}, a ${f.quest.en.lowercase()} is 3. Collect $goal ${f.tokens.en} for a legendary item."),
        Modifier.padding(horizontal = 20.dp),
    )
    Spacer(Modifier.height(6.dp))
    val done = Rules.questDoneOn(vm.state, q.id, vm.today)
    var menu by remember(q.id) { mutableStateOf(false) }
    Box {
        DeedRow(q.emoji, q.title.get(RU), "${f.quest.get(RU)} · ${f.token}×3", q.xp, done, c, { vm.tickQuest(q) }, { menu = true })
        DropdownMenu(menu, { menu = false }) {
            if (!done) DropdownMenuItem(text = { Text(tr("Отметить с фото (100% опыта)", "Tick with a photo (100% XP)")) }, onClick = {
                menu = false; onPhoto()
            }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) })
        }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), border = c.copy(alpha = 0.5f), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(festItemEmoji(f), fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Body(f.itemName.get(RU), weight = FontWeight.SemiBold)
                Small(tr("Легендарная вещь: +10% ${stat.ru}", "Legendary item: +10% ${stat.en}"))
            }
            Text("${f.token} ${tokens.coerceAtMost(goal)}/$goal", color = c, fontSize = 11.sp, fontFamily = Pixel)
        }
        Spacer(Modifier.height(8.dp))
        Bar(tokens.toFloat() / goal, c)
        if (!claimed && tokens >= goal) {
            Spacer(Modifier.height(10.dp))
            PixelButton(tr("ЗАБРАТЬ НАГРАДУ", "CLAIM THE REWARD"), { vm.claimFestival() }, Modifier.fillMaxWidth(), color = c)
        } else if (claimed) {
            Spacer(Modifier.height(6.dp))
            Small(tr("Награда получена — загляни в снаряжение героя.", "Reward received — check your hero's gear."), color = Green)
        }
    }
}

/** Between festivals: which one comes next and when (shown in the last two weeks before it). */
@Composable
private fun UpcomingFestival(vm: Vm) {
    val (f, start) = vm.nextFestival()
    val days = java.time.temporal.ChronoUnit.DAYS.between(vm.today, start)
    if (days > 14) return
    val c = festColor(f)
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), border = c.copy(alpha = 0.35f), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.emoji, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Body(tr("Скоро: ${f.name.ru}", "Coming soon: ${f.name.en}"), weight = FontWeight.SemiBold)
                Small(tr(
                    if (days == 1L) "Начнётся завтра, 20-го. Задание в день и ${f.tokens.ru} для легендарной вещи." else "Через $days дн., 20-го. Задание в день и ${f.tokens.ru} для легендарной вещи.",
                    if (days == 1L) "Starts tomorrow, on the 20th. A quest a day and ${f.tokens.en} for a legendary item." else "In $days days, on the 20th. A quest a day and ${f.tokens.en} for a legendary item.",
                ))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeedRow(emoji: String, title: String, subtitle: String, xp: Int, done: Boolean, color: Color, onTick: () -> Unit, onLong: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(shape)
            .background(if (done) color.copy(alpha = 0.12f) else Panel).border(1.dp, if (done) color.copy(alpha = 0.6f) else Line, shape)
            .combinedClickable(onClick = { if (!done) onTick() }, onLongClick = onLong).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(title, weight = FontWeight.SemiBold, color = if (done) Muted else Ink)
            Small(subtitle)
        }
        Spacer(Modifier.width(8.dp))
        if (done) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color(0xFF071018))
            }
        } else {
            Box(Modifier.size(34.dp).clip(CircleShape).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center) {
                Text("+$xp", color = color, fontSize = 8.sp, fontFamily = Pixel)
            }
        }
    }
}

@Composable
fun AddRitualDialog(vm: Vm, onClose: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("⭐") }
    var stats by remember { mutableStateOf(listOf(Stat.CRA)) }
    var custom by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp).clip(RoundedCornerShape(22.dp)).background(Bg).border(1.dp, Line, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            H1(tr("Новый ритуал", "New ritual"))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(tr("Готовые", "Ready-made"), !custom, { custom = false })
                Chip(tr("Свой", "My own"), custom, { custom = true })
            }
            Spacer(Modifier.height(12.dp))
            if (!custom) {
                val have = vm.state.rituals.filter { !it.archived }.map { it.title }.toSet()
                var only by remember { mutableStateOf<Stat?>(null) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(tr("Все", "All"), only == null, { only = null })
                    Stat.entries.forEach { st -> Chip(look(st).emoji + " " + look(st).name, only == st, { only = st }, look(st).color) }
                }
                Spacer(Modifier.height(10.dp))
                Content.TEMPLATES.filter { it.title.get(RU) !in have && (only == null || only in it.stats) }.forEach { t ->
                    TemplateRow(t, false) { vm.addTemplate(t); onClose() }
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                SvField(title, { title = it.take(40) }, tr("Что делаем каждый день", "What you do every day"))
                Spacer(Modifier.height(10.dp))
                SvField(emoji, { emoji = it.take(2) }, tr("Значок (эмодзи)", "Icon (emoji)"))
                Spacer(Modifier.height(12.dp))
                Small(tr("Что прокачивает (1–2):", "What it levels up (1–2):"))
                Spacer(Modifier.height(6.dp))
                Stat.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        row.forEach { st ->
                            Chip(look(st).emoji + " " + look(st).name, st in stats, {
                                stats = if (st in stats) (stats - st).ifEmpty { stats } else (stats + st).takeLast(2)
                            }, look(st).color)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                PixelButton(tr("ДОБАВИТЬ", "ADD"), { vm.addRitual(title, emoji, stats, 20); onClose() }, Modifier.fillMaxWidth(), enabled = title.isNotBlank())
            }
        }
    }
}
