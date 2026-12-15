package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.UserSettings
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "device_log_reminders"
    const val EXTRA_TITLE = "reminder_title"
    const val EXTRA_BODY = "reminder_body"
    const val EXTRA_NOTIFICATION_ID = "reminder_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(context: Context, id: Int, title: String, body: String) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_shield)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    fun scheduleUpcomingAlerts(
        context: Context,
        devices: List<Device>,
        settings: UserSettings
    ) {
        ensureChannel(context)
        if (!settings.notificationsEnabled || !hasNotificationPermission(context)) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val today = DateUtils.todayEpochDay()
        val strings = com.example.ui.i18n.stringsFor(com.example.ui.i18n.LanguagePrefs.load(context))

        // Schedule up to 12 nearest reminders (warranty expiry or periodic maintenance)
        val candidates = mutableListOf<Triple<Long, String, String>>()
        devices.forEach { device ->
            device.warrantyExpiryEpochDay()?.let { expiryDay ->
                val triggerDay = expiryDay - settings.warrantyAlertDays
                if (triggerDay >= today) {
                    candidates.add(
                        Triple(
                            triggerDay,
                            strings.notifWarrantyTitle(device.name),
                            strings.notifWarrantyBody(DateUtils.formatDate(expiryDay), expiryDay - today)
                        )
                    )
                }
            }
            device.nextMaintenanceEpochDay()?.let { dueDay ->
                val triggerDay = dueDay - settings.maintenanceAlertDays
                if (triggerDay >= today) {
                    candidates.add(
                        Triple(
                            triggerDay,
                            strings.notifMaintenanceTitle(device.name),
                            strings.notifMaintenanceBody(DateUtils.formatDate(dueDay))
                        )
                    )
                }
            }
        }

        candidates.sortedBy { it.first }.take(12).forEachIndexed { idx, (day, title, body) ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = DateUtils.epochDayToMillis(day)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
            }
            val triggerAt = maxOf(cal.timeInMillis, System.currentTimeMillis() + 60_000L)
            val requestCode = 5000 + idx
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_NOTIFICATION_ID, requestCode)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
    }
}
