package com.svaga.life

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.svaga.life.core.Content
import com.svaga.life.core.Template

@Composable
fun SvField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 1) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label, fontFamily = BodyFont) }, singleLine = lines == 1, minLines = lines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink, unfocusedTextColor = Ink, focusedBorderColor = Cyan, unfocusedBorderColor = Line,
            focusedLabelColor = Cyan, unfocusedLabelColor = Muted, cursorColor = Cyan,
        ),
    )
}

/** Four steps: who you are, how you look, what to level up first, steps and sleep. */
@Composable
fun Onboarding(vm: Vm) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var restore by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var race by rememberSaveable { mutableStateOf("fox") }
    var color by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf(listOf("steps", "read", "bed23")) }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { vm.onHealthPermissions(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Text("SVAGA LIFE", color = Fox, fontSize = 22.sp, fontFamily = Pixel)
        Spacer(Modifier.height(6.dp))
        Small(tr("прокачай себя", "level yourself up"))
        Spacer(Modifier.height(20.dp))
        when (step) {
            0 -> {
                Dialogue(tr(
                    "Привет! Я Свага. Туман Безделья накрыл шесть земель, и разгонять его будут твои настоящие дела. Как тебя зовут, герой?",
                    "Hi! I'm Svaga. The Fog of Idleness covered six lands, and your real deeds will clear it. What's your name, hero?",
                ))
                Spacer(Modifier.height(20.dp))
                SvField(name, { name = it.take(20) }, tr("Имя героя", "Hero name"))
                Spacer(Modifier.height(20.dp))
                PixelButton(tr("ДАЛЬШЕ", "NEXT"), { step = 1 }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                Spacer(Modifier.height(28.dp))
                if (!restore) {
                    PixelButton(tr("УЖЕ ЕСТЬ ГЕРОЙ? ВОЙТИ", "HAVE A HERO? SIGN IN"), { restore = true }, Modifier.fillMaxWidth(), color = Muted, filled = false)
                } else {
                    Small(tr("Вход в Svaga ID: герой вернётся из облака.", "Svaga ID sign-in: your hero comes back from the cloud."))
                    Spacer(Modifier.height(10.dp))
                    SignInForm(vm) {
                        if (vm.state.hero == null) vm.toast = tr("В облаке героя нет — создадим нового, он сохранится в Svaga ID", "No hero in the cloud yet — create one and it will be saved to Svaga ID")
                    }
                }
            }
            1 -> {
                Sprite(race, color, Modifier.size(140.dp))
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Content.RACES.forEach { r ->
                        Chip(raceName(r), race == r, { race = r })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Content.COLORS.indices.forEach { i ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(heroColor(i))
                                .border(3.dp, if (i == color) Ink else Bg, CircleShape).clickable { color = i },
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                PixelButton(tr("ДАЛЬШЕ", "NEXT"), { step = 2 }, Modifier.fillMaxWidth())
            }
            2 -> {
                Dialogue(tr("Выбери 3–5 ритуалов на каждый день. Потом можно добавить свои.", "Pick 3–5 daily rituals. You can add your own later."))
                Spacer(Modifier.height(14.dp))
                Content.TEMPLATES.take(Content.STARTER_TEMPLATES).forEach { t ->
                    TemplateRow(t, t.code in picked) {
                        picked = if (t.code in picked) picked - t.code else if (picked.size < 5) picked + t.code else picked
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(14.dp))
                PixelButton(tr("ДАЛЬШЕ", "NEXT"), { step = 3 }, Modifier.fillMaxWidth(), enabled = picked.size >= 1)
            }
            else -> {
                Dialogue(tr(
                    "Последнее: шаги и сон я могу засчитывать сам — из Health Connect. Так опыт честнее, и отмечать руками не нужно. Данные не покидают телефон.",
                    "Last thing: I can count steps and sleep myself, from Health Connect. Fairer XP, nothing to tick. The data never leaves your phone.",
                ))
                Spacer(Modifier.height(20.dp))
                if (vm.health.available) {
                    if (vm.healthGranted) Body(tr("✅ Шаги и сон подключены", "✅ Steps and sleep connected"), color = Green)
                    else PixelButton(tr("ПОДКЛЮЧИТЬ ШАГИ И СОН", "CONNECT STEPS AND SLEEP"), { launcher.launch(vm.health.permissions) }, Modifier.fillMaxWidth(), color = Green)
                } else {
                    Small(tr("На этом телефоне нет Health Connect — шаги и сон можно будет отмечать вручную.", "No Health Connect on this phone — you can tick steps and sleep by hand."))
                }
                Spacer(Modifier.height(12.dp))
                PixelButton(
                    tr("НАЧАТЬ ПРИКЛЮЧЕНИЕ", "START THE ADVENTURE"),
                    { vm.createHero(name, race, color, Content.TEMPLATES.filter { it.code in picked }) },
                    Modifier.fillMaxWidth(), color = Fox,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        if (step > 0) Small(tr("← Назад", "← Back"), Modifier.clickable { step-- }.padding(8.dp))
    }
}

fun raceName(r: String) = when (r) {
    "fox" -> tr("Лис", "Fox")
    "human" -> tr("Человек", "Human")
    "wolf" -> tr("Волк", "Wolf")
    else -> tr("Кот", "Cat")
}

@Composable
fun TemplateRow(t: Template, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) Cyan.copy(alpha = 0.12f) else Panel)
            .border(1.dp, if (selected) Cyan else Line, shape).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(t.emoji, fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(t.title.get(RU), weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Small(t.stats.joinToString(" · ") { look(it).emoji + " " + look(it).name } + checkHint(t.check))
        }
        Text("+${t.xp}", color = Gold, fontSize = 12.sp, fontFamily = Pixel, textAlign = TextAlign.End)
    }
}

fun checkHint(c: com.svaga.life.core.Check) = when (c) {
    com.svaga.life.core.Check.STEPS -> tr(" · сам по шагам", " · auto by steps")
    com.svaga.life.core.Check.SLEEP -> tr(" · сам по сну", " · auto by sleep")
    com.svaga.life.core.Check.FOCUS -> tr(" · по таймеру", " · by timer")
    else -> ""
}
