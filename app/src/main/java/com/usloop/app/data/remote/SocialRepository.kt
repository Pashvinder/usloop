package com.usloop.app.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.usloop.app.data.local.CachedFriendEntity
import com.usloop.app.data.local.CachedMessageEntity
import com.usloop.app.data.local.CachedProfileEntity
import com.usloop.app.data.local.CachedRemoteVlogEntity
import com.usloop.app.data.local.SocialCacheDao
import com.usloop.app.data.local.VlogDao
import com.usloop.app.media.GallerySaver
import com.usloop.app.media.VlogBuilder
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

data class CalendarDayVlogs(
    val date: String,
    val myVlog: VlogItem? = null,
    val friendVlog: VlogItem? = null
)

data class VlogItem(
    val remoteId: String?,
    val ownerId: String,
    val vlogDate: String,
    val parts: Int,
    val durationMs: Long,
    val localFilePath: String? = null,
    val localThumbPath: String? = null
)

class SocialRepository(
    private val context: Context,
    private val client: SupabaseClient,
    private val authRepository: AuthRepository,
    private val vlogDao: VlogDao,
    private val cacheDao: SocialCacheDao
) {
    private val readPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("usloop_read_markers", Context.MODE_PRIVATE)

    private val cacheRoot: File
        get() = File(context.filesDir, "cache_vlogs").apply { mkdirs() }

    fun observeCachedFriends(): Flow<List<CachedFriendEntity>> = cacheDao.observeFriends()

    fun observeCachedConversation(friendId: String, limit: Int = 30): Flow<List<CachedMessageEntity>> {
        val myId = authRepository.currentUserId().orEmpty()
        return cacheDao.observeConversation(myId, friendId, limit)
    }

    fun observeCachedProfile(userId: String): Flow<CachedProfileEntity?> =
        cacheDao.observeProfile(userId)

    suspend fun syncFriendsToCache(): Result<Triple<List<PendingRequestSummary>, List<FriendSummary>, List<PendingRequestSummary>>> {
        val res = loadFriendsAndRequests()
        res.onSuccess { (inc, acc, out) ->
            val entities = buildList {
                acc.forEach {
                    add(
                        CachedFriendEntity(
                            friendId = it.friendId,
                            friendshipId = it.friendshipId,
                            username = it.username,
                            nickname = it.nickname,
                            avatarPath = it.avatarPath,
                            avatarDecor = it.avatarDecor,
                            lastMessage = it.lastMessage,
                            lastMessageAt = it.lastMessageAt,
                            hasUnread = it.hasUnread,
                            relationType = "accepted"
                        )
                    )
                }
                inc.forEach {
                    add(
                        CachedFriendEntity(
                            friendId = it.fromUserId,
                            friendshipId = it.friendshipId,
                            username = it.fromUsername,
                            relationType = "incoming"
                        )
                    )
                }
                out.forEach {
                    add(
                        CachedFriendEntity(
                            friendId = it.fromUserId,
                            friendshipId = it.friendshipId,
                            username = it.fromUsername,
                            relationType = "outgoing"
                        )
                    )
                }
            }
            cacheDao.clearFriends()
            cacheDao.upsertFriends(entities)
        }
        return res
    }

    suspend fun syncLatestMessagesToCache(friendId: String, limit: Int = 30): Result<List<MessageDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myId = authRepository.currentUserId() ?: error("Not logged in.")
                val list = client.postgrest["messages"]
                    .select {
                        filter {
                            or {
                                and {
                                    eq("sender", myId)
                                    eq("receiver", friendId)
                                }
                                and {
                                    eq("sender", friendId)
                                    eq("receiver", myId)
                                }
                            }
                        }
                        order("id", Order.DESCENDING)
                        limit(limit.toLong())
                    }
                    .decodeList<MessageDto>()

                val cached = list.map { m ->
                    CachedMessageEntity(
                        localId = "srv_${m.id}",
                        serverId = m.id,
                        sender = m.sender,
                        receiver = m.receiver,
                        body = m.body,
                        vlogId = m.vlogId,
                        createdAt = m.createdAt,
                        isPending = false
                    )
                }
                cacheDao.upsertMessages(cached)
                val maxIncoming = list.filter { it.sender == friendId }.maxOfOrNull { it.id ?: 0L } ?: 0L
                if (maxIncoming > 0L) markConversationRead(friendId, maxIncoming)
                list
            }
        }

    suspend fun loadOlderMessagesToCache(friendId: String, oldestServerId: Long, pageSize: Int = 30): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myId = authRepository.currentUserId() ?: error("Not logged in.")
                val list = client.postgrest["messages"]
                    .select {
                        filter {
                            lt("id", oldestServerId)
                            or {
                                and {
                                    eq("sender", myId)
                                    eq("receiver", friendId)
                                }
                                and {
                                    eq("sender", friendId)
                                    eq("receiver", myId)
                                }
                            }
                        }
                        order("id", Order.DESCENDING)
                        limit(pageSize.toLong())
                    }
                    .decodeList<MessageDto>()
                val cached = list.map { m ->
                    CachedMessageEntity(
                        localId = "srv_${m.id}",
                        serverId = m.id,
                        sender = m.sender,
                        receiver = m.receiver,
                        body = m.body,
                        vlogId = m.vlogId,
                        createdAt = m.createdAt,
                        isPending = false
                    )
                }
                cacheDao.upsertMessages(cached)
                list.size
            }
        }

    suspend fun sendMessageOptimistic(
        friendId: String,
        body: String,
        vlogId: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val myId = authRepository.currentUserId() ?: return@withContext Result.failure(IllegalStateException("Not logged in."))
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("Message must be 1 to 1000 characters."))
        }
        val tempId = "pend_${java.util.UUID.randomUUID()}"
        val optimistic = CachedMessageEntity(
            localId = tempId,
            serverId = null,
            sender = myId,
            receiver = friendId,
            body = trimmed,
            vlogId = vlogId,
            createdAt = java.time.Instant.now().toString(),
            isPending = true
        )
        cacheDao.upsertMessages(listOf(optimistic))
        val res = sendMessage(friendId, trimmed, vlogId)
        if (res.isSuccess) {
            cacheDao.deleteMessageByLocalId(tempId)
            syncLatestMessagesToCache(friendId, 30)
        }
        res
    }

    suspend fun loadFriendsAndRequests(): Result<Triple<List<PendingRequestSummary>, List<FriendSummary>, List<PendingRequestSummary>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myId = authRepository.currentUserId()
                    ?: error("Not logged in.")

                val friendships = client.postgrest["friendships"]
                    .select {
                        filter {
                            or {
                                eq("requester", myId)
                                eq("addressee", myId)
                            }
                        }
                    }
                    .decodeList<FriendshipDto>()

                val otherIds = friendships.map {
                    if (it.requester == myId) it.addressee else it.requester
                }.distinct()

                val profilesById = if (otherIds.isEmpty()) {
                    emptyMap()
                } else {
                    client.postgrest["profiles"]
                        .select {
                            filter { isIn("id", otherIds) }
                        }
                        .decodeList<ProfileDto>()
                        .associateBy { it.id }
                }

                val nicknamesById = if (otherIds.isEmpty()) {
                    emptyMap()
                } else {
                    runCatching {
                        client.postgrest["nicknames"]
                            .select {
                                filter { eq("owner", myId) }
                            }
                            .decodeList<NicknameDto>()
                            .associate { it.friend to it.nickname }
                    }.getOrDefault(emptyMap())
                }

                val messages = if (otherIds.isEmpty()) {
                    emptyList()
                } else {
                    client.postgrest["messages"]
                        .select {
                            filter {
                                or {
                                    eq("sender", myId)
                                    eq("receiver", myId)
                                }
                            }
                            order("id", Order.DESCENDING)
                            limit(250)
                        }
                        .decodeList<MessageDto>()
                }

                val incoming = mutableListOf<PendingRequestSummary>()
                val outgoing = mutableListOf<PendingRequestSummary>()
                val accepted = mutableListOf<FriendSummary>()

                for (f in friendships) {
                    val otherId = if (f.requester == myId) f.addressee else f.requester
                    val username = profilesById[otherId]?.username ?: "friend"
                    when {
                        f.status == "pending" && f.addressee == myId -> {
                            incoming.add(PendingRequestSummary(f.id, otherId, username))
                        }
                        f.status == "pending" && f.requester == myId -> {
                            outgoing.add(PendingRequestSummary(f.id, otherId, username))
                        }
                        f.status == "accepted" -> {
                            val convoMsgs = messages.filter {
                                (it.sender == myId && it.receiver == otherId) ||
                                    (it.sender == otherId && it.receiver == myId)
                            }
                            val latest = convoMsgs.firstOrNull()
                            val lastIncomingId = convoMsgs.firstOrNull { it.sender == otherId }?.id ?: 0L
                            val lastSeenId = readPrefs.getLong("seen_$otherId", 0L)
                            val profile = profilesById[otherId]
                            accepted.add(
                                FriendSummary(
                                    friendshipId = f.id,
                                    friendId = otherId,
                                    username = username,
                                    nickname = nicknamesById[otherId],
                                    avatarPath = profile?.avatarPath,
                                    avatarDecor = profile?.avatarDecor,
                                    lastMessage = latest?.body,
                                    lastMessageAt = latest?.createdAt,
                                    hasUnread = lastIncomingId > lastSeenId
                                )
                            )
                        }
                    }
                }

                Triple(
                    incoming.sortedBy { it.fromUsername },
                    accepted.sortedByDescending { it.lastMessageAt ?: "" },
                    outgoing.sortedBy { it.fromUsername }
                )
            }
        }

    suspend fun getAcceptedFriends(): Result<List<FriendSummary>> {
        return loadFriendsAndRequests().map { it.second }
    }

    suspend fun sendFriendRequest(rawUsername: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Log in first.")
            val username = rawUsername.trim().lowercase()
            require(username.isNotBlank()) { "Enter a username." }

            val target = client.postgrest["profiles"]
                .select {
                    filter { eq("username", username) }
                }
                .decodeSingleOrNull<ProfileDto>()
                ?: error("No user named \"$username\".")

            if (target.id == myId) {
                error("You cannot add yourself.")
            }

            val existing = client.postgrest["friendships"]
                .select {
                    filter {
                        or {
                            and {
                                eq("requester", myId)
                                eq("addressee", target.id)
                            }
                            and {
                                eq("requester", target.id)
                                eq("addressee", myId)
                            }
                        }
                    }
                }
                .decodeSingleOrNull<FriendshipDto>()

            if (existing != null) {
                if (existing.status == "accepted") {
                    error("You and $username are already friends.")
                } else {
                    error("Friend request with $username is already pending.")
                }
            }

            client.postgrest["friendships"].insert(
                FriendshipInsertDto(requester = myId, addressee = target.id)
            )
            "Friend request sent to $username."
        }
    }

    suspend fun acceptFriendRequest(friendshipId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.postgrest["friendships"].update(
                FriendshipStatusUpdateDto(status = "accepted")
            ) {
                filter { eq("id", friendshipId) }
            }
            Unit
        }
    }

    suspend fun removeOrDeclineFriendship(friendshipId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.postgrest["friendships"].delete {
                filter { eq("id", friendshipId) }
            }
            Unit
        }
    }

    suspend fun loadMessages(friendId: String): Result<List<MessageDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Not logged in.")
            val list = client.postgrest["messages"]
                .select {
                    filter {
                        or {
                            and {
                                eq("sender", myId)
                                eq("receiver", friendId)
                            }
                            and {
                                eq("sender", friendId)
                                eq("receiver", myId)
                            }
                        }
                    }
                    order("id", Order.ASCENDING)
                    limit(500)
                }
                .decodeList<MessageDto>()

            val maxIncoming = list.filter { it.sender == friendId }.maxOfOrNull { it.id ?: 0L } ?: 0L
            if (maxIncoming > 0L) {
                markConversationRead(friendId, maxIncoming)
            }
            list
        }
    }

    fun markConversationRead(friendId: String, latestIncomingId: Long) {
        val current = readPrefs.getLong("seen_$friendId", 0L)
        if (latestIncomingId > current) {
            readPrefs.edit().putLong("seen_$friendId", latestIncomingId).apply()
        }
    }

    suspend fun sendMessage(
        friendId: String,
        body: String,
        vlogId: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Not logged in.")
            val trimmed = body.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 1000) {
                "Message must be 1 to 1000 characters."
            }
            client.postgrest["messages"].insert(
                MessageInsertDto(
                    sender = myId,
                    receiver = friendId,
                    body = trimmed,
                    vlogId = vlogId
                )
            )
            Unit
        }
    }

    suspend fun fetchVlogById(vlogId: String): VlogDto? = withContext(Dispatchers.IO) {
        runCatching {
            client.postgrest["vlogs"]
                .select {
                    filter { eq("id", vlogId) }
                }
                .decodeSingleOrNull<VlogDto>()
        }.getOrNull()
    }

    suspend fun loadCalendarVlogs(friendId: String?): Result<Map<String, CalendarDayVlogs>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myId = authRepository.currentUserId()
                val localVlogs = vlogDao.getAllVlogs().associateBy { it.vlogDate }

                val remoteVlogs = if (myId != null) {
                    runCatching {
                        client.postgrest["vlogs"]
                            .select {
                                order("vlog_date", Order.DESCENDING)
                            }
                            .decodeList<VlogDto>()
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                val myRemoteByDate = if (myId != null) {
                    remoteVlogs.filter { it.owner == myId }.associateBy { it.vlogDate }
                } else {
                    emptyMap()
                }
                val friendByDate = if (friendId != null) {
                    remoteVlogs.filter { it.owner == friendId }.associateBy { it.vlogDate }
                } else {
                    emptyMap()
                }

                val allDates = (localVlogs.keys + myRemoteByDate.keys + friendByDate.keys).toSortedSet()
                val map = mutableMapOf<String, CalendarDayVlogs>()

                for (date in allDates) {
                    val local = localVlogs[date]
                    val myRemote = myRemoteByDate[date]
                    val myItem = when {
                        local != null && File(local.localPath).exists() -> VlogItem(
                            remoteId = local.remoteId ?: myRemote?.id,
                            ownerId = myId ?: "local",
                            vlogDate = date,
                            parts = myRemote?.parts ?: 1,
                            durationMs = local.durationMs,
                            localFilePath = local.localPath,
                            localThumbPath = local.thumbPath
                        )
                        myRemote != null -> VlogItem(
                            remoteId = myRemote.id,
                            ownerId = myRemote.owner,
                            vlogDate = date,
                            parts = myRemote.parts,
                            durationMs = myRemote.durationMs
                        )
                        else -> null
                    }
                    val fRemote = friendByDate[date]
                    val friendItem = fRemote?.let {
                        VlogItem(
                            remoteId = it.id,
                            ownerId = it.owner,
                            vlogDate = date,
                            parts = it.parts,
                            durationMs = it.durationMs
                        )
                    }
                    if (myItem != null || friendItem != null) {
                        map[date] = CalendarDayVlogs(date, myItem, friendItem)
                    }
                }
                map
            }
        }

    suspend fun getOrDownloadThumb(ownerId: String, vlogId: String): File? =
        withContext(Dispatchers.IO) {
            val dir = File(cacheRoot, vlogId).apply { mkdirs() }
            val thumb = File(dir, "thumb.jpg")
            if (thumb.exists() && thumb.length() > 0L) return@withContext thumb

            runCatching {
                val bytes = client.storage["vlogs"].downloadAuthenticated("$ownerId/$vlogId/thumb.jpg")
                thumb.writeBytes(bytes)
                thumb
            }.getOrNull()
        }

    suspend fun getOrDownloadVlogParts(vlog: VlogItem): Result<List<File>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val localPath = vlog.localFilePath
                if (localPath != null && File(localPath).exists()) {
                    return@runCatching listOf(File(localPath))
                }
                val remoteId = vlog.remoteId ?: error("Vlog has no remote ID.")
                val dir = File(cacheRoot, remoteId).apply { mkdirs() }
                val files = mutableListOf<File>()
                val count = vlog.parts.coerceAtLeast(1)
                for (i in 1..count) {
                    val partFile = File(dir, "part$i.mp4")
                    if (!partFile.exists() || partFile.length() <= 0L) {
                        val bytes = client.storage["vlogs"]
                            .downloadAuthenticated("${vlog.ownerId}/$remoteId/part$i.mp4")
                        partFile.writeBytes(bytes)
                    }
                    files.add(partFile)
                }
                files
            }
        }

    suspend fun saveVlogItemToGallery(vlog: VlogItem): Result<String> {
        val partsResult = getOrDownloadVlogParts(vlog)
        val partFiles = partsResult.getOrElse { return Result.failure(it) }

        val fileToSave = if (partFiles.size == 1) {
            partFiles.first()
        } else {
            val dir = File(cacheRoot, vlog.remoteId ?: vlog.vlogDate).apply { mkdirs() }
            val joined = File(dir, "joined_${vlog.vlogDate}.mp4")
            if (!joined.exists() || joined.length() <= 0L) {
                VlogBuilder(context).joinPartFilesToMp4(partFiles, joined)
            }
            joined
        }
        return GallerySaver.saveVideoToMovies(
            context = context,
            sourceFile = fileToSave,
            displayName = "USLOOP_${vlog.vlogDate}.mp4"
        )
    }

    suspend fun subscribeSocialRealtime(onEvent: suspend () -> Unit) {
        val channel = client.realtime.channel("usloop-social")
        val msgFlow: Flow<PostgresAction> = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "messages"
        }
        val friendFlow: Flow<PostgresAction> = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "friendships"
        }
        val shareFlow: Flow<PostgresAction> = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "vlog_shares"
        }
        channel.subscribe()
        merge(msgFlow, friendFlow, shareFlow)
            .map { Unit }
            .collect { onEvent() }
    }

    suspend fun unsubscribeRealtime() {
        runCatching { client.realtime.removeAllChannels() }
    }

    suspend fun getProfile(userId: String): ProfileDto? = withContext(Dispatchers.IO) {
        runCatching {
            client.postgrest["profiles"]
                .select { filter { eq("id", userId) } }
                .decodeSingleOrNull<ProfileDto>()
        }.getOrNull()
    }

    suspend fun updateMyAvatarDecor(decor: String?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Not logged in.")
            val current = getProfile(myId)
            client.postgrest["profiles"].update(
                ProfileAvatarUpdateDto(
                    avatarPath = current?.avatarPath,
                    avatarDecor = decor?.takeIf { it != "none" }
                )
            ) {
                filter { eq("id", myId) }
            }
            Unit
        }
    }

    suspend fun uploadMyAvatar(jpegBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val myId = authRepository.currentUserId() ?: error("Not logged in.")
            val path = "$myId/avatar.jpg"
            client.storage["avatars"].upload(path, jpegBytes) {
                upsert = true
            }
            val current = getProfile(myId)
            client.postgrest["profiles"].update(
                ProfileAvatarUpdateDto(
                    avatarPath = path,
                    avatarDecor = current?.avatarDecor
                )
            ) {
                filter { eq("id", myId) }
            }
            File(cacheRoot, "avatar_$myId.jpg").writeBytes(jpegBytes)
            path
        }
    }

    suspend fun getOrDownloadAvatar(userId: String, avatarPath: String?): File? =
        withContext(Dispatchers.IO) {
            if (avatarPath.isNullOrBlank()) return@withContext null
            val cached = File(cacheRoot, "avatar_$userId.jpg")
            if (cached.exists() && cached.length() > 0L) return@withContext cached
            runCatching {
                val bytes = client.storage["avatars"].downloadAuthenticated(avatarPath)
                cached.writeBytes(bytes)
                cached
            }.getOrNull()
        }

    suspend fun getNickname(friendId: String): String? = withContext(Dispatchers.IO) {
        val myId = authRepository.currentUserId() ?: return@withContext null
        runCatching {
            client.postgrest["nicknames"]
                .select {
                    filter {
                        eq("owner", myId)
                        eq("friend", friendId)
                    }
                }
                .decodeSingleOrNull<NicknameDto>()
                ?.nickname
        }.getOrNull()
    }

    suspend fun setNickname(friendId: String, rawNickname: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myId = authRepository.currentUserId() ?: error("Not logged in.")
                val trimmed = rawNickname.trim().take(30)
                if (trimmed.isEmpty()) {
                    client.postgrest["nicknames"].delete {
                        filter {
                            eq("owner", myId)
                            eq("friend", friendId)
                        }
                    }
                } else {
                    client.postgrest["nicknames"].upsert(
                        NicknameDto(owner = myId, friend = friendId, nickname = trimmed)
                    ) {
                        onConflict = "owner,friend"
                    }
                }
                Unit
            }
        }
}
