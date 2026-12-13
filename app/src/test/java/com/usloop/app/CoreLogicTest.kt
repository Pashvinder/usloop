package com.usloop.app

import com.usloop.app.data.local.ClipEntity
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.media.VlogBuilder
import com.usloop.app.notifications.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CoreLogicTest {

    @Test
    fun `10 minute vlog partitions cleanly into whole-clip parts of at most 150 seconds`() {
        // Five 120s clips = 10 minutes (600s) + mixed short clips
        val clips = listOf(
            ClipEntity("1", "/1.mp4", 1000L, 120_000L, "2026-12-13", "saved"),
            ClipEntity("2", "/2.mp4", 2000L, 5_000L, "2026-12-13", "saved"),
            ClipEntity("3", "/3.mp4", 3000L, 120_000L, "2026-12-13", "saved"),
            ClipEntity("4", "/4.mp4", 4000L, 120_000L, "2026-12-13", "saved"),
            ClipEntity("5", "/5.mp4", 5000L, 3_000L, "2026-12-13", "saved"),
            ClipEntity("6", "/6.mp4", 6000L, 120_000L, "2026-12-13", "saved"),
            ClipEntity("7", "/7.mp4", 7000L, 120_000L, "2026-12-13", "saved")
        )

        val parts = VlogBuilder.groupClipsIntoParts(clips, maxPartDurationMs = 150_000L)

        assertTrue(parts.size >= 4)
        for (part in parts) {
            val partSum = part.sumOf { it.durationMs }
            assertTrue("Part duration $partSum exceeded 150s", partSum <= 150_000L)
        }
        assertEquals(clips.map { it.id }, parts.flatten().map { it.id })
    }

    @Test
    fun `username and password validation enforces exact rules`() {
        assertNull(AuthRepository.validateCredentials("pash_123", "secret6"))
        assertNull(AuthRepository.validateCredentials("abc", "123456"))
        assertNotNull(AuthRepository.validateCredentials("ab", "123456"))
        assertNotNull(AuthRepository.validateCredentials("BadCaps", "123456"))
        assertNotNull(AuthRepository.validateCredentials("bad-dash", "123456"))
        assertNotNull(AuthRepository.validateCredentials("valid_user", "12345"))
    }

    @Test
    fun `reminder clamping shifts overnight reminders to startHour`() {
        val lateNight = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 23, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val clamped = ReminderScheduler.clampToActiveHours(
            targetMs = lateNight.timeInMillis,
            startHour = 9,
            endHour = 22
        )
        val resultCal = Calendar.getInstance().apply { timeInMillis = clamped }
        assertEquals(14, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }
}
