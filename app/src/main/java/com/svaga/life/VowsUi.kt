package com.svaga.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svaga.life.core.Vow
import com.svaga.life.core.Vows

private val Shield = Color(0xFFB98BFF)

/** "Holding on": bad habits being given up, with the day count, the next milestone and a daily check. */
@Composable
fun VowsSection(vm: Vm) {
    val s = vm.state
    val today = vm.today
    val vows = Vows.active(s)
    var adding by remember { mutableStateOf(false) }
    var slipping by remember { mutableStateOf<Vow?>(null) }
    LaunchedEffect(vows.map { it.id to Vows.days(it, today) }) { vows.forEach { vm.claimVow(it) } }

    Section(tr("🛡️ Держусь", "🛡️ Holding on"))
    if (vows.isEmpty()) {
        Small(
            tr("Отказываешься от вредной привычки? Добавь её сюда: каждый день без неё — Дух, а за 3, 7, 14, 30… 365 дней — золото и сундуки.",
                "Giving up a bad habit? Add it here: every day without it is Spirit, and 3, 7, 14, 30… 365 days bring gold and chests."),
            Modifier.padding(horizontal = 20.dp),
        )
    }
    vows.forEach { v ->
        val days = Vows.days(v, today)
        val next = Vows.nextMilestone(v, today)
        val prev = Vows.MILESTONES.map { it.first }.lastOrNull { it <= days } ?: 0
        val checked = Vows.checkedOn(s, v, today)
        var menu by remember(v.id) { mutableStateOf(false) }
        val shape = RoundedCornerShape(16.dp)
        Box {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(shape).background(Panel).border(1.dp, Line, shape)
                    .clickable { menu = true }.padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(v.emoji, fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Body(v.title, weight = FontWeight.SemiBold)
                        Small(
                            tr("$days ${dayWord(days)}", "$days ${if (days == 1) "day" else "days"}") +
                                (if (Vows.best(v, today) > days) tr(" · рекорд ${Vows.best(v, today)}", " · best ${Vows.best(v, today)}") else ""),
                            color = Shield,
                        )
                    }
                    if (checked) Small(tr("✓ сегодня", "✓ today"), color = Green)
                    else PixelButton(tr("ДЕРЖУСЬ", "HOLDING"), { vm.checkVow(v) }, color = Shield)
                }
                if (next != null) {
                    Spacer(Modifier.height(8.dp))
                    Bar((days - prev).toFloat() / (next - prev).coerceAtLeast(1), Shield)
                    Small(tr("До вехи $next ${dayWord(next)}: ещё ${next - days}", "Next milestone at $next days: ${next - days} to go"), Modifier.padding(top = 4.dp))
                } else {
                    Small(tr("Все вехи пройдены — ты легенда.", "Every milestone passed — you're a legend."), Modifier.padding(top = 6.dp), color = Gold)
                }
            }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(tr("Сорвался — начать заново", "Slipped — start again")) }, onClick = { menu = false; slipping = v })
                DropdownMenuItem(text = { Text(tr("Убрать", "Remove")) }, onClick = { menu = false; vm.archiveVow(v) })
            }
        }
    }
    if (vows.size < Vows.MAX_ACTIVE) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).clickable { adding = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, tint = Shield)
            Spacer(Modifier.width(6.dp))
            Body(tr("От чего отказываюсь", "What I'm giving up"), color = Shield)
        }
    }

    if (adding) AddVowDialog(vm) { adding = false }
    slipping?.let { v ->
        AlertDialog(
            onDismissRequest = { slipping = null },
            containerColor = Bg,
            title = { Text(tr("Сорвался?", "Slipped?"), color = Ink) },
            text = {
                Text(
                    tr("Ничего страшного — так бывает у всех. Счёт начнётся с сегодняшнего дня, а рекорд (${Vows.best(v, vm.today)} ${dayWord(Vows.best(v, vm.today))}) останется с тобой.",
                        "That's fine — it happens to everyone. The count starts again today, and your record (${Vows.best(v, vm.today)} days) stays with you."),
                    color = Muted,
                )
            },
            confirmButton = { TextButton({ vm.slipVow(v); slipping = null }) { Text(tr("Начать заново", "Start again"), color = Shield) } },
            dismissButton = { TextButton({ slipping = null }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
}

private fun dayWord(n: Int): String {
    val m10 = n % 10
    val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> "день"
        m10 in 2..4 && m100 !in 12..14 -> "дня"
        else -> "дней"
    }
}

@Composable
private fun AddVowDialog(vm: Vm, onClose: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🛡️") }
    val taken = Vows.active(vm.state).map { it.title }.toSet()
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Bg,
        title = { Text(tr("От чего отказываешься?", "What are you giving up?"), color = Ink) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Vows.TEMPLATES.filter { it.title.get(RU) !in taken }.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.addVow(t.title.get(RU), t.emoji); onClose() }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.emoji, fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Body(t.title.get(RU))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Small(tr("Или своё:", "Or your own:"))
                Spacer(Modifier.height(6.dp))
                SvField(title, { title = it.take(40) }, tr("Например: без сериалов до ночи", "E.g. no late-night series"))
                Spacer(Modifier.height(8.dp))
                SvField(emoji, { emoji = it.take(2) }, tr("Значок (эмодзи)", "Icon (emoji)"))
            }
        },
        confirmButton = {
            TextButton({ vm.addVow(title, emoji); onClose() }, enabled = title.isNotBlank()) { Text(tr("Добавить", "Add"), color = Shield) }
        },
        dismissButton = { TextButton(onClose) { Text(tr("Отмена", "Cancel"), color = Muted) } },
    )
}
