package com.usloop.app.data.remote

import android.content.Context
import com.usloop.app.data.local.ClipDao
import com.usloop.app.data.local.VlogDao
import com.usloop.app.data.local.VlogEntity
import com.usloop.app.media.VlogBuilder
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ShareManager(
    private val context: Context,
    private val client: SupabaseClient,
    private val authRepository: AuthRepository,
    private val clipDao: ClipDao,
    private val vlogDao: VlogDao
) {
    suspend fun shareVlogForDate(
        vlogDate: String,
        friendIds: List<String>,
        onProgress: (Int) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Log in before sharing.")
            val localVlog = vlogDao.getVlogForDate(vlogDate)
                ?: error("Make today's vlog before sharing.")
            val clips = clipDao.getSavedClipsForDate(vlogDate)
            require(friendIds.isNotEmpty()) { "Add at least one friend before sharing." }

            val exportDir = File(context.cacheDir, "share_export_$vlogDate").apply {
                deleteRecursively()
                mkdirs()
            }

            try {
                // Export <=150s, <45MB parts from the clips (or fall back to local vlog if raw clips were cleaned up after 24h)
                val partFiles = if (clips.isNotEmpty() && clips.all { File(it.path).exists() }) {
                    VlogBuilder(context).exportShareParts(
                        clips = clips,
                        workDir = exportDir,
                        onProgress = { pct -> onProgress((pct * 0.6).toInt()) }
                    )
                } else {
                    val localFile = File(localVlog.localPath)
                    require(localFile.exists() && localFile.length() <= 45L * 1024L * 1024L) {
                        "Local vlog is too large to share without clips."
                    }
                    listOf(localFile)
                }

                // Resolve existing remote vlog ID for (owner, vlogDate) if updating, else generate new UUID
                val existingRemote = client.postgrest["vlogs"]
                    .select {
                        filter {
                            eq("owner", myId)
                            eq("vlog_date", vlogDate)
                        }
                    }
                    .decodeSingleOrNull<VlogDto>()

                val vlogId = localVlog.remoteId ?: existingRemote?.id ?: UUID.randomUUID().toString()
                val isUpdate = existingRemote != null || localVlog.shared

                // Write/upsert vlogs row first so storage RLS / FK are valid (shares & messages are inserted ONLY after all parts succeed)
                val vlogRow = VlogDto(
                    id = vlogId,
                    owner = myId,
                    vlogDate = vlogDate,
                    parts = partFiles.size,
                    durationMs = localVlog.durationMs
                )
                client.postgrest["vlogs"].upsert(vlogRow) {
                    onConflict = "owner,vlog_date"
                }

                // Upload every video part + thumb.jpg
                val totalUploads = partFiles.size + 1
                partFiles.forEachIndexed { idx, file ->
                    val objectPath = "$myId/$vlogId/part${idx + 1}.mp4"
                    client.storage["vlogs"].upload(objectPath, file.readBytes()) {
                        upsert = true
                    }
                    val pct = 60 + (((idx + 1) * 30) / totalUploads)
                    onProgress(pct.coerceIn(60, 90))
                }

                val thumbFile = File(localVlog.thumbPath)
                if (thumbFile.exists()) {
                    client.storage["vlogs"].upload("$myId/$vlogId/thumb.jpg", thumbFile.readBytes()) {
                        upsert = true
                    }
                }
                onProgress(95)

                // Insert vlog_shares and send one message per friend ONLY after every part succeeded
                for (friendId in friendIds.distinct()) {
                    client.postgrest["vlog_shares"].upsert(
                        VlogShareDto(vlogId = vlogId, friend = friendId)
                    ) {
                        onConflict = "vlog_id,friend"
                        ignoreDuplicates = true
                    }
                    client.postgrest["messages"].insert(
                        MessageInsertDto(
                            sender = myId,
                            receiver = friendId,
                            body = if (isUpdate) "Updated a shared vlog" else "Shared a vlog",
                            vlogId = vlogId
                        )
                    )
                }

                vlogDao.upsert(
                    localVlog.copy(
                        remoteId = vlogId,
                        shared = true,
                        needsReshare = false
                    )
                )
                onProgress(100)
                vlogId
            } catch (t: Throwable) {
                throw IllegalStateException(friendlyShareError(t), t)
            } finally {
                exportDir.deleteRecursively()
            }
        }
    }

    private fun friendlyShareError(t: Throwable): String {
        val msg = t.message.orEmpty().lowercase()
        return when {
            "quota" in msg || "storage" in msg && ("full" in msg || "limit" in msg || "exceeded" in msg) ||
                "413" in msg || "payload too large" in msg ->
                "Cloud storage is full. Your vlog is still saved on your phone."
            "unable to resolve host" in msg || "timeout" in msg || "connect" in msg || "network" in msg ->
                "Offline right now. Upload queued and will retry when connected."
            else -> t.message ?: "Could not share vlog. Your local vlog is safe."
        }
    }
}
