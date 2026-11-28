package com.svaga.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.Instant

/** Bosses screen: one big boss for up to five friends. Each member's experience since joining is their damage. */
@Composable
fun PartySection(vm: Vm) {
    LaunchedEffect(vm.signedIn) { if (vm.signedIn) vm.refreshParty() }
    var creating by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    Section(tr("Босс компании", "Party boss"))
    Column(Modifier.padding(horizontal = 16.dp)) {
        val p = vm.party
        when {
            !vm.signedIn -> Small(tr(
                "Войди в Svaga ID в настройках, чтобы сражаться с большим боссом вместе с друзьями.",
                "Sign in to Svaga ID in settings to fight a big boss together with friends.",
            ), Modifier.padding(horizontal = 4.dp))
            p == null || p.status != "active" && "party:${p.id}" in vm.state.granted || p.status == "failed" -> {
                if (p?.status == "failed") {
                    Small(tr("${p.emoji} «${p.title}» ушёл: время вышло. Соберите компанию снова!", "${p.emoji} \"${p.title}\" got away: time ran out. Gather the party again!"),
                        Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                }
                Small(tr(
                    "До 5 друзей против одного босса. Урон — опыт, который каждый наберёт после вступления. Победа — по 2 сундука каждому.",
                    "Up to 5 friends against one boss. Damage is the XP each one earns after joining. A win gives everyone 2 chests.",
                ), Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(10.dp))
                PixelButton(tr("+ СОБРАТЬ КОМПАНИЮ", "+ GATHER A PARTY"), { creating = true }, Modifier.fillMaxWidth(), color = Gold)
            }
            else -> PartyCard(vm, p, onInvite = { inviting = true }, onLeave = { leaving = true })
        }
    }
    if (creating) CreatePartyDialog(vm) { creating = false }
    if (inviting) InviteDialog(vm) { inviting = false }
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        containerColor = Bg,
        title = { Text(if (vm.party?.isOwner == true) tr("Распустить компанию?", "Disband the party?") else tr("Покинуть компанию?", "Leave the party?"), color = Ink) },
        text = { Text(if (vm.party?.isOwner == true) tr("Бой закончится для всех.", "The fight ends for everyone.") else tr("Твой урон останется в общем счёте.", "Your damage stays in the total."), color = Muted) },
        confirmButton = { TextButton({ leaving = false; vm.leaveParty() }) { Text(tr("Да", "Yes"), color = Red) } },
        dismissButton = { TextButton({ leaving = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
    )
}

@Composable
private fun PartyCard(vm: Vm, p: Party, onInvite: () -> Unit, onLeave: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Panel).border(1.dp, if (p.status == "defeated") Green else Gold, shape).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.emoji, fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Body(p.title, weight = FontWeight.Bold)
                Small(
                    if (p.status == "defeated") tr("Повержен всей компанией!", "Beaten by the whole party!")
                    else timeLeft(p.deadline),
                    color = if (p.status == "defeated") Green else Muted,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Bar(p.damage.toFloat() / p.hp.coerceAtLeast(1), if (p.status == "defeated") Green else Red, height = 12.dp)
        Spacer(Modifier.height(4.dp))
        Small("${p.damage} / ${p.hp} HP")
        Spacer(Modifier.height(10.dp))
        val top = p.members.maxOfOrNull { it.damage } ?: 0
        p.members.sortedByDescending { it.damage }.forEach { m ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Sprite(m.race ?: "fox", 0, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Body((m.heroName ?: m.displayName) + if (m.damage > 0 && m.damage == top) " 👑" else "", Modifier.weight(1f), size = 14.sp)
                Text("⚔ ${m.damage}", color = Gold, fontSize = 13.sp)
            }
        }
        if (p.status == "active") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (p.isOwner && p.members.size < 5) PixelButton(tr("+ ДРУГ", "+ FRIEND"), onInvite, Modifier.weight(1f))
                PixelButton(tr("ОБНОВИТЬ", "REFRESH"), { vm.refreshParty() }, Modifier.weight(1f), color = Muted, filled = false)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (p.isOwner) tr("Распустить", "Disband") else tr("Покинуть", "Leave"),
                color = Muted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onLeave).padding(vertical = 6.dp),
            )
        }
    }
}

private fun timeLeft(deadline: String): String = runCatching {
    val left = Duration.between(Instant.now(), Instant.parse(deadline))
    val d = left.toDays()
    val h = left.toHours() % 24
    if (d > 0) tr("Осталось $d дн. $h ч.", "$d d $h h left") else tr("Осталось $h ч.", "$h h left")
}.getOrDefault("")

@Composable
private fun CreatePartyDialog(vm: Vm, onClose: () -> Unit) {
    var title by remember { mutableStateOf(tr("Дракон Прокрастинации", "Dragon of Procrastination")) }
    var emoji by remember { mutableStateOf("🐉") }
    var hp by remember { mutableIntStateOf(3000) }
    var days by remember { mutableIntStateOf(7) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Bg,
        title = { Text(tr("Новый босс компании", "New party boss"), color = Ink) },
        text = {
            Column {
                SvField(title, { title = it.take(40) }, tr("Имя босса", "Boss name"))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("🐉", "👹", "🦑", "🗿", "👻").forEach { e -> Chip(e, emoji == e, { emoji = e }) }
                }
                Spacer(Modifier.height(10.dp))
                Small(tr("Здоровье (на двоих хватит 3000)", "Health (3000 suits two heroes)"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3000, 6000, 10000).forEach { v -> Chip("$v", hp == v, { hp = v }, color = Red) }
                }
                Spacer(Modifier.height(10.dp))
                Small(tr("Срок", "Time"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 7, 14).forEach { v -> Chip(tr("$v дн.", "$v d"), days == v, { days = v }) }
                }
            }
        },
        confirmButton = { TextButton({ vm.createParty(title.trim(), emoji, hp, days); onClose() }, enabled = title.isNotBlank()) { Text(tr("Вызвать", "Summon"), color = Gold) } },
        dismissButton = { TextButton(onClose) { Text(tr("Отмена", "Cancel"), color = Muted) } },
    )
}

@Composable
private fun InviteDialog(vm: Vm, onClose: () -> Unit) {
    val inParty = vm.party?.members?.map { it.id }?.toSet() ?: emptySet()
    val list = vm.friends.filter { it.id !in inParty }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Bg,
        title = { Text(tr("Позвать друга", "Invite a friend"), color = Ink) },
        text = {
            Column {
                if (list.isEmpty()) Small(tr(
                    "Некого звать: друзья из Svaga Archive появятся здесь, когда создадут героя в Svaga Life.",
                    "Nobody to invite: friends from Svaga Archive show up here once they create a hero in Svaga Life.",
                ))
                list.forEach { f ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.inviteToParty(f); onClose() }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Sprite(f.race ?: "fox", 0, Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Body(f.heroName, Modifier.weight(1f))
                        Small(tr("ур. ${f.level}", "lv ${f.level}"))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(tr("Закрыть", "Close"), color = Muted) } },
    )
}
