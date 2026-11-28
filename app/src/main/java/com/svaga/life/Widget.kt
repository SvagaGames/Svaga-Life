package com.svaga.life

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.svaga.life.core.Rules
import com.svaga.life.core.Source
import java.time.LocalDate
import java.util.UUID

/**
 * Home-screen widget: the hero's level and up to five rituals of the day.
 * Tapping an unticked ritual ticks it (a plain tick, like in the app); the header opens the app.
 */
class DayWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { mgr.updateAppWidget(it, views(ctx)) }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            val id = intent.getStringExtra("ritual") ?: return
            val pending = goAsync()
            Thread {
                try {
                    tick(ctx, id)
                } finally {
                    refresh(ctx)
                    pending.finish()
                }
            }.start()
            return
        }
        super.onReceive(ctx, intent)
    }

    private fun tick(ctx: Context, ritualId: String) {
        synchronized(Store.lock) {
            val store = Store(ctx)
            val s = store.load()
            val r = s.rituals.firstOrNull { it.id == ritualId && !it.archived } ?: return
            val today = LocalDate.now()
            val d = Rules.completeRitual(s, r, today, Source.MANUAL, System.currentTimeMillis(), UUID.randomUUID().toString().take(12))
            if (d.refused != null) return
            // the perfect-day bonus also counts from the widget
            val p = Rules.claimPerfectDay(d.state, today, System.currentTimeMillis(), UUID.randomUUID().toString().take(12), tr("Идеальный день", "Perfect day"))
            store.save(if (p.refused == null) p.state else d.state)
        }
    }

    companion object {
        const val ACTION_TICK = "com.svaga.life.WIDGET_TICK"
        private val ROWS = intArrayOf(R.id.w_r0, R.id.w_r1, R.id.w_r2, R.id.w_r3, R.id.w_r4)

        /** Redraws every placed widget; called after the app or the widget changes the save. */
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, DayWidget::class.java))
            if (ids.isEmpty()) return
            val v = views(ctx)
            ids.forEach { mgr.updateAppWidget(it, v) }
        }

        private fun views(ctx: Context): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_day)
            val s = synchronized(Store.lock) { Store(ctx).load() }
            val today = LocalDate.now()
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.w_head, open)
            v.setOnClickPendingIntent(R.id.w_foot, open)
            val h = s.hero
            if (h == null) {
                v.setTextViewText(R.id.w_head, "Svaga Life")
                ROWS.forEach { v.setViewVisibility(it, View.GONE) }
                v.setTextViewText(R.id.w_foot, tr("Создай героя в приложении", "Create your hero in the app"))
                return v
            }
            v.setTextViewText(R.id.w_head, "${h.name} · LV ${Rules.heroLevel(s).level} · 🪙 ${Rules.gold(s)}")
            val rituals = s.rituals.filter { !it.archived }
            // unticked first, so the widget shows what's left to do
            val shown = rituals.sortedBy { Rules.doneOn(s, it.id, today) }.take(ROWS.size)
            ROWS.forEachIndexed { i, rowId ->
                val r = shown.getOrNull(i)
                if (r == null) {
                    v.setViewVisibility(rowId, View.GONE)
                    return@forEachIndexed
                }
                val done = Rules.doneOn(s, r.id, today)
                v.setViewVisibility(rowId, View.VISIBLE)
                v.setTextViewText(rowId, (if (done) "✅  " else "⬜  ") + r.emoji + " " + r.title)
                v.setTextColor(rowId, if (done) 0xFF9AA3B5.toInt() else 0xFFF2F4F8.toInt())
                val pi = if (done) open else PendingIntent.getBroadcast(
                    ctx, r.id.hashCode(),
                    Intent(ctx, DayWidget::class.java).setAction(ACTION_TICK).putExtra("ritual", r.id),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                v.setOnClickPendingIntent(rowId, pi)
            }
            val doneCount = rituals.count { Rules.doneOn(s, it.id, today) }
            v.setTextViewText(
                R.id.w_foot,
                when {
                    "perfect:$today" in s.granted -> tr("💎 Идеальный день!", "💎 Perfect day!")
                    rituals.isNotEmpty() && doneCount == rituals.size -> tr("Ритуалы готовы! Задания дня — в приложении", "Rituals done! Daily quests are in the app")
                    else -> tr("Сделано $doneCount из ${rituals.size} · нажми, чтобы отметить", "$doneCount of ${rituals.size} done · tap to tick")
                },
            )
            return v
        }
    }
}
