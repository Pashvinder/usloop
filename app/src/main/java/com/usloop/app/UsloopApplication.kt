package com.usloop.app

import android.app.Application
import com.usloop.app.data.local.AppDatabase
import com.usloop.app.data.local.AppPreferences
import com.usloop.app.data.local.ClipRepository
import com.usloop.app.data.local.ClipRetentionManager
import com.usloop.app.data.local.RoomRetentionStore
import com.usloop.app.data.local.VlogEntity
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.data.remote.ShareManager
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.data.remote.SupabaseProvider
import com.usloop.app.media.VlogBuilder
import com.usloop.app.notifications.ReminderScheduler
import com.usloop.app.workers.BuildVlogWorker
import com.usloop.app.workers.SocialSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalTime

class UsloopApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val authRepository: AuthRepository by lazy {
        AuthRepository(SupabaseProvider.client, preferences)
    }
    val socialRepository: SocialRepository by lazy {
        SocialRepository(
            this,
            SupabaseProvider.client,
            authRepository,
            database.vlogDao(),
            database.socialCacheDao()
        )
    }
    val shareManager: ShareManager by lazy {
        ShareManager(
            context = this,
            client = SupabaseProvider.client,
            authRepository = authRepository,
            clipDao = database.clipDao(),
            vlogDao = database.vlogDao()
        )
    }
    val clipRepository: ClipRepository by lazy {
        ClipRepository(this, database.clipDao(), database.vlogDao())
    }

    val retentionManager: ClipRetentionManager by lazy {
        val store = RoomRetentionStore(
            clipDao = database.clipDao(),
            vlogDao = database.vlogDao(),
            buildVlog = { date, clips ->
                runCatching {
                    val built = VlogBuilder(this).buildLocalVlog(
                        vlogDate = date,
                        clips = clips,
                        outputDir = clipRepository.vlogsDir,
                        onProgress = {},
                        isCancelled = { false }
                    )
                    val existing = database.vlogDao().getVlogForDate(date)
                    val entity = VlogEntity(
                        vlogDate = date,
                        localPath = built.videoFile.absolutePath,
                        thumbPath = built.thumbFile.absolutePath,
                        durationMs = built.durationMs,
                        builtAt = System.currentTimeMillis(),
                        remoteId = existing?.remoteId,
                        shared = existing?.shared ?: false,
                        needsReshare = existing?.shared ?: false
                    )
                    database.vlogDao().upsert(entity)
                    entity
                }.getOrNull()
            }
        )
        ClipRetentionManager(store)
    }

    override fun onCreate() {
        super.onCreate()
        BuildVlogWorker.createChannelIfNeeded(this)
        ReminderScheduler.createChannels(this)
        SocialSyncWorker.schedule(this)
        applicationScope.launch {
            clipRepository.deleteUnsavedAndOrphanedClips()
            val now = System.currentTimeMillis()
            val localTime = LocalTime.now()
            val afterCutoff = localTime.hour > 23 || (localTime.hour == 23 && localTime.minute >= 45)
            retentionManager.runAutoVlogCatchup(
                todayDate = ClipRepository.todayDateString(),
                includeToday = afterCutoff
            )
            retentionManager.cleanupExpiredClips(now)
            val lastClip = clipRepository.getLastSavedClipTime()
            ReminderScheduler.rescheduleAll(this@UsloopApplication, lastClip)
        }
    }
}
