package com.example.test

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        val id = intent?.getStringExtra(ReminderManager.EXTRA_ID) ?: return
        val med = MedicationStore.load(ctx).firstOrNull { it.id == id } ?: return
        ReminderManager.createChannel(ctx)

        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val taken = med.isTakenToday(MedicationStore.today())

        val markIntent = Intent(ctx, MarkTakenReceiver::class.java)
            .putExtra(ReminderManager.EXTRA_ID, id)
        val markPi = PendingIntent.getBroadcast(
            ctx,
            id.hashCode() + 1,
            markIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(ctx, ReminderManager.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(if (taken) "${med.name} — already taken today" else "Time to take ${med.name}")
            .setContentText(
                if (med.dose.isBlank())
                    if (taken) "You already marked it as taken." else "Don't forget your dose."
                else med.dose
            )
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(
                android.R.drawable.ic_menu_add,
                if (taken) "Undo" else "Mark as taken",
                markPi
            )
        nm.notify(id.hashCode(), builder.build())
    }
}
