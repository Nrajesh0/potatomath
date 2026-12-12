package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Play-Policy compliant offline daily training reminder scheduler.
 * Uses inexact repeating alarms (no restricted SCHEDULE_EXACT_ALARM permission required).
 */
object DailyReminderScheduler {
    const val CHANNEL_ID = "navymaths_daily_reminder"
    private const val REQUEST_CODE = 4207

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Daily Speed Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Friendly daily nudges from your Potato Math companion to protect your streak."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    // Persist only the last active profile’s chosen local time, without opening an account at boot.
    private fun settings(context: Context) =
        context.getSharedPreferences("daily_reminder", Context.MODE_PRIVATE)

    fun restore(context: Context) {
        val time = settings(context).getInt("minuteOfDay", -1)
        if (time in 0..1439) scheduleDailyReminder(context, time / 60, time % 60)
    }

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        val time = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)
        settings(context).edit().putInt("minuteOfDay", time).apply()
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun cancelDailyReminder(context: Context) {
        settings(context).edit().remove("minuteOfDay").apply()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun formatTimeLabel(hour: Int, minute: Int): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return "$h12:${minute.toString().padStart(2, '0')} $amPm"
    }
}
