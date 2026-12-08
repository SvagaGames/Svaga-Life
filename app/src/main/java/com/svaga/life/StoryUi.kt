package com.svaga.life

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svaga.life.core.Scene
import com.svaga.life.core.Speaker
import com.svaga.life.core.Story
import kotlinx.coroutines.delay

private val LAND_NAMES = listOf(
    "Пролог" to "Prologue", "Кузничные горы" to "Forge Mountains", "Ветреные степи" to "Windy Steppes",
    "Звёздная библиотека" to "Star Library", "Тихая роща" to "Quiet Grove", "Ярмарочный город" to "Fair Town", "Мастерские Туле" to "Workshops of Thule",
    "Тридевятое царство" to "The Thrice-Nine Kingdom",
)

private fun speakerColor(sp: Speaker) = when (sp) {
    Speaker.SVAGA -> Color(0xFFFF8A3D)
    Speaker.HERO -> Cyan
    Speaker.FOG -> Color(0xFF9AA3B5)
    Speaker.BORUN -> Color(0xFFFF6B4A)
    Speaker.AILA -> Color(0xFF3DDC84)
    Speaker.SOVEN -> Color(0xFF7FA8FF)
    Speaker.MOH -> Color(0xFFB98BFF)
    Speaker.MIRA -> Color(0xFFFF7EC8)
    Speaker.ISKRA -> Gold
    Speaker.DRAGON -> Red
    Speaker.YAGA -> Color(0xFFB98B5A)
    Speaker.LESHY -> Color(0xFF4CAF50)
    Speaker.FIREBIRD -> Color(0xFFFF6A1A)
    Speaker.MARENA -> Color(0xFF9FDBFF)
    Speaker.YARILO -> Color(0xFFFFD36A)
}

/** Dialogue over the game: portrait, name, text that types itself; a tap shows the rest or goes on. */
@Composable
fun StoryDialog(vm: Vm, scene: Scene, onDone: () -> Unit) {
    val name = vm.state.hero?.name ?: tr("Герой", "Hero")
    var index by remember(scene.code) { mutableIntStateOf(0) }
    val line = scene.lines[index]
    val full = line.text.get(RU).replace("{name}", name)
    var shown by remember(scene.code, index) { mutableIntStateOf(0) }
    LaunchedEffect(scene.code, index) {
        while (shown < full.length) {
            delay(18)
            shown++
        }
    }
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(0f, -5f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "b")
    val color = speakerColor(line.who)
    fun next() {
        if (shown < full.length) shown = full.length
        else if (index < scene.lines.size - 1) index++
        else onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0xEE05070B))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { next() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 24.dp)) {
            Text(scene.title.get(RU).uppercase(), color = Gold, fontSize = 10.sp, fontFamily = Pixel, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)).background(Panel).border(2.dp, color, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val mod = Modifier.size(64.dp).graphicsLayer { translationY = bob }
                    when (line.who) {
                        Speaker.SVAGA -> Sprite("fox", 0, mod)
                        Speaker.HERO -> vm.state.hero?.let { Sprite(it.race, it.color, mod) } ?: Text("⭐", fontSize = 40.sp)
                        else -> Text(line.who.emoji, fontSize = 42.sp, modifier = Modifier.graphicsLayer { translationY = bob; alpha = if (line.who == Speaker.FOG) 0.7f else 1f })
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    line.who.title.get(RU).replace("{name}", name), color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Panel).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().heightIn(min = 130.dp).clip(RoundedCornerShape(18.dp)).background(Panel2)
                    .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(18.dp)).padding(16.dp),
            ) {
                Text(
                    full.take(shown), color = if (line.who == Speaker.FOG) Muted else Ink, fontSize = 17.sp, lineHeight = 24.sp, fontFamily = BodyFont,
                    fontWeight = if (line.who == Speaker.DRAGON) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Пропустить", "Skip"), color = Muted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onDone() }.padding(8.dp))
                Spacer(Modifier.weight(1f))
                Text("${index + 1}/${scene.lines.size}  ▶", color = color, fontSize = 11.sp, fontFamily = Pixel, modifier = Modifier.padding(8.dp))
            }
        }
    }
}

/** All scenes by land: seen ones can be replayed, the rest wait behind a lock. */
@Composable
fun StoryBookScreen(vm: Vm, onClose: () -> Unit) {
    var replay by remember { mutableStateOf<Scene?>(null) }
    val s = vm.state
    val seen = Story.SCENES.count { Story.seen(s, it.code) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H1(tr("КНИГА ИСТОРИЙ", "BOOK OF STORIES"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(6.dp))
        Small(tr("Открыто сцен: $seen из ${Story.SCENES.size}. Нажми на сцену, чтобы пересмотреть.", "Scenes unlocked: $seen of ${Story.SCENES.size}. Tap one to replay it."))
        Spacer(Modifier.height(6.dp))
        Bar(seen.toFloat() / Story.SCENES.size, Gold)
        Story.SCENES.groupBy { it.land }.toSortedMap().forEach { (land, scenes) ->
            Section(tr(LAND_NAMES[land].first, LAND_NAMES[land].second))
            scenes.forEach { sc ->
                val open = Story.seen(s, sc.code)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(Panel)
                        .border(1.dp, Line, RoundedCornerShape(14.dp)).clickable(enabled = open) { replay = sc }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (open) sc.lines.first().who.emoji else "❔", fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Body(if (open) sc.title.get(RU) else "· · ·", Modifier.weight(1f), color = if (open) Ink else Muted)
                    if (!open) Icon(Icons.Filled.Lock, null, tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Section(tr("Дальше", "What's next"))
        Small(tr("Продолжение истории — в будущих обновлениях.", "The story continues in future updates."), Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(24.dp))
    }
    replay?.let { sc -> StoryDialog(vm, sc) { replay = null } }
}
