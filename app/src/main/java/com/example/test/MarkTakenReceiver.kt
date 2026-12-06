package com.example.test

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class MarkTakenReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        val id = intent?.getStringExtra(ReminderManager.EXTRA_ID) ?: return
        val meds = MedicationStore.load(ctx)
        val index = meds.indexOfFirst { it.id == id }
        if (index < 0) return
        val today = MedicationStore.today()
        val wasTaken = meds[index].isTakenToday(today)
        meds[index] = meds[index].copy(lastTakenDate = if (wasTaken) null else today)
        MedicationStore.save(ctx, meds)

        ReminderManager.createChannel(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(id.hashCode())
        val builder = NotificationCompat.Builder(ctx, ReminderManager.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(
                if (wasTaken) "${meds[index].name} — unmarked" else "${meds[index].name} — marked as taken"
            )
            .setContentText(if (wasTaken) "Reminder will still fire tonight." else "Nice, you're done for today.")
            .setAutoCancel(true)
        nm.notify(id.hashCode() + 2, builder.build())
    }
}
