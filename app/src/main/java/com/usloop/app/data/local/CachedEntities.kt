package com.usloop.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_friends")
data class CachedFriendEntity(
    @PrimaryKey val friendId: String,
    val friendshipId: String,
    val username: String,
    val nickname: String? = null,
    val avatarPath: String? = null,
    val avatarDecor: String? = null,
    val lastMessage: String? = null,
    val lastMessageAt: String? = null,
    val hasUnread: Boolean = false,
    val relationType: String // "accepted", "incoming", "outgoing"
)

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val localId: String,
    val serverId: Long? = null,
    val sender: String,
    val receiver: String,
    val body: String,
    val vlogId: String? = null,
    val createdAt: String? = null,
    val isPending: Boolean = false
)

@Entity(tableName = "cached_profiles")
data class CachedProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val avatarPath: String? = null,
    val avatarDecor: String? = null
)

@Entity(tableName = "cached_remote_vlogs")
data class CachedRemoteVlogEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val vlogDate: String,
    val parts: Int,
    val durationMs: Long
)
