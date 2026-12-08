package com.svaga.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svaga.life.core.HeroClass
import com.svaga.life.core.Newbie
import com.svaga.life.core.Prize
import com.svaga.life.core.Rules
import com.svaga.life.core.SeasonTrack
import com.svaga.life.core.Stat

fun prizeLine(p: Prize) = listOfNotNull(
    if (p.gold > 0) "🪙 ${p.gold}" else null,
    if (p.chests > 0) "🎁×${p.chests}" else null,
    if (p.eggs > 0) "🥚×${p.eggs}" else null,
    if (p.rareEggs > 0) tr("🌟 звёздное яйцо", "🌟 starry egg") else null,
).joinToString(" · ")

private fun newbieTask(g: Newbie.Goal) = when (g.kind) {
    "ritual" -> if (g.need == 1) tr("Выполни 1 ритуал", "Do 1 ritual") else tr("Выполни ${g.need} ритуала за день", "Do ${g.need} rituals in one day")
    "quest" -> if (g.need == 1) tr("Выполни 1 задание дня", "Complete 1 daily quest") else tr("Выполни ${g.need} задания дня за день", "Complete ${g.need} daily quests in one day")
    "focus" -> tr("Проведи одну фокус-сессию", "Do one focus session")
    else -> tr("Сделай ${g.need} любых дела за день", "Do any ${g.need} deeds in one day")
}

private fun newbieHint(g: Newbie.Goal) = when (g.day) {
    1 -> tr("Начни с самого лёгкого ритуала — стакан воды тоже считается.", "Start with the easiest ritual — a glass of water counts too.")
    2 -> tr("Два маленьких дела — и сундук со снаряжением твой.", "Two small deeds and a chest of gear is yours.")
    3 -> tr("Задания дня — внизу списка, их три. Хватит одного.", "Daily quests are below the rituals, three of them. One is enough.")
    4 -> tr("Из яйца вылупится питомец — он будет расти вместе с тобой.", "A pet hatches from the egg and grows with you.")
    5 -> tr("Кнопка «Фокус-сессия» внизу экрана: от 15 минут без отвлечений.", "The Focus session button is at the bottom: 15+ minutes without distractions.")
    6 -> tr("Задания каждый день новые: выбери два самых удобных.", "Quests change every day: pick the two easiest.")
    else -> tr("Последний день недели! Звёздное яйцо — питомец, которого у тебя ещё нет.", "The last day of the week! A starry egg hatches a pet you don't have yet.")
}

/** The newcomer's first week on the Day screen: today's small goal, its reward and a nudge to turn on reminders. */
@Composable
fun NewbieCard(vm: Vm) {
    val s = vm.state
    val g = Newbie.current(s, vm.today) ?: return
    val ctx = LocalContext.current
    var remind by remember { mutableStateOf(Reminders.enabled(ctx)) }
    val prog = Newbie.progress(s, g).coerceAtMost(g.need)
    val ready = Newbie.ready(s, vm.today, g)
    Spacer(Modifier.height(12.dp))
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), border = Green.copy(alpha = 0.6f), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🐣", fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("НЕДЕЛЯ НОВИЧКА · ДЕНЬ ${g.day} ИЗ 7", "NEWCOMER WEEK · DAY ${g.day} OF 7"), color = Green, fontSize = 9.sp, fontFamily = Pixel)
                Spacer(Modifier.height(4.dp))
                Body(newbieTask(g), weight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Small(newbieHint(g))
        Spacer(Modifier.height(8.dp))
        // seven dots: taken, today, ahead
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Newbie.GOALS.forEach { x ->
                val c = when {
                    Newbie.claimed(s, x) -> Green
                    x.day == g.day -> Gold
                    else -> Line
                }
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(c))
            }
            Spacer(Modifier.weight(1f))
            Text("$prog / ${g.need}", color = Ink, fontSize = 10.sp, fontFamily = Pixel)
        }
        Spacer(Modifier.height(10.dp))
        PixelButton(
            tr("ЗАБРАТЬ: ", "CLAIM: ") + prizeLine(g.prize), { vm.claimNewbie(g.day) },
            Modifier.fillMaxWidth(), color = Green, enabled = ready,
        )
        if (!remind) {
            Spacer(Modifier.height(8.dp))
            Small(
                tr("🔔 Напоминать в 19:00, если что-то осталось", "🔔 Remind me at 19:00 if something is left"),
                Modifier.clip(RoundedCornerShape(10.dp)).clickable { Reminders.set(ctx, true, 19); remind = true }.padding(vertical = 4.dp),
                color = Cyan,
            )
        }
    }
}

/** My season track: steps opened by experience this season, each with a prize. Shown even without friends. */
@Composable
fun SeasonTrackCard(vm: Vm) {
    val s = vm.state
    val today = vm.today
    val xp = SeasonTrack.xp(s, today)
    val next = SeasonTrack.MARKS.firstOrNull { it.xp > xp }
    val prev = SeasonTrack.MARKS.lastOrNull { it.xp <= xp }?.xp ?: 0
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), border = Fox.copy(alpha = 0.5f), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Body(tr("🎖️ Сезонный путь", "🎖️ Season track"), Modifier.weight(1f), weight = FontWeight.SemiBold)
            Text("$xp", color = Gold, fontSize = 11.sp, fontFamily = Pixel)
        }
        Small(
            if (next != null) tr("До ступени ${SeasonTrack.MARKS.indexOf(next) + 1}: ещё ${next.xp - xp} опыта", "To step ${SeasonTrack.MARKS.indexOf(next) + 1}: ${next.xp - xp} XP to go")
            else tr("Все ступени сезона пройдены!", "Every step of the season is done!"),
        )
        Spacer(Modifier.height(8.dp))
        Bar(if (next == null) 1f else (xp - prev).toFloat() / (next.xp - prev), Fox)
        Spacer(Modifier.height(8.dp))
        SeasonTrack.MARKS.forEachIndexed { i, m ->
            val got = SeasonTrack.claimed(s, today, i)
            val ready = SeasonTrack.ready(s, today, i)
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (got) "✅" else if (ready) "🎁" else "🔒", fontSize = 14.sp, modifier = Modifier.width(26.dp))
                Small("${m.xp}", Modifier.width(54.dp), color = if (xp >= m.xp) Ink else Muted)
                Body(prizeLine(m.prize), Modifier.weight(1f), size = 13.sp, color = if (got) Muted else Ink)
                if (ready) Text(
                    tr("ВЗЯТЬ", "TAKE"), color = Bg, fontSize = 9.sp, fontFamily = Pixel,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Gold).clickable { vm.claimSeasonMark(i) }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        Small(tr("Ступени обнуляются с новым сезоном.", "Steps reset with the new season."), Modifier.padding(top = 4.dp))
    }
}

/**
 * The class on the hero, drawn in the same 16x16 grid as the gear: a warrior's cape, a sage's pointed hat,
 * a master's tool belt, a bard's feather, a wanderer's bedroll and a keeper's halo.
 */
@Composable
fun ClassOverlay(cls: HeroClass?, modifier: Modifier = Modifier) {
    if (cls == null) return
    Canvas(modifier) {
        val cell = minOf(size.width, size.height) / 16f
        val ox = (size.width - cell * 16) / 2
        val oy = (size.height - cell * 16) / 2
        fun px(x: Int, y: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(w * cell, h * cell))
        when (cls) {
            HeroClass.WARRIOR -> {
                val red = Color(0xFFD8323C)
                px(2, 8, 2, 7, red); px(12, 8, 2, 7, red); px(2, 14, 1, 1, Color(0xFF8E1A22)); px(13, 14, 1, 1, Color(0xFF8E1A22))
            }
            HeroClass.SAGE -> {
                val blue = Color(0xFF4F6BFF)
                px(7, -3, 2, 1, blue); px(6, -2, 4, 1, blue); px(5, -1, 6, 1, blue); px(4, 0, 8, 1, Color(0xFF2E3FA8)); px(8, -2, 1, 1, Gold)
            }
            HeroClass.MASTER -> {
                px(3, 12, 10, 1, Color(0xFF7A4A22)); px(7, 12, 2, 1, Gold); px(11, 13, 1, 2, Color(0xFFB0B8C8))
            }
            HeroClass.BARD -> {
                px(12, -2, 1, 1, Color(0xFFFF7EC8)); px(12, -1, 2, 1, Color(0xFFFF7EC8)); px(13, 0, 1, 2, Color(0xFF3DDC84))
            }
            HeroClass.WANDERER -> {
                val brown = Color(0xFF9A6B3A)
                px(0, 8, 3, 3, brown); px(0, 8, 3, 1, Color(0xFF6B4624)); px(3, 9, 1, 4, Color(0xFF6B4624))
            }
            HeroClass.KEEPER -> {
                val gold = Gold.copy(alpha = 0.85f)
                px(5, -2, 6, 1, gold); px(4, -1, 1, 1, gold); px(11, -1, 1, 1, gold)
            }
        }
    }
}

fun classEmoji(c: HeroClass) = when (c) {
    HeroClass.WARRIOR -> "⚔️"
    HeroClass.SAGE -> "🔮"
    HeroClass.MASTER -> "🛠️"
    HeroClass.BARD -> "🪶"
    HeroClass.WANDERER -> "🧭"
    HeroClass.KEEPER -> "🕯️"
}

private fun partName(code: String) = when (code) {
    "class" -> tr("класс", "class")
    "gear" -> tr("снаряжение", "gear")
    "skills" -> tr("навыки", "skills")
    "pet" -> tr("питомец", "pet")
    else -> tr("дом", "home")
}

/** Where each stat's experience bonus comes from, and the shared cap. */
@Composable
fun BonusCard(vm: Vm) {
    val s = vm.state
    Section(tr("Бонусы опыта", "XP bonuses"))
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
        Stat.entries.forEach { st ->
            val parts = Rules.bonusParts(s, st)
            val raw = parts.sumOf { it.second }
            val total = Rules.totalBonus(s, st)
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(look(st).emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                Column(Modifier.weight(1f)) {
                    Body(look(st).name, size = 14.sp, weight = FontWeight.SemiBold)
                    Small(if (parts.isEmpty()) tr("пока без бонусов", "no bonuses yet") else parts.joinToString(" · ") { partName(it.first) + " +" + it.second + "%" })
                }
                Text(
                    "+$total%" + if (raw > total) " ⛔" else "", color = if (total > 0) look(st).color else Muted,
                    fontSize = 11.sp, fontFamily = Pixel,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Small(tr(
            "Все бонусы вместе — не больше +${Rules.MAX_BONUS}% к характеристике: главное всё равно дела. ⛔ — упёрлись в предел, лишнее лучше вложить в другую сторону.",
            "All bonuses together are capped at +${Rules.MAX_BONUS}% per stat: deeds still matter most. ⛔ means the cap is reached — spend the rest elsewhere.",
        ))
    }
}

/** Chapter 7 on the map: waits for Spring Awakening, then runs like the others. */
@Composable
fun Chapter7Card(vm: Vm, stepName: (String) -> String) {
    val s = vm.state
    if ("chapter6" !in s.granted) return
    val open = Rules.chapterOpen(7, s, vm.today)
    val claimed = "chapter7" in s.granted
    val shape = RoundedCornerShape(18.dp)
    val green = Color(0xFF3DDC84)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(shape)
            .background(Brush.linearGradient(listOf(green.copy(alpha = if (open) 0.28f else 0.1f), Panel)))
            .border(1.dp, if (open && !claimed) green else Line, shape).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🪶", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Body(tr("Тридевятое царство", "The Thrice-Nine Kingdom"), weight = FontWeight.Bold, color = if (open) Ink else Muted)
                Small(tr("все шесть сторон · босс: Марена-Зима", "all six sides · boss: Marena the Winter"))
            }
            if (claimed) Text("✅", fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        when {
            claimed -> Small(tr("Ярило проснулся, весна пришла в Тридевятое царство.", "Yarilo is awake, spring has come to the Thrice-Nine Kingdom."), color = Green)
            !open -> {
                val days = java.time.temporal.ChronoUnit.DAYS.between(vm.today, Rules.CHAPTER7_OPENS)
                Small(tr(
                    "Дорогу сторожит Марена-Зима. Глава откроется 20 марта, вместе с Весенним пробуждением — через $days дн.",
                    "Marena the Winter guards the road. The chapter opens on 20 March with Spring Awakening, in $days days.",
                ))
            }
            else -> {
                val steps = Rules.chapter(7, s)
                Text(tr("ГЛАВА 7 · ТРИДЕВЯТОЕ ЦАРСТВО", "CHAPTER 7 · THE THRICE-NINE KINGDOM"), color = Gold, fontSize = 9.sp, fontFamily = Pixel)
                Spacer(Modifier.height(8.dp))
                steps.forEach { st ->
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (st.done) "✅" else "⬜", fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp))
                        Body(stepName(st.code), size = 14.sp, color = if (st.done) Muted else Ink)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PixelButton(
                    tr("ЗАБРАТЬ НАГРАДУ · +${Rules.chapterXp(7)} · 🎁 · 🌞", "CLAIM REWARD · +${Rules.chapterXp(7)} · 🎁 · 🌞"), { vm.claimChapter(7) },
                    Modifier.fillMaxWidth(), color = Gold, enabled = steps.all { it.done },
                )
            }
        }
    }
}
