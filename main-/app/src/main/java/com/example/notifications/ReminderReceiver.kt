package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: return
        val id = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, 1001)
        ReminderScheduler.showNotification(context, id, title, body)
    }
}
