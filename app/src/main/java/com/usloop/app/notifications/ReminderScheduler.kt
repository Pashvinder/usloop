package com.usloop.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.usloop.app.MainActivity
import com.usloop.app.UsloopApplication
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_REMINDERS = "usloop_reminders"
    const val CHANNEL_SOCIAL = "usloop_social"

    const val ACTION_CLIP_REMINDER = "com.usloop.app.ACTION_CLIP_REMINDER"
    const val ACTION_MAKE_VLOG_REMINDER = "com.usloop.app.ACTION_MAKE_VLOG_REMINDER"
    const val ACTION_AUTO_VLOG = "com.usloop.app.ACTION_AUTO_VLOG"

    const val EXTRA_STEP = "reminder_step"
    const val EXTRA_ANCHOR_CLIP_TIME = "anchor_clip_time"
    const val EXTRA_TARGET_TAB = "target_tab"

    const val STEP_ONE_HOUR = 1
    const val STEP_SKIPPED = 2
    const val STEP_MISSED = 3

    private const val REQ_CLIP = 1001
    private const val REQ_MAKE_VLOG = 1002
    private const val REQ_AUTO_VLOG = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_REMINDERS) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    "Clip & vlog reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        if (nm.getNotificationChannel(CHANNEL_SOCIAL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SOCIAL,
                    "Friends & messages",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    fun rescheduleAll(context: Context, lastClipTimeMs: Long? = null) {
        val app = context.applicationContext as UsloopApplication
        val prefs = app.preferences
        cancelClipReminders(context)
        cancelAlarm(context, REQ_MAKE_VLOG, ACTION_MAKE_VLOG_REMINDER)

        if (prefs.remindersEnabled) {
            val anchor = lastClipTimeMs ?: System.currentTimeMillis()
            scheduleNextHourReminder(context, anchorClipTime = anchor, triggerAtMs = anchor + 60L * 60_000L)
            scheduleDailyTime(context, hour = 21, minute = 30, reqCode = REQ_MAKE_VLOG, action = ACTION_MAKE_VLOG_REMINDER)
        }
        // 23:45 auto-vlog always runs so no day's clips are left unbuilt
        scheduleDailyTime(context, hour = 23, minute = 45, reqCode = REQ_AUTO_VLOG, action = ACTION_AUTO_VLOG)
    }

    fun onClipSaved(context: Context, clipSavedAtMs: Long) {
        cancelClipReminders(context)
        val app = context.applicationContext as UsloopApplication
        if (!app.preferences.remindersEnabled) return
        scheduleNextHourReminder(
            context = context,
            anchorClipTime = clipSavedAtMs,
            triggerAtMs = clipSavedAtMs + 60L * 60_000L
        )
    }

    fun scheduleStepReminder(
        context: Context,
        step: Int,
        anchorClipTime: Long,
        triggerAtMs: Long
    ) {
        val app = context.applicationContext as UsloopApplication
        val prefs = app.preferences
        if (!prefs.remindersEnabled) return

        val clamped = clampToActiveHours(
            targetMs = triggerAtMs,
            startHour = prefs.reminderStartHour,
            endHour = prefs.reminderEndHour
        )
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_CLIP_REMINDER
            putExtra(EXTRA_STEP, step)
            putExtra(EXTRA_ANCHOR_CLIP_TIME, anchorClipTime)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CLIP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, clamped, pi)
    }

    fun scheduleNextHourReminder(
        context: Context,
        anchorClipTime: Long,
        triggerAtMs: Long
    ) {
        scheduleStepReminder(
            context = context,
            step = STEP_ONE_HOUR,
            anchorClipTime = anchorClipTime,
            triggerAtMs = triggerAtMs
        )
    }

    fun cancelClipReminders(context: Context) {
        cancelAlarm(context, REQ_CLIP, ACTION_CLIP_REMINDER)
    }

    fun scheduleDailyTime(
        context: Context,
        hour: Int,
        minute: Int,
        reqCode: Int,
        action: String
    ) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
    }

    private fun cancelAlarm(context: Context, reqCode: Int, action: String) {
        val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun clampToActiveHours(targetMs: Long, startHour: Int, endHour: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = targetMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour < startHour) {
            cal.set(Calendar.HOUR_OF_DAY, startHour)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        } else if (hour >= endHour) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, startHour)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun openTabPendingIntent(context: Context, tabName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TAB, tabName)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
