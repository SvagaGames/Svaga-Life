package com.svaga.life

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.svaga.life.core.Boss
import com.svaga.life.core.Content
import com.svaga.life.core.Item
import com.svaga.life.core.Rarity
import com.svaga.life.core.Rules
import com.svaga.life.core.Slot
import com.svaga.life.core.Stat

fun rarityColor(r: Rarity) = when (r) {
    Rarity.COMMON -> Color(0xFFB8C0CC)
    Rarity.RARE -> Color(0xFF4F9BFF)
    Rarity.EPIC -> Color(0xFFB98BFF)
    Rarity.LEGENDARY -> Gold
}

fun rarityName(r: Rarity) = when (r) {
    Rarity.COMMON -> tr("обычный", "common")
    Rarity.RARE -> tr("редкий", "rare")
    Rarity.EPIC -> tr("эпический", "epic")
    Rarity.LEGENDARY -> tr("легендарный", "legendary")
}

fun slotName(s: Slot) = when (s) {
    Slot.HEAD -> tr("Голова", "Head")
    Slot.BODY -> tr("Тело", "Body")
    Slot.WEAPON -> tr("Оружие", "Weapon")
    Slot.SHIELD -> tr("Щит", "Shield")
    Slot.AMULET -> tr("Амулет", "Amulet")
    Slot.PET -> tr("Питомец", "Pet")
}

// ======================= Bosses =======================

@Composable
fun BossesScreen(vm: Vm) {
    val s = vm.state
    var adding by remember { mutableStateOf(false) }
    val active = s.bosses.filter { it.defeatedAt == null }
    val beaten = s.bosses.filter { it.defeatedAt != null }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        H1(tr("БОССЫ", "BOSSES"), Modifier.padding(16.dp))
        Dialogue(tr(
            "Большая цель — это босс. Каждое дело в его характеристике бьёт его на столько, сколько дало опыта. Победишь — получишь сундуки.",
            "A big goal is a boss. Every deed in its stat hits it for the XP it gave. Beat it and you get chests.",
        ), Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))
        active.forEach { b -> BossCard(vm, b) }
        if (active.size < Rules.MAX_ACTIVE_BOSSES) {
            Spacer(Modifier.height(8.dp))
            PixelButton(tr("+ ВЫЗВАТЬ БОССА", "+ SUMMON A BOSS"), { adding = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Red)
        }
        PartySection(vm)
        if (beaten.isNotEmpty()) {
            Section(tr("Повержены", "Defeated"))
            beaten.reversed().forEach { b ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.emoji, fontSize = 20.sp, modifier = Modifier.width(34.dp))
                    Body(b.title, Modifier.weight(1f), size = 14.sp, color = Muted)
                    Text("🏆", fontSize = 16.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (adding) AddBossDialog(vm) { adding = false }
}

@Composable
private fun BossCard(vm: Vm, b: Boss) {
    val dmg = Rules.bossDamage(vm.state, b)
    val left = (b.hp - dmg).coerceAtLeast(0)
    val dead = left == 0
    val color = b.stat?.let { look(it).color } ?: Red
    val shake by rememberInfiniteTransition(label = "boss").animateFloat(-3f, 3f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Panel))).border(1.5.dp, color.copy(alpha = 0.7f), shape).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.emoji, fontSize = 44.sp, modifier = Modifier.graphicsLayer { translationX = if (dead) 0f else shake; rotationZ = if (dead) 90f else 0f })
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Body(b.title, weight = FontWeight.Bold)
                Small(b.stat?.let { look(it).emoji + " " + look(it).name } ?: tr("Любые дела", "Any deeds"))
            }
            Small("⋯", Modifier.clickable { menu = !menu }.padding(8.dp), color = Ink)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HP", color = Red, fontSize = 10.sp, fontFamily = Pixel)
            Spacer(Modifier.width(8.dp))
            Bar(left.toFloat() / b.hp, Red, Modifier.weight(1f), height = 12.dp)
            Spacer(Modifier.width(8.dp))
            Text("$left/${b.hp}", color = Ink, fontSize = 9.sp, fontFamily = Pixel)
        }
        Spacer(Modifier.height(6.dp))
        Small(tr("Сундуков за победу: ${Rules.chestsFor(b.hp)} · золото: ${b.hp / 10}", "Chests for the win: ${Rules.chestsFor(b.hp)} · gold: ${b.hp / 10}"))
        if (dead) {
            Spacer(Modifier.height(10.dp))
            PixelButton(tr("ДОБИТЬ И ЗАБРАТЬ НАГРАДУ", "FINISH IT AND CLAIM"), { vm.defeatBoss(b) }, Modifier.fillMaxWidth(), color = Gold)
        }
        if (menu) {
            Spacer(Modifier.height(8.dp))
            Small(tr("Отступить (босс исчезнет, урон пропадёт)", "Retreat (the boss and its damage are gone)"), Modifier.clickable { menu = false; vm.dropBoss(b) }.padding(6.dp), color = Red)
        }
    }
}

@Composable
private fun AddBossDialog(vm: Vm, onClose: () -> Unit) {
    var custom by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("👹") }
    var stat by remember { mutableStateOf<Stat?>(Stat.CRA) }
    var size by remember { mutableIntStateOf(1) }
    val sizes = listOf(500, 1500, 5000)
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(22.dp)).background(Bg).border(1.dp, Line, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            H1(tr("Новый босс", "New boss"))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(tr("Готовые", "Ready-made"), !custom, { custom = false })
                Chip(tr("Своя цель", "My goal"), custom, { custom = true })
            }
            Spacer(Modifier.height(12.dp))
            if (!custom) {
                Content.BOSSES.forEach { t ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape).background(Panel).border(1.dp, Line, shape)
                            .clickable { vm.addBoss(t.title.get(RU), t.emoji, t.stat, t.hp); onClose() }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.emoji, fontSize = 26.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Body(t.title.get(RU), size = 14.sp, weight = FontWeight.SemiBold)
                            Small((t.stat?.let { look(it).emoji + " " + look(it).name } ?: "") + " · ${t.hp} HP")
                        }
                    }
                }
            } else {
                SvField(title, { title = it.take(50) }, tr("Цель (например, «Сдать сессию»)", "Goal (e.g. \"Pass the exams\")"))
                Spacer(Modifier.height(8.dp))
                SvField(emoji, { emoji = it.take(2) }, tr("Облик босса (эмодзи)", "Boss look (emoji)"))
                Spacer(Modifier.height(12.dp))
                Small(tr("Чем бить:", "What hits it:"))
                Spacer(Modifier.height(6.dp))
                (listOf<Stat?>(null) + Stat.entries).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        row.forEach { st ->
                            Chip(st?.let { look(it).emoji + " " + look(it).name } ?: tr("✨ Всё", "✨ All"), stat == st, { stat = st }, st?.let { look(it).color } ?: Cyan)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Small(tr("Размер:", "Size:"))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(tr("Малый", "Small"), tr("Средний", "Medium"), tr("Огромный", "Huge")).forEachIndexed { i, n ->
                        Chip("$n · ${sizes[i]}", size == i, { size = i }, Red)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Small(tr("Примерно: малый — неделя, средний — месяц, огромный — сезон.", "Roughly: small — a week, medium — a month, huge — a season."))
                Spacer(Modifier.height(14.dp))
                PixelButton(tr("ВЫЗВАТЬ", "SUMMON"), { vm.addBoss(title, emoji, stat, sizes[size]); onClose() }, Modifier.fillMaxWidth(), color = Red, enabled = title.isNotBlank())
            }
        }
    }
}

// ======================= Gear (on the Hero screen) =======================

@Composable
fun GearSection(vm: Vm) {
    val s = vm.state
    var picking by remember { mutableStateOf<Slot?>(null) }
    Section(tr("Снаряжение", "Gear"))
    if (s.chests > 0) {
        PixelButton(tr("🎁 ОТКРЫТЬ СУНДУК (${s.chests})", "🎁 OPEN A CHEST (${s.chests})"), { vm.openChest() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Gold)
        Spacer(Modifier.height(8.dp))
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 10.dp) {
        // pets live in the Home tab now; the old pet slot shows only if something is in it
        Slot.entries.filter { it != Slot.PET || s.items.any { i -> i.slot == Slot.PET } }.forEach { slot ->
            val worn = s.equipped[slot]?.let { id -> s.items.firstOrNull { it.id == id } }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { picking = slot }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Content.ITEM_EMOJI.getValue(slot), fontSize = 20.sp, modifier = Modifier.width(34.dp))
                Column(Modifier.weight(1f)) {
                    Small(slotName(slot))
                    if (worn != null) Body(itemName(worn), color = rarityColor(worn.rarity), size = 14.sp, weight = FontWeight.SemiBold)
                    else Body("—", color = Muted, size = 14.sp)
                }
                if (worn != null) Text("+${worn.rarity.bonus}% ${look(worn.stat).emoji}", color = rarityColor(worn.rarity), fontSize = 9.sp, fontFamily = Pixel)
            }
        }
    }
    val bonus = com.svaga.life.core.Home.bonus(s).filterValues { it > 0 }
    if (bonus.isNotEmpty()) Small(
        tr("Бонус к опыту (снаряжение, питомец, дом): ", "XP bonus (gear, pet, home): ") + bonus.entries.joinToString("  ") { "${look(it.key).emoji} +${it.value}%" },
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
    // the forge: three of a kind melt into one better item
    val melt = com.svaga.life.core.Rarity.entries.dropLast(1).firstOrNull { r -> s.items.count { it.rarity == r && s.equipped[it.slot] != it.id } >= 3 }
    if (melt != null) {
        PixelButton(
            tr("⚒ КУЗНИЦА: 3 × ${rarityName(melt).uppercase()} → 1 ЛУЧШЕ", "⚒ FORGE: 3 × ${rarityName(melt).uppercase()} → 1 BETTER"),
            { vm.forge(melt) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), color = Cyan, filled = false,
        )
    }
    if (s.items.isEmpty() && s.chests == 0) Small(tr("Сундук даётся за каждый новый уровень и за побеждённых боссов.", "You get a chest for every new level and every defeated boss."), Modifier.padding(horizontal = 20.dp, vertical = 6.dp))

    picking?.let { slot -> SlotDialog(vm, slot) { picking = null } }
    vm.lastLoot?.let { LootDialog(it) { vm.lastLoot = null } }
}

@Composable
private fun SlotDialog(vm: Vm, slot: Slot, onClose: () -> Unit) {
    val s = vm.state
    val list = s.items.filter { it.slot == slot }.sortedByDescending { it.rarity.ordinal }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(22.dp)).background(Bg).border(1.dp, Line, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            H1(slotName(slot))
            Spacer(Modifier.height(12.dp))
            if (list.isEmpty()) Small(tr("Пока пусто — открывай сундуки.", "Empty so far — open chests."))
            list.forEach { i ->
                val worn = s.equipped[slot] == i.id
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape).background(if (worn) rarityColor(i.rarity).copy(alpha = 0.14f) else Panel)
                        .border(1.dp, if (worn) rarityColor(i.rarity) else Line, shape).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Body(itemName(i), color = rarityColor(i.rarity), size = 14.sp, weight = FontWeight.SemiBold)
                        Small("${rarityName(i.rarity)} · +${i.rarity.bonus}% ${look(i.stat).emoji} ${look(i.stat).name}")
                    }
                    if (worn) Small(tr("снять", "take off"), Modifier.clickable { vm.unequip(slot) }.padding(6.dp), color = Cyan)
                    else {
                        Small(tr("надеть", "wear"), Modifier.clickable { vm.equip(i) }.padding(6.dp), color = Cyan)
                        Small("🪙${i.rarity.bonus * 10}", Modifier.clickable { vm.sell(i) }.padding(6.dp), color = Gold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Small(tr("🪙 — продать за золото.", "🪙 — sell for gold."))
        }
    }
}

@Composable
private fun LootDialog(i: Item, onClose: () -> Unit) {
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(0.4f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "g")
    val c = rarityColor(i.rarity)
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF0E1A3A)).border(2.dp, c, RoundedCornerShape(22.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("СУНДУК ОТКРЫТ!", "CHEST OPENED!"), color = c, fontSize = 14.sp, fontFamily = Pixel)
            Spacer(Modifier.height(16.dp))
            Text(Content.ITEM_EMOJI.getValue(i.slot), fontSize = 64.sp, modifier = Modifier.graphicsLayer { alpha = 0.6f + 0.4f * glow; scaleX = 0.9f + 0.1f * glow; scaleY = 0.9f + 0.1f * glow })
            Spacer(Modifier.height(10.dp))
            Body(itemName(i), color = c, size = 18.sp, weight = FontWeight.Bold, align = TextAlign.Center)
            Small(rarityName(i.rarity) + " · " + slotName(i.slot))
            Spacer(Modifier.height(6.dp))
            Body("+${i.rarity.bonus}% ${tr("опыта", "XP")}: ${look(i.stat).emoji} ${look(i.stat).name}", color = Ink, size = 14.sp)
            Spacer(Modifier.height(18.dp))
            PixelButton(tr("ЗАБРАТЬ", "TAKE"), onClose, color = c)
        }
    }
}
