package com.liquidtodo.app

import android.annotation.SuppressLint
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
import java.time.LocalDate
import java.time.ZoneId

object Reminders {
    const val CH = "reminders"

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "Promemoria", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun pi(ctx: Context, t: Task): PendingIntent = PendingIntent.getBroadcast(
        ctx, t.id.hashCode(),
        Intent(ctx, ReminderReceiver::class.java).putExtra("id", t.id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun cancel(ctx: Context, t: Task) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, t))
    }

    fun nextTrigger(t: Task, now: Long): Long? {
        if (t.remindBefore < 0 || t.timeMin == null) return null
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        for (i in 0..400) {
            val d = today.plusDays(i.toLong())
            if (!t.scheduledOn(d)) continue
            val dt = d.atTime(t.timeMin / 60, t.timeMin % 60).minusMinutes(t.remindBefore.toLong())
            val ms = dt.atZone(zone).toInstant().toEpochMilli()
            if (ms > now + 1000) return ms
        }
        return null
    }

    fun scheduleOne(ctx: Context, t: Task) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val done = t.repeat == Repeat.ONCE && Store.state.value.comps.any { it.taskId == t.id }
        val ms = if (done) null else nextTrigger(t, System.currentTimeMillis())
        if (ms == null) { am.cancel(pi(ctx, t)); return }
        try {
            if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi(ctx, t))
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi(ctx, t))
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi(ctx, t))
        }
    }

    fun scheduleAll(ctx: Context) {
        Store.state.value.tasks.forEach { scheduleOne(ctx, it) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.applicationContext
        Store.reload(app)
        val id = intent.getStringExtra("id") ?: return
        val d = Store.state.value
        val t = d.tasks.find { it.id == id } ?: return
        val today = LocalDate.now()
        val allowed = Build.VERSION.SDK_INT < 33 ||
            app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed && t.visibleOn(today, d.comps) && !t.isDone(today, d.comps)) {
            Reminders.createChannel(app)
            val sec = d.sections.find { it.id == t.sectionId }
            val open = PendingIntent.getActivity(
                app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(app, Reminders.CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("${sec?.icon ?: "✅"} ${t.title}")
                .setContentText(t.subtitle(null).ifEmpty { "Promemoria" })
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            NotificationManagerCompat.from(app).notify(t.id.hashCode(), n)
        }
        if (t.repeat != Repeat.ONCE) Reminders.scheduleOne(app, t)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.reload(ctx.applicationContext)
        Reminders.scheduleAll(ctx.applicationContext)
    }
}
