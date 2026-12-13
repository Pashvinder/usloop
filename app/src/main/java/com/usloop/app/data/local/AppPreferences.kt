package com.usloop.app.data.local

import android.content.Context
import android.content.SharedPreferences

enum class ClipDurationOption(val seconds: Int, val label: String, val isBoomerang: Boolean = false) {
    THREE_SECONDS(3, "3s"),
    FIVE_SECONDS(5, "5s"),
    TWO_MINUTES(120, "2 min"),
    BOOMERANG(2, "Boomerang", isBoomerang = true);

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

    // null = follow phone, "light", or "dark"
    var themeMode: String?
        get() = prefs.getString(KEY_THEME_MODE, null)
        set(value) {
            if (value == null) prefs.edit().remove(KEY_THEME_MODE).apply()
            else prefs.edit().putString(KEY_THEME_MODE, value).apply()
        }

    var frontFlashWarmth: Float
        get() = prefs.getFloat(KEY_FLASH_WARMTH, 0.35f).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat(KEY_FLASH_WARMTH, value.coerceIn(0f, 1f)).apply()

    var frontFlashIntensity: Float
        get() = prefs.getFloat(KEY_FLASH_INTENSITY, 0.85f).coerceIn(0.2f, 1f)
        set(value) = prefs.edit().putFloat(KEY_FLASH_INTENSITY, value.coerceIn(0.2f, 1f)).apply()

    var recentReminderIndices: List<Int>
        get() = prefs.getString(KEY_RECENT_REMINDERS, "")
            .orEmpty()
            .split(",")
            .mapNotNull { it.toIntOrNull() }
        set(value) = prefs.edit().putString(KEY_RECENT_REMINDERS, value.takeLast(5).joinToString(",")).apply()

    companion object {
        private const val KEY_CLIP_SECONDS = "clip_seconds"
        private const val KEY_HAS_RECORDED = "has_recorded_clip"
        private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
        private const val KEY_REMINDER_START_HOUR = "reminder_start_hour"
        private const val KEY_REMINDER_END_HOUR = "reminder_end_hour"
        private const val KEY_LAST_SOCIAL_SYNC_MS = "last_social_sync_ms"
        private const val KEY_CACHED_USERNAME = "cached_username"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FLASH_WARMTH = "front_flash_warmth"
        private const val KEY_FLASH_INTENSITY = "front_flash_intensity"
        private const val KEY_RECENT_REMINDERS = "recent_reminder_indices"
    }
}
