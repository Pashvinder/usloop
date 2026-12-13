package com.usloop.app.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.usloop.app.R
import com.usloop.app.UsloopApplication
import com.usloop.app.data.local.ClipRepository
import com.usloop.app.data.local.VlogEntity
import com.usloop.app.media.VlogBuilder

class BuildVlogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val vlogDate = inputData.getString(KEY_VLOG_DATE) ?: ClipRepository.todayDateString()
        val app = applicationContext as UsloopApplication
        val db = app.database

        createChannelIfNeeded(applicationContext)
        setForeground(createForegroundInfo(0))

        val clips = db.clipDao().getSavedClipsForDate(vlogDate)
        if (clips.isEmpty()) {
            return Result.failure(workDataOf(KEY_ERROR to "No saved clips for today."))
        }

        return try {
            val builder = VlogBuilder(applicationContext)
            val built = builder.buildLocalVlog(
                vlogDate = vlogDate,
                clips = clips,
                outputDir = app.clipRepository.vlogsDir,
                onProgress = { pct ->
                    setProgressAsync(workDataOf(KEY_PROGRESS to pct))
                    updateNotificationProgress(pct)
                },
                isCancelled = { isStopped }
            )

            val existing = db.vlogDao().getVlogForDate(vlogDate)
            val entity = VlogEntity(
                vlogDate = vlogDate,
                localPath = built.videoFile.absolutePath,
                thumbPath = built.thumbFile.absolutePath,
                durationMs = built.durationMs,
                builtAt = System.currentTimeMillis(),
                remoteId = existing?.remoteId,
                shared = existing?.shared ?: false,
                needsReshare = existing?.shared ?: false
            )
            db.vlogDao().upsert(entity)
            Result.success(workDataOf(KEY_PROGRESS to 100, KEY_VLOG_DATE to vlogDate))
        } catch (t: Throwable) {
            val reason = t.message ?: "Could not build vlog."
            Result.failure(workDataOf(KEY_ERROR to reason))
        }
    }

    private fun updateNotificationProgress(pct: Int) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(pct))
    }

    private fun createForegroundInfo(pct: Int): ForegroundInfo {
        val notification = buildNotification(pct)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            )
        } else {
            ForegroundInfo(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(pct: Int) =
        NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.usloop_logo)
            .setContentTitle("Making today's vlog")
            .setContentText(if (pct > 0) "$pct% complete" else "Joining your clips...")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, pct == 0)
            .build()

    companion object {
        const val CHANNEL_ID = "vlog_build"
        const val NOTIF_ID = 4101
        const val KEY_VLOG_DATE = "vlog_date"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        fun uniqueWorkName(date: String): String = "build_vlog_$date"

        fun enqueue(context: Context, vlogDate: String) {
            val req = OneTimeWorkRequestBuilder<BuildVlogWorker>()
                .setInputData(workDataOf(KEY_VLOG_DATE to vlogDate))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(vlogDate),
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        fun cancel(context: Context, vlogDate: String) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(vlogDate))
        }

        fun createChannelIfNeeded(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Making vlogs",
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(ch)
            }
        }
    }
}
