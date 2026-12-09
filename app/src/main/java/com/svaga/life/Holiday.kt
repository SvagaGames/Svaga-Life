package com.svaga.life

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import com.svaga.life.core.NewYear
import java.time.LocalDate
import kotlin.math.sin
import kotlin.random.Random

/** The New Year look can be turned off in the settings; snow separately, it moves. */
object Festive {
    private fun p(ctx: Context) = ctx.getSharedPreferences("life_ui", Context.MODE_PRIVATE)
    var decor by mutableStateOf(true)
    var snow by mutableStateOf(true)
    fun load(ctx: Context) { decor = p(ctx).getBoolean("ny_decor", true); snow = p(ctx).getBoolean("ny_snow", true) }
    fun setDecor(ctx: Context, v: Boolean) { decor = v; p(ctx).edit().putBoolean("ny_decor", v).apply() }
    fun setSnow(ctx: Context, v: Boolean) { snow = v; p(ctx).edit().putBoolean("ny_snow", v).apply() }
    fun on(day: LocalDate = LocalDate.now()) = decor && NewYear.decorOn(day)
}

private val GarlandColors = listOf(Color(0xFFFF5A6A), Color(0xFFFFD36A), Color(0xFF3DDC84), Color(0xFF3EE0FF), Color(0xFFB98BFF))

/** Soft falling snow over the whole app. Touches pass through. */
@Composable
fun Snowfall(modifier: Modifier = Modifier, count: Int = 42) {
    // battery saver: no endless animation
    val saver = (LocalContext.current.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode == true
    if (saver) return
    val flakes = remember { val r = Random(2027); List(count) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.6f, 0.4f + r.nextFloat() * 0.6f) } }
    val t by rememberInfiniteTransition(label = "snow").animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "t")
    Canvas(modifier) {
        flakes.forEach { f ->
            val speed = f[3]
            val y = ((f[1] + t * speed * 2f) % 1f) * size.height
            val x = (f[0] * size.width + sin((t * 6.283f * 2 + f[1] * 10f)) * 14f)
            drawCircle(Color.White.copy(alpha = 0.25f + 0.45f * speed), f[2].dp.toPx(), Offset(x, y))
        }
    }
}

/** A string of blinking bulbs along the top edge. */
@Composable
fun Garland(modifier: Modifier = Modifier) {
    val blink by rememberInfiniteTransition(label = "garland").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "b")
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val step = 22.dp.toPx()
        val n = (size.width / step).toInt() + 1
        // the wire sags between the bulbs
        for (i in 0 until n) {
            val x0 = i * step
            val sag = size.height * 0.35f
            drawLine(Color(0xFF2E3A2E), Offset(x0, 2f), Offset(x0 + step / 2, sag), 2f)
            drawLine(Color(0xFF2E3A2E), Offset(x0 + step / 2, sag), Offset(x0 + step, 2f), 2f)
            val c = GarlandColors[i % GarlandColors.size]
            val on = if (i % 2 == 0) blink else 1f - blink
            drawCircle(c.copy(alpha = 0.25f * on), 7.dp.toPx(), Offset(x0 + step / 2, sag + 4.dp.toPx()))
            drawCircle(c.copy(alpha = 0.55f + 0.45f * on), 3.5f.dp.toPx(), Offset(x0 + step / 2, sag + 4.dp.toPx()))
        }
    }
}

/** Grandfather Frost's hat on the hero, while the holidays last (only if no head gear is worn). */
@Composable
fun SantaHat(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cell = minOf(size.width, size.height) / 16f
        val ox = (size.width - cell * 16) / 2
        val oy = (size.height - cell * 16) / 2
        fun px(x: Int, y: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(w * cell, h * cell))
        val red = Color(0xFFD8323C)
        val dark = Color(0xFF9E1C26)
        px(5, -2, 6, 1, red); px(6, -3, 5, 1, red); px(8, -4, 4, 1, red); px(11, -4, 2, 2, dark)
        px(4, -1, 8, 1, Color.White); px(12, -3, 2, 2, Color.White)
    }
}

/** The tree with gifts on the Home screen: one gift a day from 25 December to 8 January. */
@Composable
fun NewYearTreeCard(vm: Vm) {
    val today = vm.today
    if (!NewYear.showTree(today)) return
    val s = vm.state
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF12324A), Color(0xFF0E1A2A))))
            .border(1.dp, Color(0xFFFFD36A).copy(alpha = 0.5f), shape),
    ) {
        Garland()
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🎄", fontSize = 44.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Body(tr("Подарки под ёлкой", "Gifts under the tree"), weight = FontWeight.Bold, color = Color(0xFFFFD36A))
                Small(
                    when {
                        today.isBefore(NewYear.GIFTS_FROM) -> tr("Первый подарок появится 25 декабря — через ${NewYear.daysToGifts(today)} дн.", "The first gift appears on 25 December, in ${NewYear.daysToGifts(today)} days.")
                        today.isAfter(NewYear.GIFTS_TO) -> tr("Подарки разобраны. С Новым годом!", "All gifts are taken. Happy New Year!")
                        else -> tr("Каждый день — новый подарок. Пропущенные можно забрать до 8 января.", "A new gift every day. Missed ones can be taken until 8 January.")
                    },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        // fifteen boxes in three rows
        NewYear.GIFTS_LIST.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { g ->
                    val taken = NewYear.taken(s, g)
                    val open = NewYear.open(g, today)
                    val bg = when {
                        taken -> Color(0xFF3DDC84).copy(alpha = 0.18f)
                        open -> Color(0xFFFF5A6A).copy(alpha = 0.32f)
                        else -> Color.White.copy(alpha = 0.06f)
                    }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg)
                            .border(1.dp, if (open && !taken) Color(0xFFFFD36A) else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable(enabled = open && !taken) { vm.takeGift(g.n) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(if (taken) "✅" else if (open) g.emoji else "🔒", fontSize = 20.sp)
                        Text("${g.date.dayOfMonth}.${"%02d".format(g.date.monthValue)}", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        Small(
            tr("Забрано: ${NewYear.takenCount(s)} из ${NewYear.GIFTS} · 10 подарков — титул «Встретил 2027»",
                "Taken: ${NewYear.takenCount(s)} of ${NewYear.GIFTS} · 10 gifts — the title Welcomed 2027"),
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** Settings: the New Year look and the snow. */
@Composable
fun FestiveSettings() {
    if (!NewYear.decorOn(LocalDate.now())) return
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Body(tr("🎄 Новогоднее оформление", "🎄 New Year look"), weight = FontWeight.SemiBold)
                Small(tr("Гирлянда, шапка на герое, ёлка в доме — до 14 января", "Garland, a hat on the hero, a tree at home — until 14 January"))
            }
            androidx.compose.material3.Switch(Festive.decor, { Festive.setDecor(ctx, it) })
        }
        if (Festive.decor) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Body(tr("❄️ Снег", "❄️ Snow"), Modifier.weight(1f))
                androidx.compose.material3.Switch(Festive.snow, { Festive.setSnow(ctx, it) })
            }
        }
    }
}
