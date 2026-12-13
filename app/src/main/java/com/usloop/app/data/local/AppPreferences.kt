package com.usloop.app.data.local

import android.content.Context
import android.content.SharedPreferences

enum class ClipDurationOption(val seconds: Int, val label: String) {
    THREE_SECONDS(3, "3s"),
    FIVE_SECONDS(5, "5s"),
    TWO_MINUTES(120, "2 min");

    companion object {
        fun fromSeconds(seconds: Int): ClipDurationOption {
            return entries.firstOrNull { it.seconds == seconds } ?: FIVE_SECONDS
        }
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("usloop_prefs", Context.MODE_PRIVATE)

    var lastClipDurationSeconds: Int
        get() = prefs.getInt(KEY_CLIP_SECONDS, ClipDurationOption.FIVE_SECONDS.seconds)
        set(value) = prefs.edit().putInt(KEY_CLIP_SECONDS, value).apply()

    var hasRecordedAnyClip: Boolean
        get() = prefs.getBoolean(KEY_HAS_RECORDED, false)
        set(value) = prefs.edit().putBoolean(KEY_HAS_RECORDED, value).apply()

    var remindersEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDERS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDERS_ENABLED, value).apply()

    var reminderStartHour: Int
        get() = prefs.getInt(KEY_REMINDER_START_HOUR, 9)
        set(value) = prefs.edit().putInt(KEY_REMINDER_START_HOUR, value.coerceIn(0, 23)).apply()

    var reminderEndHour: Int
        get() = prefs.getInt(KEY_REMINDER_END_HOUR, 22)
        set(value) = prefs.edit().putInt(KEY_REMINDER_END_HOUR, value.coerceIn(0, 23)).apply()

    var lastSocialSyncMs: Long
        get() = prefs.getLong(KEY_LAST_SOCIAL_SYNC_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SOCIAL_SYNC_MS, value).apply()

    var cachedUsername: String?
        get() = prefs.getString(KEY_CACHED_USERNAME, null)
        set(value) = prefs.edit().putString(KEY_CACHED_USERNAME, value).apply()

    companion object {
        private const val KEY_CLIP_SECONDS = "clip_seconds"
        private const val KEY_HAS_RECORDED = "has_recorded_clip"
        private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
        private const val KEY_REMINDER_START_HOUR = "reminder_start_hour"
        private const val KEY_REMINDER_END_HOUR = "reminder_end_hour"
        private const val KEY_LAST_SOCIAL_SYNC_MS = "last_social_sync_ms"
        private const val KEY_CACHED_USERNAME = "cached_username"
    }
}
