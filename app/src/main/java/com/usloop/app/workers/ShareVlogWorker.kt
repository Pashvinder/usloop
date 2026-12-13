package com.usloop.app.workers

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.usloop.app.UsloopApplication
import java.util.concurrent.TimeUnit

class ShareVlogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val vlogDate = inputData.getString(KEY_VLOG_DATE) ?: return Result.failure()
        val app = applicationContext as UsloopApplication
        val friendIds = inputData.getNullableStringArray(KEY_FRIEND_IDS)?.filterNotNull().orEmpty()
        val resolvedFriends = if (friendIds.isNotEmpty()) {
            friendIds
        } else {
            app.socialRepository.getAcceptedFriends().getOrNull()?.map { it.friendId }.orEmpty()
        }
        if (resolvedFriends.isEmpty()) {
            return Result.failure(workDataOf(KEY_ERROR to "No accepted friends to share with."))
        }

        val res = app.shareManager.shareVlogForDate(
            vlogDate = vlogDate,
            friendIds = resolvedFriends,
            onProgress = { pct -> setProgressAsync(workDataOf(KEY_PROGRESS to pct)) }
        )
        return res.fold(
            onSuccess = { Result.success(workDataOf(KEY_PROGRESS to 100)) },
            onFailure = { err ->
                val msg = err.message ?: "Share failed."
                if (msg.contains("Offline", ignoreCase = true) && runAttemptCount < 5) {
                    Result.retry()
                } else {
                    Result.failure(workDataOf(KEY_ERROR to msg))
                }
            }
        )
    }

    companion object {
        const val KEY_VLOG_DATE = "vlog_date"
        const val KEY_FRIEND_IDS = "friend_ids"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        fun uniqueWorkName(date: String): String = "share_vlog_$date"

        fun enqueue(context: Context, vlogDate: String, friendIds: List<String>) {
            val req = OneTimeWorkRequestBuilder<ShareVlogWorker>()
                .setInputData(
                    workDataOf(
                        KEY_VLOG_DATE to vlogDate,
                        KEY_FRIEND_IDS to friendIds.toTypedArray()
                    )
                )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(vlogDate),
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
