package com.svaga.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.svaga.life.core.Content
import androidx.compose.ui.graphics.Color
import com.svaga.life.core.EventKind
import com.svaga.life.core.Events
import com.svaga.life.core.HeroClass
import com.svaga.life.core.Rules
import com.svaga.life.core.Skills
import com.svaga.life.core.Stat
import com.svaga.life.core.Travel

// ======================= Skill tree =======================

/** Every stat has three branches of three ranks; a new stat level gives a skill point in that stat. */
@Composable
fun SkillsScreen(vm: Vm, onClose: () -> Unit) {
    val s = vm.state
    var confirmReset by remember { mutableStateOf<Stat?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("НАВЫКИ", "SKILLS"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Dialogue(
            tr("Каждый новый уровень характеристики — очко навыка в ней. Ранги стоят 1, 2 и 3 очка. Опыт, золото или криты — выбирай сам!",
                "Every new stat level gives a skill point in it. Ranks cost 1, 2 and 3 points. Experience, gold or crits: your choice!"),
            Modifier.padding(horizontal = 16.dp),
        )
        Stat.entries.forEach { st ->
            val lk = look(st)
            val pts = Skills.points(s, st)
            Section(lk.emoji + " " + lk.name)
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), border = if (pts > 0) lk.color else null, padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Small(tr("Очки: ", "Points: ") + pts, Modifier.weight(1f), color = if (pts > 0) lk.color else Muted)
                    if (Skills.spent(s, st) > 0) Small(
                        tr("сбросить · ${Skills.RESET_COST} 🪙", "reset · ${Skills.RESET_COST} 🪙"),
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { confirmReset = st }.padding(4.dp),
                    )
                }
                Skills.of(st).forEach { b ->
                    val r = Skills.rank(s, b.id)
                    val cost = Skills.nextCost(s, b.id)
                    val can = Skills.canLearn(s, b.id)
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b.emoji, fontSize = 24.sp, modifier = Modifier.width(36.dp))
                        Column(Modifier.weight(1f)) {
                            Body(b.name.get(RU), weight = FontWeight.SemiBold, size = 14.sp)
                            Small(b.about.get(RU) + " · " + when (b.kind) {
                                "xp" -> "+${r * Skills.XP_PER_RANK}%"
                                "gold" -> "+${r * Skills.GOLD_PER_RANK}%"
                                else -> "+${r * Skills.CRIT_PER_RANK}%"
                            })
                            Row(Modifier.padding(top = 4.dp)) {
                                repeat(Skills.MAX_RANK) { i ->
                                    Box(Modifier.padding(end = 4.dp).size(width = 22.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i < r) lk.color else Line))
                                }
                            }
                        }
                        if (cost != null) PixelButton("+$cost", { vm.learnSkill(b.id) }, Modifier.width(64.dp), color = lk.color, enabled = can)
                        else Text("⭐", fontSize = 18.sp)
                    }
                }
            }
        }
    }
    confirmReset?.let { st ->
        Dialog(onDismissRequest = { confirmReset = null }) {
            Card(padding = 20.dp) {
                Body(tr("Сбросить навыки «${look(st).name}» за ${Skills.RESET_COST} золота? Очки вернутся.", "Reset ${look(st).name} skills for ${Skills.RESET_COST} gold? The points come back."))
                Spacer(Modifier.height(14.dp))
                Row {
                    PixelButton(tr("НЕТ", "NO"), { confirmReset = null }, Modifier.weight(1f), filled = false)
                    Spacer(Modifier.width(8.dp))
                    PixelButton(tr("ДА", "YES"), { vm.resetSkills(st); confirmReset = null }, Modifier.weight(1f), color = Gold, enabled = Rules.gold(s) >= Skills.RESET_COST)
                }
            }
        }
    }
}

// ======================= Random event of the day =======================

private fun kindName(k: EventKind) = when (k) {
    EventKind.WORLD -> tr("Событие мира", "World event")
    EventKind.PET -> tr("Питомец", "Pet")
    EventKind.HERO -> tr("Испытание героя", "Hero's trial")
    EventKind.SEASON -> tr("Сезонное событие", "Seasonal event")
    EventKind.RARE -> tr("Редкое событие", "Rare event")
}

private fun rarityTag(r: com.svaga.life.core.Rarity) = when (r) {
    com.svaga.life.core.Rarity.COMMON -> ""
    com.svaga.life.core.Rarity.RARE -> tr(" · РЕДКОЕ", " · RARE")
    com.svaga.life.core.Rarity.EPIC -> tr(" · ЭПИЧЕСКОЕ", " · EPIC")
    com.svaga.life.core.Rarity.LEGENDARY -> tr(" · ЛЕГЕНДАРНОЕ", " · LEGENDARY")
}

@Composable
fun DayEventCard(vm: Vm) {
    val e = vm.dayEvent() ?: return
    val s = vm.state
    val claimed = Events.claimed(s, vm.today)
    val prog = Events.progress(s, e, vm.today).coerceAtMost(e.need)
    val ready = Events.ready(s, e, vm.today)
    val accent = if (e.rarity != com.svaga.life.core.Rarity.COMMON) rarityColor(e.rarity) else if (e.kind == EventKind.PET) Fox else Cyan
    val shape = RoundedCornerShape(18.dp)
    Spacer(Modifier.height(12.dp))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), Panel))).border(1.dp, if (claimed) Line else accent, shape).padding(14.dp),
    ) {
        Text(kindName(e.kind).uppercase() + rarityTag(e.rarity), color = accent, fontSize = 9.sp, fontFamily = Pixel)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.emoji, fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Body(e.title.get(RU), weight = FontWeight.Bold)
                Small(e.text.get(RU))
            }
        }
        val reward = listOfNotNull(
            if (e.chests > 0) "🎁×${e.chests}" else null, if (e.eggs > 0) "🥚" else null, if (e.rareEggs > 0) "🌟🥚" else null,
            Content.eventItem(e.item)?.let { "✨ " + it.name.get(RU) },
            if (e.gold > 0) "${e.gold} 🪙" else null, if (e.xp > 0) "${e.xp} ${tr("опыта", "XP")}" else null,
        ).joinToString(" · ")
        Spacer(Modifier.height(8.dp))
        if (e.need > 0 && !claimed) {
            Bar(prog / e.need.toFloat(), accent, height = 6.dp)
            Spacer(Modifier.height(4.dp))
            Small("$prog / ${e.need}" + (e.stat?.let { " · " + look(it).emoji + " " + look(it).name } ?: ""))
            Spacer(Modifier.height(8.dp))
        }
        when {
            claimed -> Small(tr("✅ Награда получена. Завтра будет что-то новое.", "✅ Reward taken. Something new tomorrow."), color = Green)
            e.cost > 0 -> PixelButton(tr("КУПИТЬ · ${e.cost} 🪙 → $reward", "BUY · ${e.cost} 🪙 → $reward"), { vm.claimEvent() }, Modifier.fillMaxWidth(), color = accent, enabled = ready)
            else -> PixelButton(tr("ЗАБРАТЬ · $reward", "TAKE · $reward"), { vm.claimEvent() }, Modifier.fillMaxWidth(), color = accent, enabled = ready)
        }
    }
}

// ======================= Travel after the story =======================

@Composable
fun TravelSection(vm: Vm, lands: List<Pair<String, String>>) {
    val s = vm.state
    if (!Travel.open(s)) return
    Section(tr("🧭 Путешествия", "🧭 Travel"))
    Dialogue(
        tr("Туман побеждён, но шесть земель хранят ещё много тайных мест. Выбери землю — дела её характеристики приведут тебя к новому месту.",
            "The Fog is beaten, but the six lands still hide many secret places. Pick a land: deeds of its stat will lead you to a new place."),
        Modifier.padding(horizontal = 16.dp),
    )
    Small(tr("Найдено мест: ${Travel.foundTotal(s)} из 30", "Places found: ${Travel.foundTotal(s)} of 30"), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = Gold)
    val t = s.travel
    if (t != null) {
        val st = Stat.entries[t.land]
        val lk = look(st)
        val prog = Travel.progress(s).coerceAtMost(t.need)
        val next = Travel.PLACES[t.land][Travel.found(s, t.land)]
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), border = lk.color, padding = 14.dp) {
            Body(tr("В пути: ", "On the way: ") + lands[t.land].first + " " + lands[t.land].second, weight = FontWeight.Bold)
            Small(tr("Впереди: ", "Ahead: ") + "❔ " + tr("неизвестное место", "an unknown place"))
            Spacer(Modifier.height(8.dp))
            Bar(prog / t.need.toFloat(), lk.color, height = 6.dp)
            Spacer(Modifier.height(4.dp))
            Small("$prog / ${t.need} · ${lk.emoji} ${lk.name}")
            Spacer(Modifier.height(10.dp))
            if (prog >= t.need) PixelButton(tr("ДОЙТИ · ${next.emoji}", "ARRIVE · ${next.emoji}"), { vm.arriveTravel() }, Modifier.fillMaxWidth(), color = Gold)
            else Small(tr("отменить путь", "cancel the trip"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.cancelTravel() }.padding(4.dp))
        }
    }
    Stat.entries.forEachIndexed { i, st ->
        val lk = look(st)
        val found = Travel.found(s, i)
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lands[i].first, fontSize = 24.sp, modifier = Modifier.width(36.dp))
                Column(Modifier.weight(1f)) {
                    Body(lands[i].second, weight = FontWeight.SemiBold, size = 14.sp)
                    Small("$found / ${Travel.PLACES_PER_LAND} · " + tr("нужно дел: ", "deeds needed: ") + "${Travel.need(s, i)} ${lk.emoji}")
                }
                if (found >= Travel.PLACES_PER_LAND) Text("🏁", fontSize = 20.sp)
                else if (t == null) PixelButton(tr("В ПУТЬ", "GO"), { vm.startTravel(i) }, Modifier.width(92.dp), color = lk.color)
            }
            if (found > 0) {
                Spacer(Modifier.height(6.dp))
                Small(Travel.PLACES[i].take(found).joinToString("  ") { it.emoji + " " + it.name.get(RU) }, color = Ink)
            }
        }
    }
}

// ======================= A friend's hero =======================

private fun classTitle(code: String?) = HeroClass.of(code)?.let { className(it) }

@Composable
fun FriendDialog(vm: Vm) {
    val f = vm.friendCard ?: return
    Dialog(onDismissRequest = { vm.friendCard = null }) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Sprite(f.race ?: "fox", f.color, Modifier.size(96.dp))
                ClassOverlay(HeroClass.of(f.heroClass), Modifier.size(96.dp))
                f.petEmoji?.let { Text(it, fontSize = 28.sp, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 40.dp)) }
            }
            Spacer(Modifier.height(8.dp))
            H2(f.heroName)
            Small(f.displayName + " · " + tr("уровень ${f.level}", "level ${f.level}") + (classTitle(f.heroClass)?.let { " · $it" } ?: ""))
            f.title?.let { code -> Content.TITLES.firstOrNull { it.code == code } }?.let { t ->
                Spacer(Modifier.height(4.dp)); Body("${t.emoji} ${t.name.get(RU)}", color = Gold, size = 14.sp)
            }
            if (f.founder) { Spacer(Modifier.height(4.dp)); Small(tr("❄️ Основатель", "❄️ Founder"), color = Color(0xFF9FDBFF)) }
            f.petName?.let { Small(tr("Питомец: ", "Pet: ") + (f.petEmoji ?: "") + " " + it) }
            if (f.stats.isNotEmpty()) {
                StatRadar(Stat.entries.associateWith { f.stats[it] ?: 1 }, Modifier.fillMaxWidth().height(200.dp).padding(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat.entries.forEach { st -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(look(st).emoji, fontSize = 16.sp); Text("${f.stats[st] ?: 1}", color = look(st).color, fontSize = 10.sp, fontFamily = Pixel)
                    } }
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth(), padding = 12.dp) {
                listOf(
                    "📅" to tr("Дел сделано", "Deeds done") to f.deeds,
                    "🔥" to tr("Лучшая серия", "Best streak") to f.streak,
                    "🐉" to tr("Боссов побеждено", "Bosses beaten") to f.bosses,
                    "📖" to tr("Глав пройдено", "Chapters done") to f.chapters,
                    "🧭" to tr("Мест найдено", "Places found") to f.places,
                    "🌳" to tr("Рангов навыков", "Skill ranks") to f.ranks,
                ).forEach { (k, v) -> Row(Modifier.padding(vertical = 3.dp)) { Body(k.first + " " + k.second, Modifier.weight(1f), size = 14.sp); Body("$v", weight = FontWeight.Bold, size = 14.sp) } }
            }
            if (f.skills.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Small(tr("Навыки", "Skills"))
                Spacer(Modifier.height(4.dp))
                f.skills.entries.mapNotNull { (k, v) -> com.svaga.life.core.Skills.branch(k)?.let { it to v } }
                    .sortedByDescending { it.second }.take(8).forEach { (b, r) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Body(b.emoji + " " + b.name.get(RU), Modifier.weight(1f), size = 13.sp)
                            Text("★".repeat(r) + "☆".repeat(3 - r), color = look(b.stat).color, fontSize = 12.sp)
                        }
                    }
            }
            if (f.titles.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Small(tr("Титулы", "Titles"))
                Text(f.titles.mapNotNull { c -> Content.TITLES.firstOrNull { it.code == c }?.emoji }.joinToString(" "), fontSize = 22.sp)
            }
            Spacer(Modifier.height(14.dp))
            PixelButton(tr("ЗАКРЫТЬ", "CLOSE"), { vm.friendCard = null }, Modifier.fillMaxWidth(), filled = false)
        }
    }
}
