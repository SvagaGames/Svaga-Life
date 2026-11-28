package com.svaga.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svaga.life.core.Stat
import kotlin.math.cos
import kotlin.math.sin

val Bg = Color(0xFF0A0C11)
val Panel = Color(0xFF141821)
val Panel2 = Color(0xFF1B202B)
val Line = Color(0xFF262C38)
val Ink = Color(0xFFF2F4F8)
val Muted = Color(0xFF9AA3B5)
val Cyan = Color(0xFF3EE0FF)
val Gold = Color(0xFFFFD36A)
val Green = Color(0xFF3DDC84)
val Red = Color(0xFFFF5A6A)
val Fox = Color(0xFFFF8A3D)

val Pixel = FontFamily(Font(R.font.press_start_2p))
val BodyFont = FontFamily(Font(R.font.body_font))

/** Colour, emoji and name of each stat. */
data class StatLook(val color: Color, val emoji: String, val ru: String, val en: String) {
    val name get() = tr(ru, en)
}

val STAT_LOOKS = mapOf(
    Stat.STR to StatLook(Color(0xFFFF5A6A), "💪", "Сила", "Strength"),
    Stat.AGI to StatLook(Color(0xFF3DDC84), "🏃", "Ловкость", "Agility"),
    Stat.INT to StatLook(Color(0xFF4F9BFF), "📘", "Ум", "Mind"),
    Stat.SPI to StatLook(Color(0xFFB98BFF), "🌙", "Дух", "Spirit"),
    Stat.CHA to StatLook(Color(0xFFFF6EA9), "💬", "Обаяние", "Charm"),
    Stat.CRA to StatLook(Color(0xFFFFB547), "🛠️", "Мастерство", "Mastery"),
)

fun look(s: Stat) = STAT_LOOKS.getValue(s)

@Composable
fun Card(modifier: Modifier = Modifier, border: Color? = null, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(Panel, shape).border(1.dp, border ?: Line, shape).padding(padding),
        content = content,
    )
}

@Composable
fun H1(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Ink, fontSize = 15.sp, fontFamily = Pixel, lineHeight = 22.sp)

@Composable
fun H2(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = BodyFont)

@Composable
fun Body(text: String, modifier: Modifier = Modifier, color: Color = Ink, size: TextUnit = 15.sp, weight: FontWeight = FontWeight.Normal, align: TextAlign? = null) =
    Text(text, modifier, color = color, fontSize = size, fontWeight = weight, fontFamily = BodyFont, textAlign = align)

@Composable
fun Small(text: String, modifier: Modifier = Modifier, color: Color = Muted) =
    Text(text, modifier, color = color, fontSize = 13.sp, fontFamily = BodyFont, lineHeight = 17.sp)

@Composable
fun Section(text: String) =
    Text(text.uppercase(), Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp), color = Muted, fontSize = 10.sp, fontFamily = Pixel)

@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height)).background(Panel2)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(height)).background(color))
    }
}

@Composable
fun PixelButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Cyan, enabled: Boolean = true, filled: Boolean = true) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .clip(shape)
            .then(if (filled) Modifier.background(if (enabled) color else Panel2, shape) else Modifier.border(1.5.dp, if (enabled) color else Line, shape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (filled) (if (enabled) Color(0xFF071018) else Muted) else (if (enabled) color else Muted),
            fontSize = 11.sp, fontFamily = Pixel, textAlign = TextAlign.Center, lineHeight = 16.sp,
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, color: Color = Cyan, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.clip(shape).background(if (selected) color.copy(alpha = 0.2f) else Panel, shape)
            .border(1.dp, if (selected) color else Line, shape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (selected) color else Ink, fontSize = 14.sp, fontFamily = BodyFont, maxLines = 1) }
}

/** Svaga's speech: a JRPG dialogue box. */
@Composable
fun Dialogue(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(Color(0xFF0E1A3A), shape).border(2.dp, Color(0xFFDDE6FF), shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite("fox", 0, Modifier.size(40.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text("СВАГА".takeIf { RU } ?: "SVAGA", color = Gold, fontSize = 9.sp, fontFamily = Pixel)
            Spacer(Modifier.height(4.dp))
            Body(text, size = 14.sp)
        }
    }
}

/** Six stats on a hexagon: the further a point, the higher that stat. */
@Composable
fun StatRadar(levels: Map<Stat, Int>, modifier: Modifier = Modifier) {
    val order = Stat.entries
    val max = (levels.values.maxOrNull() ?: 1).coerceAtLeast(5).toFloat()
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 * 0.82f
        fun pt(i: Int, k: Float): Offset {
            val a = Math.toRadians(-90.0 + i * 60.0)
            return Offset(c.x + (r * k * cos(a)).toFloat(), c.y + (r * k * sin(a)).toFloat())
        }
        for (ring in 1..4) {
            val p = Path()
            for (i in 0..6) { val q = pt(i % 6, ring / 4f); if (i == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
            drawPath(p, Line, style = Stroke(1.dp.toPx()))
        }
        for (i in 0 until 6) drawLine(Line, c, pt(i, 1f), 1.dp.toPx())
        val shape = Path()
        order.forEachIndexed { i, st ->
            val q = pt(i, ((levels[st] ?: 1) / max).coerceIn(0.08f, 1f))
            if (i == 0) shape.moveTo(q.x, q.y) else shape.lineTo(q.x, q.y)
        }
        shape.close()
        drawPath(shape, Brush.linearGradient(listOf(Cyan.copy(alpha = 0.45f), Color(0xFFB98BFF).copy(alpha = 0.45f))))
        drawPath(shape, Cyan, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        order.forEachIndexed { i, st -> drawCircle(look(st).color, 5.dp.toPx(), pt(i, ((levels[st] ?: 1) / max).coerceIn(0.08f, 1f))) }
    }
}
