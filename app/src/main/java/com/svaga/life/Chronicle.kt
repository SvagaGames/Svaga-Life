package com.svaga.life

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.svaga.life.core.GameState
import com.svaga.life.core.Rules
import com.svaga.life.core.Stat
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** The last seven days of the hero, for the chronicle screen and the share card. */
data class Week(
    val days: List<Pair<LocalDate, Int>>,
    val byStat: Map<Stat, Int>,
    val total: Int,
    val deeds: Int,
    val crits: Int,
    val perfect: Int,
    val bosses: Int,
    val bestDay: LocalDate?,
)

fun weekOf(s: GameState, today: LocalDate): Week {
    val from = today.minusDays(6)
    val ev = s.events.filter { !it.day.isBefore(from) && !it.day.isAfter(today) }
    val days = (0..6).map { from.plusDays(it.toLong()) }.map { d -> d to ev.filter { it.day == d }.sumOf { it.totalXp } }
    val byStat = Stat.entries.associateWith { st -> ev.sumOf { it.xp[st] ?: 0 } }
    val zone = ZoneId.systemDefault()
    return Week(
        days, byStat, ev.sumOf { it.totalXp },
        ev.count { it.ritualId != null || it.questId != null }, ev.count { it.crit },
        days.count { (d, _) -> "perfect:$d" in s.granted },
        s.bosses.count { b -> b.defeatedAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }?.let { !it.isBefore(from) } == true },
        days.filter { it.second > 0 }.maxByOrNull { it.second }?.first,
    )
}

private fun dayLetter(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.SHORT, if (RU) Locale("ru") else Locale.ENGLISH).take(2)

@Composable
fun ChronicleScreen(vm: Vm, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val w = weekOf(vm.state, vm.today)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ЛЕТОПИСЬ", "CHRONICLE"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Dialogue(
            when {
                w.total == 0 -> tr("Неделя пока пустая. Одно маленькое дело — и летопись начнётся!", "The week is empty so far. One small deed and the chronicle begins!")
                w.perfect >= 3 -> tr("Три идеальных дня и больше — о такой неделе поют барды!", "Three or more perfect days — bards sing about weeks like this!")
                else -> tr("Вот что ты сделал за семь дней. Каждая полоска — твой настоящий день.", "Here's your last seven days. Every bar is a real day of yours.")
            },
        )
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Small(tr("Опыт по дням", "XP by day"))
            Spacer(Modifier.height(10.dp))
            val max = (w.days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                val gap = size.width / 7
                w.days.forEachIndexed { i, (d, xp) ->
                    val h = (size.height - 4) * xp / max
                    val color = if (d == w.bestDay) Gold else if (d == vm.today) Cyan else Cyan.copy(alpha = 0.55f)
                    drawRoundRect(color, Offset(i * gap + gap * 0.18f, size.height - h), Size(gap * 0.64f, h.coerceAtLeast(3f)), CornerRadius(6f, 6f))
                }
            }
            Row(Modifier.fillMaxWidth()) {
                w.days.forEach { (d, _) -> Text(dayLetter(d), color = if (d == vm.today) Cyan else Muted, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("⭐", "${w.total}", tr("опыта", "XP"), Modifier.weight(1f))
            StatBox("✅", "${w.deeds}", tr("дел", "deeds"), Modifier.weight(1f))
            StatBox("💎", "${w.perfect}", tr("идеальных", "perfect"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("⚡", "${w.crits}", tr("критов", "crits"), Modifier.weight(1f))
            StatBox("👹", "${w.bosses}", tr("боссов", "bosses"), Modifier.weight(1f))
            StatBox("🔥", "${Rules.longestStreak(vm.state)}", tr("лучшая серия", "best streak"), Modifier.weight(1f))
        }
        Section(tr("Что прокачалось", "What grew"))
        val top = (w.byStat.values.maxOrNull() ?: 0).coerceAtLeast(1)
        Stat.entries.sortedByDescending { w.byStat[it] ?: 0 }.forEach { st ->
            val lk = look(st)
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(lk.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                Body(lk.name, Modifier.width(110.dp), size = 14.sp)
                Bar((w.byStat[st] ?: 0).toFloat() / top, lk.color, Modifier.weight(1f))
                Text("${w.byStat[st] ?: 0}", color = Muted, fontSize = 13.sp, modifier = Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
        Spacer(Modifier.height(20.dp))
        PixelButton(tr("ПОДЕЛИТЬСЯ НЕДЕЛЕЙ", "SHARE THE WEEK"), { shareWeek(ctx, vm.state, w) }, Modifier.fillMaxWidth(), color = Gold, enabled = w.total > 0)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatBox(emoji: String, value: String, label: String, modifier: Modifier) {
    Card(modifier, padding = 12.dp) {
        Text("$emoji $value", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Small(label)
    }
}

/** Draws a 1080x1350 card (fits Instagram, Telegram and VK) and opens the share sheet. */
private fun shareWeek(ctx: Context, s: GameState, w: Week) {
    val W = 1080
    val H = 1350
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(Bg.toArgb())
    val pixel = runCatching { ResourcesCompat.getFont(ctx, R.font.press_start_2p) }.getOrNull() ?: Typeface.MONOSPACE
    val body = runCatching { ResourcesCompat.getFont(ctx, R.font.body_font) }.getOrNull() ?: Typeface.DEFAULT
    fun paint(color: Int, size: Float, tf: Typeface = body, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = tf; textAlign = align }

    val h = s.hero
    c.drawText("SVAGA LIFE", 80f, 140f, paint(Cyan.toArgb(), 44f, pixel))
    c.drawText(tr("ЛЕТОПИСЬ НЕДЕЛИ", "WEEKLY CHRONICLE"), 80f, 200f, paint(Gold.toArgb(), 26f, pixel))
    c.drawText((h?.name ?: "") + " · " + tr("уровень", "level") + " " + Rules.heroLevel(s).level, 80f, 280f, paint(Ink.toArgb(), 48f, body))

    // bars
    val top = 340f
    val chartH = 420f
    val max = (w.days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val gap = (W - 160f) / 7
    w.days.forEachIndexed { i, (d, xp) ->
        val bh = (chartH * xp / max).coerceAtLeast(6f)
        val x = 80f + i * gap
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (if (d == w.bestDay) Gold else Cyan).toArgb() }
        c.drawRoundRect(RectF(x + gap * 0.15f, top + chartH - bh, x + gap * 0.85f, top + chartH), 14f, 14f, p)
        c.drawText(dayLetter(d), x + gap / 2, top + chartH + 50f, paint(Muted.toArgb(), 30f, body, Paint.Align.CENTER))
    }

    // numbers
    val rows = listOf(
        "⭐ ${w.total}" to tr("опыта", "XP"), "✅ ${w.deeds}" to tr("дел", "deeds"), "💎 ${w.perfect}" to tr("идеальных дней", "perfect days"),
        "⚡ ${w.crits}" to tr("критов", "crits"), "👹 ${w.bosses}" to tr("боссов", "bosses"), "🔥 ${Rules.longestStreak(s)}" to tr("лучшая серия", "best streak"),
    )
    rows.forEachIndexed { i, (v, l) ->
        val x = 80f + (i % 3) * 320f
        val y = 900f + (i / 3) * 150f
        c.drawText(v, x, y, paint(Ink.toArgb(), 52f, body).apply { isFakeBoldText = true })
        c.drawText(l, x, y + 46f, paint(Muted.toArgb(), 30f, body))
    }
    val topStat = w.byStat.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
    if (topStat != null) c.drawText(tr("Больше всего прокачано: ", "Grew the most: ") + look(topStat).emoji + " " + look(topStat).name, 80f, 1220f, paint(Gold.toArgb(), 34f, body))
    c.drawText(tr("Прокачивай героя настоящими делами", "Level up your hero with real deeds"), 80f, 1290f, paint(Muted.toArgb(), 28f, body))

    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
    val f = File(dir, "svaga-life-week.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, tr("Моя неделя в Svaga Life: $DOWNLOAD_URL", "My week in Svaga Life: $DOWNLOAD_URL"))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, tr("Поделиться неделей", "Share the week")))
}
