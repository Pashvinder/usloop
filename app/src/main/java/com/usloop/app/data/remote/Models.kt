package com.usloop.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val id: String,
    val username: String,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("avatar_decor") val avatarDecor: String? = null
)

@Serializable
data class ProfileAvatarUpdateDto(
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("avatar_decor") val avatarDecor: String? = null
)

@Serializable
data class NicknameDto(
    val owner: String,
    val friend: String,
    val nickname: String
)

@Serializable
data class FriendshipDto(
    val id: String,
    val requester: String,
    val addressee: String,
    val status: String
)

@Serializable
data class FriendshipInsertDto(
    val requester: String,
    val addressee: String,
    val status: String = "pending"
)

@Serializable
data class FriendshipStatusUpdateDto(
    val status: String
)

@Serializable
data class VlogDto(
    val id: String,
    val owner: String,
    @SerialName("vlog_date") val vlogDate: String,
    val parts: Int,
    @SerialName("duration_ms") val durationMs: Long
)

@Serializable
data class VlogShareDto(
    @SerialName("vlog_id") val vlogId: String,
    val friend: String
)

@Serializable
data class MessageDto(
    val id: Long? = null,
    val sender: String,
    val receiver: String,
    val body: String,
    @SerialName("vlog_id") val vlogId: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class MessageInsertDto(
    val sender: String,
    val receiver: String,
    val body: String,
    @SerialName("vlog_id") val vlogId: String? = null
)

data class FriendSummary(
    val friendshipId: String,
    val friendId: String,
    val username: String,
    val nickname: String? = null,
    val avatarPath: String? = null,
    val avatarDecor: String? = null,
    val lastMessage: String?,
    val lastMessageAt: String?,
    val hasUnread: Boolean
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() } ?: "@$username"
}

data class PendingRequestSummary(
    val friendshipId: String,
    val fromUserId: String,
    val fromUsername: String
)
