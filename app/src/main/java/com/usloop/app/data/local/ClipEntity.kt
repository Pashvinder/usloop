package com.usloop.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clips")
data class ClipEntity(
    @PrimaryKey val id: String,
    val path: String,
    val startedAt: Long,
    val durationMs: Long,
    val vlogDate: String,
    val status: String // "pending" or "saved"
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_SAVED = "saved"
    }
}
