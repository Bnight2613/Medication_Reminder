package com.example.test

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderManager.createChannel(ctx)
            MedicationStore.load(ctx).forEach { med ->
                if (med.remindersEnabled) ReminderManager.schedule(ctx, med)
            }
        }
    }
}
