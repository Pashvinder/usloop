package com.usloop.app.notifications

import android.Manifest
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.usloop.app.R
import com.usloop.app.UsloopApplication
import com.usloop.app.data.local.ClipRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as UsloopApplication
        ReminderScheduler.createChannels(context)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        val last = app.clipRepository.getLastSavedClipTime()
                        ReminderScheduler.rescheduleAll(context, last)
                    }

                    ReminderScheduler.ACTION_CLIP_REMINDER -> {
                        if (!app.preferences.remindersEnabled) return@launch
                        val step = intent.getIntExtra(
                            ReminderScheduler.EXTRA_STEP,
                            ReminderScheduler.STEP_ONE_HOUR
                        )
                        val anchor = intent.getLongExtra(ReminderScheduler.EXTRA_ANCHOR_CLIP_TIME, 0L)
                        val latestSaved = app.clipRepository.getLastSavedClipTime() ?: 0L

                        // Saving a clip cancels pending reminders; guard in case an old alarm fired
                        if (latestSaved > anchor && anchor > 0L) {
                            ReminderScheduler.onClipSaved(context, latestSaved)
                            return@launch
                        }

                        val now = System.currentTimeMillis()
                        val body = when (step) {
                            ReminderScheduler.STEP_ONE_HOUR -> {
                                val uname = app.authRepository.currentUsername() ?: "friend"
                                val (idx, msg) = ReminderTemplates.pickMessage(
                                    username = uname,
                                    recentIndices = app.preferences.recentReminderIndices,
                                    nowMs = now
                                )
                                app.preferences.recentReminderIndices =
                                    (app.preferences.recentReminderIndices + idx).takeLast(5)
                                msg
                            }
                            ReminderScheduler.STEP_SKIPPED -> "You skipped recording."
                            else -> "You missed this one. Your vlog has a gap."
                        }
                        postReminderNotification(
                            context = context,
                            notifId = 5001,
                            title = "USLOOP",
                            body = body,
                            targetTab = "camera"
                        )

                        when (step) {
                            ReminderScheduler.STEP_ONE_HOUR -> {
                                ReminderScheduler.scheduleStepReminder(
                                    context = context,
                                    step = ReminderScheduler.STEP_SKIPPED,
                                    anchorClipTime = anchor,
                                    triggerAtMs = now + 20L * 60_000L
                                )
                            }
                            ReminderScheduler.STEP_SKIPPED -> {
                                ReminderScheduler.scheduleStepReminder(
                                    context = context,
                                    step = ReminderScheduler.STEP_MISSED,
                                    anchorClipTime = anchor,
                                    triggerAtMs = now + 20L * 60_000L
                                )
                            }
                            else -> {
                                // Max 3 per hour; wait until next hour
                                ReminderScheduler.scheduleNextHourReminder(
                                    context = context,
                                    anchorClipTime = anchor,
                                    triggerAtMs = now + 20L * 60_000L
                                )
                            }
                        }
                    }

                    ReminderScheduler.ACTION_MAKE_VLOG_REMINDER -> {
                        if (app.preferences.remindersEnabled) {
                            val today = ClipRepository.todayDateString()
                            val clips = app.database.clipDao().getSavedClipsForDate(today)
                            val vlog = app.database.vlogDao().getVlogForDate(today)
                            if (clips.isNotEmpty() && vlog == null) {
                                postReminderNotification(
                                    context = context,
                                    notifId = 5002,
                                    title = "USLOOP",
                                    body = "Make today's vlog",
                                    targetTab = "today"
                                )
                            }
                            ReminderScheduler.scheduleDailyTime(
                                context = context,
                                hour = 21,
                                minute = 30,
                                reqCode = 1002,
                                action = ReminderScheduler.ACTION_MAKE_VLOG_REMINDER
                            )
                        }
                    }

                    ReminderScheduler.ACTION_AUTO_VLOG -> {
                        val today = ClipRepository.todayDateString()
                        app.retentionManager.runAutoVlogCatchup(
                            todayDate = today,
                            includeToday = true
                        )
                        app.retentionManager.cleanupExpiredClips(System.currentTimeMillis())
                        ReminderScheduler.scheduleDailyTime(
                            context = context,
                            hour = 23,
                            minute = 45,
                            reqCode = 1003,
                            action = ReminderScheduler.ACTION_AUTO_VLOG
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postReminderNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
        targetTab: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val pi = ReminderScheduler.openTabPendingIntent(context, targetTab, notifId)
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.usloop_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notification)
    }
}
