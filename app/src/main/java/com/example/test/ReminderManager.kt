package com.example.test

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object ReminderManager {
    const val CHANNEL_ID = "med_reminders"
    const val ACTION_REMINDER = "com.example.test.ACTION_REMINDER"
    const val EXTRA_ID = "med_id"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Medication reminders", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun reminderIntent(ctx: Context, id: String): Intent =
        Intent(ctx, ReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .putExtra(EXTRA_ID, id)

    private fun pendingIntent(ctx: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx,
            id.hashCode(),
            reminderIntent(ctx, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun schedule(ctx: Context, med: Medication) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        if (!med.remindersEnabled) {
            am.cancel(pendingIntent(ctx, med.id))
            return
        }
        createChannel(ctx)
        val parts = med.time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        val interval = 24L * 60L * 60L * 1000L
        val pi = pendingIntent(ctx, med.id)
        val exactAllowed = Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()
        if (exactAllowed) {
            am.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, interval, pi)
        } else {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, interval, pi)
        }
    }

    fun cancel(ctx: Context, med: Medication) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(ctx, med.id))
        ctx.getSystemService(NotificationManager::class.java)?.cancel(med.id.hashCode())
    }
}
