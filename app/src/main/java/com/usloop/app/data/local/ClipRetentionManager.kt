package com.usloop.app.data.local

import com.usloop.app.media.VlogBuilder
import java.io.File

interface RetentionStore {
    suspend fun getDatesWithSavedClips(): List<String>
    suspend fun getSavedClipsForDate(date: String): List<ClipEntity>
    suspend fun getAllSavedClips(): List<ClipEntity>
    suspend fun getVlogForDate(date: String): VlogEntity?
    suspend fun isVlogPlayable(vlog: VlogEntity): Boolean
    suspend fun buildVlogForDate(date: String): VlogEntity?
    suspend fun deleteClip(clip: ClipEntity)
}

class RoomRetentionStore(
    private val clipDao: ClipDao,
    private val vlogDao: VlogDao,
    private val buildVlog: suspend (String, List<ClipEntity>) -> VlogEntity?
) : RetentionStore {
    override suspend fun getDatesWithSavedClips(): List<String> = clipDao.getDatesWithSavedClips()

    override suspend fun getSavedClipsForDate(date: String): List<ClipEntity> =
        clipDao.getSavedClipsForDate(date)

    override suspend fun getAllSavedClips(): List<ClipEntity> = clipDao.getAllSavedClips()

    override suspend fun getVlogForDate(date: String): VlogEntity? = vlogDao.getVlogForDate(date)

    override suspend fun isVlogPlayable(vlog: VlogEntity): Boolean {
        return VlogBuilder.isFilePlayable(File(vlog.localPath))
    }

    override suspend fun buildVlogForDate(date: String): VlogEntity? {
        val clips = clipDao.getSavedClipsForDate(date)
        if (clips.isEmpty()) return null
        return buildVlog(date, clips)
    }

    override suspend fun deleteClip(clip: ClipEntity) {
        runCatching { File(clip.path).delete() }
        clipDao.deleteById(clip.id)
    }
}

class ClipRetentionManager(private val store: RetentionStore) {

    /**
     * Auto-vlog rule:
     * - Build any past date that still has saved clips and no verified playable vlog.
     * - Build today's vlog when [includeToday] is true (e.g. at/after 23:45).
     * Never auto-shares.
     */
    suspend fun runAutoVlogCatchup(todayDate: String, includeToday: Boolean) {
        val dates = store.getDatesWithSavedClips().sorted()
        for (date in dates) {
            if (date > todayDate) continue
            if (date == todayDate && !includeToday) continue

            val clips = store.getSavedClipsForDate(date)
            if (clips.isEmpty()) continue

            val existingVlog = store.getVlogForDate(date)
            val needsBuild = existingVlog == null ||
                !store.isVlogPlayable(existingVlog) ||
                clips.any { it.startedAt > existingVlog.builtAt }
            if (needsBuild) {
                store.buildVlogForDate(date)
            }
        }
    }

    /**
     * Retention rule:
     * Raw clips are deleted 24 hours after recording ONLY AFTER a vlog containing them
     * was created and verified playable. If none exists (or it does not contain the clip),
     * create/rebuild it first and only delete if the verified vlog succeeds. Never lose a clip.
     */
    suspend fun cleanupExpiredClips(nowMillis: Long) {
        val allSaved = store.getAllSavedClips()
        val expiredByDate = allSaved
            .filter { nowMillis - it.startedAt >= TWENTY_FOUR_HOURS_MS }
            .groupBy { it.vlogDate }

        for ((date, expiredClips) in expiredByDate) {
            val existingVlog = store.getVlogForDate(date)
            val missingFromVerifiedVlog = existingVlog == null ||
                !store.isVlogPlayable(existingVlog) ||
                expiredClips.any { it.startedAt > existingVlog.builtAt }

            val rebuiltVlog = if (missingFromVerifiedVlog) {
                store.buildVlogForDate(date)
            } else {
                existingVlog
            }
            val verifiedVlog = rebuiltVlog ?: existingVlog

            if (verifiedVlog != null && store.isVlogPlayable(verifiedVlog)) {
                for (clip in expiredClips) {
                    if (clip.startedAt <= verifiedVlog.builtAt) {
                        store.deleteClip(clip)
                    }
                }
            }
        }
    }

    companion object {
        const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
    }
}
