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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.svaga.life.core.Home
import com.svaga.life.core.Pet
import com.svaga.life.core.Rules

/** The hero's home: the house and its furniture, pets and eggs, and the weekly chest. */
@Composable
fun HomeScreen(vm: Vm) {
    val s = vm.state
    val gold = Rules.gold(s)
    var removing by remember { mutableStateOf<String?>(null) }
    var hatching by remember { mutableStateOf(false) }
    var hatchingRare by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ДОМ", "HOME"), Modifier.weight(1f))
            Text("🪙 $gold", color = Gold, fontSize = 13.sp, fontFamily = Pixel)
        }
        // ---------- the New Year tree with a gift a day ----------
        NewYearTreeCard(vm)
        Dialogue(
            when {
                s.pets.isEmpty() && s.eggs > 0 -> tr("Смотри, яйцо! Оно тёплое и шевелится. Давай высидим?", "Look, an egg! It's warm and wiggling. Shall we hatch it?")
                s.homeLevel == 0 -> tr("Пока у нас шалаш. Копи золото — построим хижину, а там и до замка недалеко!", "It's just a shelter for now. Save gold for a hut — and then on to a castle!")
                else -> tr("Дома хорошо. Каждая вещь здесь помогает тебе расти — и просто радует глаз.", "Home feels good. Everything here helps you grow — and is nice to look at.")
            },
            Modifier.padding(horizontal = 16.dp),
        )

        // ---------- the house ----------
        val lvl = Home.level(s)
        val next = Home.LEVELS.getOrNull(s.homeLevel + 1)
        Section(tr("Жилище", "Dwelling"))
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lvl.emoji, fontSize = 44.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Body(lvl.name.get(RU), weight = FontWeight.Bold, size = 18.sp)
                    Small(tr("Мест для вещей: ${s.furniture.size} из ${lvl.slots}", "Furniture slots: ${s.furniture.size} of ${lvl.slots}"))
                }
            }
            Spacer(Modifier.height(12.dp))
            Room(s.furniture, lvl.slots) { removing = it }
            if (next != null) {
                Spacer(Modifier.height(12.dp))
                PixelButton(
                    tr("ПОСТРОИТЬ: ${next.emoji} ${next.name.ru.uppercase()} · 🪙${next.cost}", "BUILD: ${next.emoji} ${next.name.en.uppercase()} · 🪙${next.cost}"),
                    { vm.upgradeHome() }, Modifier.fillMaxWidth(), color = Gold, enabled = gold >= next.cost,
                )
                Small(tr("Новый дом — ещё ${next.slots - lvl.slots} места для вещей.", "A new home gives ${next.slots - lvl.slots} more slots."), Modifier.padding(top = 6.dp))
            } else {
                Spacer(Modifier.height(8.dp))
                Small(tr("Это замок. Выше только звёзды!", "It's a castle. Only the stars are higher!"), color = Gold)
            }
        }

        // ---------- furniture shop ----------
        Section(tr("Мебельная лавка", "Furniture shop"))
        Column(Modifier.padding(horizontal = 16.dp)) {
            Home.FURNITURE.filter { it.code !in s.furniture }.forEach { f ->
                val can = gold >= f.cost && s.furniture.size < lvl.slots
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(Panel)
                        .border(1.dp, Line, RoundedCornerShape(14.dp)).clickable(enabled = can) { vm.placeFurniture(f.code) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(f.emoji, fontSize = 26.sp, modifier = Modifier.width(40.dp))
                    Column(Modifier.weight(1f)) {
                        Body(f.name.get(RU), weight = FontWeight.SemiBold, size = 14.sp)
                        Small(f.hint.get(RU))
                    }
                    Text("🪙${f.cost}", color = if (can) Gold else Muted, fontSize = 11.sp, fontFamily = Pixel)
                }
            }
            if (s.furniture.size >= lvl.slots) Small(tr("В доме нет места — построй дом побольше или убери что-нибудь.", "No room left — build a bigger home or take something out."), Modifier.padding(4.dp))
        }

        // ---------- pets ----------
        Section(tr("Питомцы", "Pets"))
        Column(Modifier.padding(horizontal = 16.dp)) {
            Card(Modifier.fillMaxWidth(), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val wob by rememberInfiniteTransition(label = "egg").animateFloat(-6f, 6f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "w")
                    Text("🥚", fontSize = 36.sp, modifier = Modifier.graphicsLayer { rotationZ = if (s.eggs > 0) wob else 0f; alpha = if (s.eggs > 0) 1f else 0.4f })
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Body(tr("Яиц: ${s.eggs}", "Eggs: ${s.eggs}"), weight = FontWeight.SemiBold)
                        Small(tr("Яйца дают побеждённые боссы, иногда сундуки и уровни ${Home.EGG_LEVELS.joinToString(", ")}.", "Eggs come from beaten bosses, sometimes chests, and levels ${Home.EGG_LEVELS.joinToString(", ")}."))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelButton(tr("ВЫСИДЕТЬ", "HATCH"), { hatching = true }, Modifier.weight(1f), color = Gold, enabled = s.eggs > 0)
                    PixelButton(tr("ЯЙЦО · 🪙${Home.EGG_PRICE}", "EGG · 🪙${Home.EGG_PRICE}"), { vm.buyEgg() }, Modifier.weight(1f), color = Muted, filled = false, enabled = gold >= Home.EGG_PRICE)
                }
            }
            if (s.rareEggs > 0) {
                Spacer(Modifier.height(8.dp))
                Card(Modifier.fillMaxWidth(), border = Gold, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌟", fontSize = 32.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Body(tr("Звёздных яиц: ${s.rareEggs}", "Starry eggs: ${s.rareEggs}"), weight = FontWeight.SemiBold, color = Gold)
                            Small(tr("Вылупится тот, кого у тебя ещё нет, — и сразу подростком.", "Hatches a pet you don't have yet, already a youngster."))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PixelButton(tr("ВЫСИДЕТЬ ЗВЁЗДНОЕ", "HATCH STARRY"), { hatchingRare = true }, Modifier.fillMaxWidth(), color = Gold)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (s.pets.isEmpty()) Small(tr("Питомец растёт вместе с тобой: каждое дело — его шаг. Спутник даёт бонус к своей характеристике.", "A pet grows with you: every deed is its step. Your companion boosts its stat."), Modifier.padding(4.dp))
            s.pets.forEach { p -> PetCard(vm, p) }
        }

        // ---------- weekly chest ----------
        Section(tr("Сундук недели", "Weekly chest"))
        val days = Home.activeDays(s, vm.today)
        val claimed = Home.weekClaimed(s, vm.today)
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (claimed) "✅" else "🎁", fontSize = 30.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Body(tr("Активных дней: ${days.coerceAtMost(7)} из ${Home.WEEK_DAYS}", "Active days: ${days.coerceAtMost(7)} of ${Home.WEEK_DAYS}"), weight = FontWeight.SemiBold)
                    Small(tr("Хотя бы одно дело в день, пять дней за неделю (пн–вс) — и сундук твой.", "At least one deed a day, five days in a week (Mon–Sun), and the chest is yours."))
                }
            }
            Spacer(Modifier.height(8.dp))
            Bar(days.toFloat() / Home.WEEK_DAYS, Gold)
            if (!claimed && days >= Home.WEEK_DAYS) {
                Spacer(Modifier.height(10.dp))
                PixelButton(tr("ЗАБРАТЬ СУНДУК", "CLAIM THE CHEST"), { vm.claimWeek() }, Modifier.fillMaxWidth(), color = Gold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    removing?.let { code ->
        val f = Home.furniture(code)
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = Bg,
            title = { Text("${f?.emoji} ${f?.name?.get(RU)}", color = Ink) },
            text = { Text((f?.hint?.get(RU) ?: "") + "\n\n" + tr("Убрать из дома? Вернётся половина цены: 🪙${(f?.cost ?: 0) / 2}.", "Take it out? You get half back: 🪙${(f?.cost ?: 0) / 2}."), color = Muted) },
            confirmButton = { TextButton({ vm.removeFurniture(code); removing = null }) { Text(tr("Убрать", "Take out"), color = Red) } },
            dismissButton = { TextButton({ removing = null }) { Text(tr("Оставить", "Keep"), color = Muted) } },
        )
    }
    if (hatching) HatchDialog(vm) { hatching = false }
    if (hatchingRare) HatchDialog(vm, rare = true) { hatchingRare = false }
    vm.newPet?.let { NewPetDialog(it, vm) { vm.newPet = null } }
}

/** The room: placed furniture on a warm floor, empty slots dashed. */
@Composable
private fun Room(placed: List<String>, slots: Int, onTap: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF2A1E16), Color(0xFF4A3424)))).border(1.dp, Line, shape).padding(10.dp),
    ) {
        (0 until slots).chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i ->
                    val code = placed.getOrNull(i)
                    val f = code?.let { Home.furniture(it) }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (f != null) Color(0x33FFD36A) else Color(0x14FFFFFF))
                            .border(1.dp, if (f != null) Gold.copy(alpha = 0.5f) else Line, RoundedCornerShape(12.dp))
                            .clickable(enabled = code != null) { code?.let(onTap) },
                        contentAlignment = Alignment.Center,
                    ) { Text(f?.emoji ?: "·", fontSize = if (f != null) 28.sp else 16.sp, color = Muted) }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PetCard(vm: Vm, p: Pet) {
    val s = vm.state
    val k = Home.kind(p.kind)
    val st = Home.stage(s, p)
    val nx = Home.nextStage(s, p)
    val active = s.activePet == p.id
    val lk = look(k.stat)
    val bob by rememberInfiniteTransition(label = "pet").animateFloat(0f, -5f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "b")
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(shape).background(if (active) lk.color.copy(alpha = 0.12f) else Panel)
            .border(1.dp, if (active) lk.color else Line, shape).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(k.emoji, fontSize = (30 + Home.STAGES.indexOf(st) * 4).sp, modifier = Modifier.graphicsLayer { translationY = if (active) bob else 0f })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Body(p.name, weight = FontWeight.Bold)
                Small("${k.name.get(RU)} · ${st.name.get(RU)} · +${st.bonus}% ${lk.emoji} ${lk.name}")
            }
            if (active) Text(tr("СПУТНИК", "BUDDY"), color = lk.color, fontSize = 8.sp, fontFamily = Pixel)
        }
        Spacer(Modifier.height(8.dp))
        if (nx != null) {
            val g = Home.growth(s, p)
            val from = st.from
            Bar((g - from).toFloat() / (nx.from - from), lk.color, height = 6.dp)
            Small(tr("До стадии «${nx.name.ru}»: ещё ${nx.from - g} дел", "To ${nx.name.en}: ${nx.from - g} more deeds"), Modifier.padding(top = 4.dp))
        } else Small(tr("Максимальная стадия!", "Fully grown!"), color = Gold)
        if (!active) {
            Spacer(Modifier.height(8.dp))
            PixelButton(tr("ВЗЯТЬ С СОБОЙ", "TAKE ALONG"), { vm.setActivePet(p.id) }, Modifier.fillMaxWidth(), color = lk.color, filled = false)
        }
    }
}

@Composable
private fun HatchDialog(vm: Vm, rare: Boolean = false, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Bg,
        title = { Text(tr("Высидеть яйцо", "Hatch an egg"), color = Ink) },
        text = {
            Column {
                Small(
                    if (rare) tr("Звёздное яйцо: питомец, которого у тебя ещё нет. Если есть все — любимец подрастёт на 50 дел.", "A starry egg: a pet you don't have yet. If you have them all, one grows by 50 deeds.")
                    else tr("Кто вылупится — сюрприз. Если такой питомец уже есть, он подрастёт на 15 дел.", "Who hatches is a surprise. If you already have that pet, it grows by 15 deeds instead."),
                )
                Spacer(Modifier.height(10.dp))
                SvField(name, { name = it.take(20) }, tr("Имя (можно потом)", "Name (optional)"))
            }
        },
        confirmButton = { TextButton({ if (rare) vm.hatchRareEgg(name) else vm.hatchEgg(name); onClose() }) { Text(tr("Высидеть!", "Hatch!"), color = Gold) } },
        dismissButton = { TextButton(onClose) { Text(tr("Отмена", "Cancel"), color = Muted) } },
    )
}

@Composable
private fun NewPetDialog(p: Pet, vm: Vm, onClose: () -> Unit) {
    val k = Home.kind(p.kind)
    val grow by rememberInfiniteTransition(label = "hatch").animateFloat(0.85f, 1.1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "g")
    val existed = vm.state.pets.count { it.kind == p.kind } == 1 && p.bonusDeeds > 0
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF1A1430)).border(2.dp, Gold, RoundedCornerShape(22.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (existed) tr("ПИТОМЕЦ ПОДРОС!", "YOUR PET GREW!") else tr("ВЫЛУПИЛСЯ!", "IT HATCHED!"), color = Gold, fontSize = 14.sp, fontFamily = Pixel)
            Spacer(Modifier.height(14.dp))
            Text(k.emoji, fontSize = 72.sp, modifier = Modifier.graphicsLayer { scaleX = grow; scaleY = grow })
            Spacer(Modifier.height(10.dp))
            Body(p.name, size = 20.sp, weight = FontWeight.Bold, align = TextAlign.Center)
            Small("${k.name.get(RU)} · ${look(k.stat).emoji} ${look(k.stat).name}")
            Spacer(Modifier.height(18.dp))
            PixelButton(tr("ПРИВЕТ!", "HELLO!"), onClose, color = Gold)
        }
    }
}
