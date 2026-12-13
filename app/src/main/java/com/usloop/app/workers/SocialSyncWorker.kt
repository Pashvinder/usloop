package com.usloop.app.workers

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.usloop.app.R
import com.usloop.app.UsloopApplication
import com.usloop.app.notifications.ReminderScheduler
import java.util.concurrent.TimeUnit

class SocialSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as UsloopApplication
        if (app.authRepository.currentUserId() == null) return Result.success()

        ReminderScheduler.createChannels(applicationContext)
        val result = app.socialRepository.loadFriendsAndRequests()
        val (incoming, friends, _) = result.getOrElse { return Result.retry() }

        val unreadCount = friends.count { it.hasUnread }
        val requestCount = incoming.size

        if (requestCount > 0 || unreadCount > 0) {
            val parts = buildList {
                if (requestCount == 1) add("1 new friend request")
                else if (requestCount > 1) add("$requestCount new friend requests")
                if (unreadCount == 1) add("1 unread chat")
                else if (unreadCount > 1) add("$unreadCount unread chats")
            }
            postSocialNotification(parts.joinToString(" • "))
        }
        app.preferences.lastSocialSyncMs = System.currentTimeMillis()
        return Result.success()
    }

    private fun postSocialNotification(text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val pi = ReminderScheduler.openTabPendingIntent(applicationContext, "friends", 6001)
        val notification = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_SOCIAL)
            .setSmallIcon(R.drawable.usloop_logo)
            .setContentTitle("USLOOP")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(6001, notification)
    }

    companion object {
        private const val UNIQUE_NAME = "usloop_social_sync_15m"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<SocialSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
