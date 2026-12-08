package com.svaga.life

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.svaga.life.core.Rules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** A daily nudge from Svaga at the time the player chose. Off by default; quiet when everything is done. */
object Reminders {
    private const val PREFS = "life_prefs"
    private const val CHANNEL = "rituals"

    fun enabled(ctx: Context) = ctx.getSharedPreferences(PREFS, 0).getBoolean("remind", false)
    fun hour(ctx: Context) = ctx.getSharedPreferences(PREFS, 0).getInt("remindHour", 19)

    fun set(ctx: Context, on: Boolean, hour: Int) {
        ctx.getSharedPreferences(PREFS, 0).edit().putBoolean("remind", on).putInt("remindHour", hour).apply()
        schedule(ctx)
    }

    private fun intent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 7, Intent(ctx, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Next run at the chosen hour (today if it is still ahead, otherwise tomorrow); inexact, so no special permission. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = intent(ctx)
        am.cancel(pi)
        if (!enabled(ctx)) return
        val now = LocalDateTime.now()
        var at = now.toLocalDate().atTime(hour(ctx), 0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    fun canNotify(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(ctx: Context) {
        val s = Store(ctx).load()
        if (s.hero == null) return
        val today = LocalDate.now()
        val left = s.rituals.filter { !it.archived && !Rules.doneOn(s, it.id, today) }
        // in the first week, a newcomer's goal that is not taken yet is worth a nudge too
        val newbie = com.svaga.life.core.Newbie.current(s, today)?.takeIf { !com.svaga.life.core.Newbie.ready(s, today, it) }
        if ((left.isEmpty() && newbie == null) || !canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Ритуалы", "Rituals"), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(tr("Свага ждёт тебя 🦊", "Svaga is waiting 🦊"))
            .setContentText(
                if (newbie != null) tr("🐣 День ${newbie.day} недели новичка: награда ждёт — ", "🐣 Newcomer day ${newbie.day}: a reward is waiting — ") + prizeLine(newbie.prize)
                else tr("Осталось ритуалов: ${left.size}. ", "Rituals left: ${left.size}. ") +
                    left.take(3).joinToString(", ") { it.emoji + " " + it.title },
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(1, n)
        } catch (e: SecurityException) {
            // the permission was taken away
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Reminders.schedule(ctx)
            return
        }
        Reminders.show(ctx)
        Reminders.schedule(ctx) // tomorrow
    }
}
