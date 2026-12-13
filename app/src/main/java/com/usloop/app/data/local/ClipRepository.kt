package com.usloop.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

class ClipRepository(
    private val context: Context,
    private val clipDao: ClipDao,
    private val vlogDao: VlogDao
) {
    val clipsDir: File
        get() = File(context.filesDir, "clips").apply { mkdirs() }

    val vlogsDir: File
        get() = File(context.filesDir, "vlogs").apply { mkdirs() }

    fun observeTodayCount(): Flow<Int> = clipDao.observeSavedCountForDate(todayDateString())

    fun observeAllSavedClips(): Flow<List<ClipEntity>> = clipDao.observeAllSavedClips()

    fun observeClipsForDate(date: String): Flow<List<ClipEntity>> =
        clipDao.observeSavedClipsForDate(date)

    suspend fun getClipsForDate(date: String): List<ClipEntity> =
        clipDao.getSavedClipsForDate(date)

    suspend fun createPendingClip(startedAt: Long = System.currentTimeMillis()): ClipEntity {
        val id = UUID.randomUUID().toString()
        val vlogDate = localDateFromMillis(startedAt)
        val file = File(clipsDir, "clip_$id.mp4")
        val entity = ClipEntity(
            id = id,
            path = file.absolutePath,
            startedAt = startedAt,
            durationMs = 0L,
            vlogDate = vlogDate,
            status = ClipEntity.STATUS_PENDING
        )
        clipDao.upsert(entity)
        return entity
    }

    suspend fun getClip(id: String): ClipEntity? = clipDao.getById(id)

    suspend fun confirmClipPendingDuration(id: String, durationMs: Long) {
        clipDao.updateDuration(id, durationMs)
    }

    suspend fun confirmClipSaved(id: String, durationMs: Long) {
        clipDao.markStatus(id, ClipEntity.STATUS_SAVED, durationMs)
    }

    suspend fun deleteClip(id: String) = withContext(Dispatchers.IO) {
        val clip = clipDao.getById(id)
        if (clip != null) {
            runCatching { File(clip.path).delete() }
            clipDao.deleteById(id)
        }
    }

    suspend fun deleteUnsavedAndOrphanedClips() = withContext(Dispatchers.IO) {
        val pending = clipDao.getPendingClips()
        for (clip in pending) {
            runCatching { File(clip.path).delete() }
            clipDao.deleteById(clip.id)
        }
        val savedPaths = clipDao.getAllSavedClips().map { it.path }.toSet()
        clipsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in savedPaths) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun getLastSavedClipTime(): Long? = clipDao.getLastSavedClipTime()

    companion object {
        private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun localDateFromMillis(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
            return Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().format(dateFormatter)
        }

        fun todayDateString(zoneId: ZoneId = ZoneId.systemDefault()): String {
            return localDateFromMillis(System.currentTimeMillis(), zoneId)
        }
    }
}
