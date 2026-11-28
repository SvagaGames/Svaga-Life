package com.svaga.life

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.svaga.life.core.GameState
import com.svaga.life.core.Stat
import com.svaga.life.core.Year
import com.svaga.life.core.YearReview
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

private val HEAT = listOf(Color(0xFF1B202B), Color(0xFF0E4D5C), Color(0xFF15808F), Color(0xFF2BB6C9), Color(0xFF3EE0FF))

private fun heat(n: Int): Color = when {
    n <= 0 -> HEAT[0]
    n <= 2 -> HEAT[1]
    n <= 4 -> HEAT[2]
    n <= 6 -> HEAT[3]
    else -> HEAT[4]
}

/** "The hero's year": a heat map of every day, months, what grew and a card to share. */
@Composable
fun YearScreen(vm: Vm, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val first = vm.state.hero?.createdDay?.year ?: vm.today.year
    var year by rememberSaveable { mutableIntStateOf(vm.today.year) }
    val y = remember(vm.state, year) { Year.review(vm.state, year) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ГОД ГЕРОЯ", "HERO'S YEAR"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        if (first < vm.today.year) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (vm.today.year downTo first).forEach { yy -> Chip("$yy", yy == year, { year = yy }) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Dialogue(
            when {
                y.deeds == 0 -> tr("Этот год пока чистый лист. Каждое дело зажжёт на карте свой огонёк!", "This year is a blank page so far. Every deed lights its own spark on the map!")
                y.activeDays >= 200 -> tr("Двести дней с делами! Это уже не год, а легенда.", "Two hundred days with deeds! That's not a year, that's a legend.")
                else -> tr("Каждая клетка — твой день. Чем ярче, тем больше дел. Смотри, сколько света ты зажёг!", "Every cell is a day of yours. The brighter, the more deeds. Look how much light you made!")
            },
        )
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth(), padding = 12.dp) {
            Small(tr("$year: дни с делами", "$year: days with deeds"))
            Spacer(Modifier.height(8.dp))
            HeatMap(y, Modifier.fillMaxWidth().aspectRatio(weeksOf(year) / 7f))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Small(tr("меньше", "less"))
                HEAT.forEach { c -> Canvas(Modifier.padding(horizontal = 2.dp).size(10.dp)) { drawRoundRect(c, cornerRadius = CornerRadius(3f, 3f)) } }
                Small(tr("больше", "more"))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearBox("✅", "${y.deeds}", tr("дел", "deeds"), Modifier.weight(1f))
            YearBox("📅", "${y.activeDays}", tr("дней с делами", "active days"), Modifier.weight(1f))
            YearBox("🔥", "${y.longestRun}", tr("дней подряд", "days in a row"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearBox("⭐", "${y.xp}", tr("опыта", "XP"), Modifier.weight(1f))
            YearBox("🪙", "${y.gold}", tr("золота", "gold"), Modifier.weight(1f))
            YearBox("⚡", "${y.crits}", tr("критов", "crits"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearBox("💎", "${y.perfectDays}", tr("идеальных", "perfect"), Modifier.weight(1f))
            YearBox("👹", "${y.bosses}", tr("боссов", "bosses"), Modifier.weight(1f))
            YearBox("⏱", "${y.focusMinutes / 60}", tr("часов фокуса", "focus hours"), Modifier.weight(1f))
        }
        Section(tr("По месяцам", "By month"))
        val maxM = (y.months.maxOrNull() ?: 0).coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val w = size.width / 12
            y.months.forEachIndexed { i, n ->
                val h = if (n == 0) 4f else (size.height - 4) * n / maxM
                drawRoundRect(if (n == maxM && n > 0) Gold else Cyan.copy(alpha = if (n == 0) 0.2f else 0.7f), Offset(i * w + w * 0.18f, size.height - h), Size(w * 0.64f, h), CornerRadius(6f, 6f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Я", "Ф", "М", "А", "М", "И", "И", "А", "С", "О", "Н", "Д").forEach {
                Text(it, color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        if (y.xpByStat.isNotEmpty()) {
            Section(tr("Что прокачалось за год", "What grew this year"))
            val top = (y.xpByStat.values.maxOrNull() ?: 0).coerceAtLeast(1)
            Stat.entries.sortedByDescending { y.xpByStat[it] ?: 0 }.forEach { st ->
                val lk = look(st)
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(lk.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                    Body(lk.name, Modifier.width(110.dp), size = 14.sp)
                    Bar((y.xpByStat[st] ?: 0).toFloat() / top, lk.color, Modifier.weight(1f))
                    Text("${y.xpByStat[st] ?: 0}", color = Muted, fontSize = 13.sp, modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
        y.bestDay?.let { d ->
            Spacer(Modifier.height(10.dp))
            Small(tr("Самый деятельный день: ${d.dayOfMonth}.${"%02d".format(d.monthValue)} — ${y.deedsByDay[d]} дел", "Busiest day: ${d.dayOfMonth}.${"%02d".format(d.monthValue)} — ${y.deedsByDay[d]} deeds"), color = Gold)
        }
        Spacer(Modifier.height(20.dp))
        PixelButton(tr("ПОДЕЛИТЬСЯ ГОДОМ", "SHARE THE YEAR"), { shareYear(ctx, vm.state, y) }, Modifier.fillMaxWidth(), color = Gold, enabled = y.deeds > 0)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun YearBox(emoji: String, value: String, label: String, modifier: Modifier) {
    Card(modifier, padding = 12.dp) {
        Text("$emoji $value", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Small(label)
    }
}

/** Weeks the year spans (53, sometimes 54), Monday-based. */
fun weeksOf(year: Int): Int {
    val start = LocalDate.of(year, 1, 1)
    val firstMonday = start.minusDays((start.dayOfWeek.value - 1).toLong())
    return (java.time.temporal.ChronoUnit.DAYS.between(firstMonday, LocalDate.of(year, 12, 31)) / 7 + 1).toInt()
}

/** Every week of the year x 7 days, Monday on top, like a commit calendar. */
@Composable
private fun HeatMap(y: YearReview, modifier: Modifier) {
    val start = LocalDate.of(y.year, 1, 1)
    val firstMonday = start.minusDays((start.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
    val cols = weeksOf(y.year)
    Canvas(modifier) {
        val cell = size.width / cols
        var d = firstMonday
        var col = 0
        while (col < cols) {
            val row = d.dayOfWeek.value - 1
            if (d.year == y.year) {
                drawRoundRect(heat(y.deedsByDay[d] ?: 0), Offset(col * cell + 1f, row * cell + 1f), Size(cell - 2f, cell - 2f), CornerRadius(cell * 0.2f, cell * 0.2f))
            }
            d = d.plusDays(1)
            if (d.dayOfWeek == DayOfWeek.MONDAY) col++
        }
    }
}

/** A 1080x1350 card with the heat map and the year's numbers. */
private fun shareYear(ctx: Context, s: GameState, y: YearReview) {
    val W = 1080
    val H = 1350
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(Bg.toArgb())
    val pixel = runCatching { ResourcesCompat.getFont(ctx, R.font.press_start_2p) }.getOrNull() ?: Typeface.MONOSPACE
    val body = runCatching { ResourcesCompat.getFont(ctx, R.font.body_font) }.getOrNull() ?: Typeface.DEFAULT
    fun paint(color: Int, size: Float, tf: Typeface = body, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = tf; textAlign = align }
    c.drawText("SVAGA LIFE", 80f, 140f, paint(Cyan.toArgb(), 44f, pixel))
    c.drawText(tr("ГОД ГЕРОЯ ${y.year}", "HERO'S YEAR ${y.year}"), 80f, 200f, paint(Gold.toArgb(), 26f, pixel))
    c.drawText(s.hero?.name ?: "", 80f, 280f, paint(Ink.toArgb(), 48f, body))
    // heat map
    val left = 80f
    val cols = weeksOf(y.year)
    val cell = (W - 160f) / cols
    val top = 340f
    val start = LocalDate.of(y.year, 1, 1)
    var d = start.minusDays((start.dayOfWeek.value - 1).toLong())
    var col = 0
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    while (col < cols) {
        if (d.year == y.year) {
            p.color = heat(y.deedsByDay[d] ?: 0).toArgb()
            val x = left + col * cell
            val yy = top + (d.dayOfWeek.value - 1) * cell
            c.drawRoundRect(RectF(x + 2, yy + 2, x + cell - 2, yy + cell - 2), 4f, 4f, p)
        }
        d = d.plusDays(1)
        if (d.dayOfWeek == DayOfWeek.MONDAY) col++
    }
    val rows = listOf(
        "✅ ${y.deeds}" to tr("дел", "deeds"), "📅 ${y.activeDays}" to tr("дней с делами", "active days"), "🔥 ${y.longestRun}" to tr("дней подряд", "in a row"),
        "⭐ ${y.xp}" to tr("опыта", "XP"), "💎 ${y.perfectDays}" to tr("идеальных дней", "perfect days"), "👹 ${y.bosses}" to tr("боссов", "bosses"),
    )
    rows.forEachIndexed { i, (v, l) ->
        val x = 80f + (i % 3) * 320f
        val yy = 640f + (i / 3) * 170f
        c.drawText(v, x, yy, paint(Ink.toArgb(), 56f, body).apply { isFakeBoldText = true })
        c.drawText(l, x, yy + 48f, paint(Muted.toArgb(), 30f, body))
    }
    y.topStat?.let { c.drawText(tr("Больше всего прокачано: ", "Grew the most: ") + look(it).emoji + " " + look(it).name, 80f, 1080f, paint(Gold.toArgb(), 36f, body)) }
    c.drawText(tr("Прокачивай героя настоящими делами", "Level up your hero with real deeds"), 80f, 1290f, paint(Muted.toArgb(), 28f, body))
    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
    val f = File(dir, "svaga-life-year.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, tr("Мой ${y.year} год в Svaga Life: $DOWNLOAD_URL", "My ${y.year} in Svaga Life: $DOWNLOAD_URL"))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, tr("Поделиться годом", "Share the year")))
}
