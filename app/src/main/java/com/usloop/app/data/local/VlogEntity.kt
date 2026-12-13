package com.usloop.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vlogs")
data class VlogEntity(
    @PrimaryKey val vlogDate: String,
    val localPath: String,
    val thumbPath: String,
    val durationMs: Long,
    val builtAt: Long,
    val remoteId: String? = null,
    val shared: Boolean = false,
    val needsReshare: Boolean = false
)
