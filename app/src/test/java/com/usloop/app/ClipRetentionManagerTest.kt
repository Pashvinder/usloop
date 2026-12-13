package com.usloop.app

import com.usloop.app.data.local.ClipEntity
import com.usloop.app.data.local.ClipRetentionManager
import com.usloop.app.data.local.RetentionStore
import com.usloop.app.data.local.VlogEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipRetentionManagerTest {

    private class FakeRetentionStore(
        initialClips: List<ClipEntity>,
        initialVlogs: Map<String, VlogEntity> = emptyMap(),
        var playableDates: Set<String> = emptySet(),
        var buildSucceedsForDates: Set<String> = emptySet()
    ) : RetentionStore {
        val clips = initialClips.toMutableList()
        val vlogs = initialVlogs.toMutableMap()
        val buildCalls = mutableListOf<String>()

        override suspend fun getDatesWithSavedClips(): List<String> =
            clips.map { it.vlogDate }.distinct()

        override suspend fun getSavedClipsForDate(date: String): List<ClipEntity> =
            clips.filter { it.vlogDate == date }.sortedBy { it.startedAt }

        override suspend fun getAllSavedClips(): List<ClipEntity> = clips.toList()

        override suspend fun getVlogForDate(date: String): VlogEntity? = vlogs[date]

        override suspend fun isVlogPlayable(vlog: VlogEntity): Boolean =
            vlog.vlogDate in playableDates

        override suspend fun buildVlogForDate(date: String): VlogEntity? {
            buildCalls.add(date)
            if (date !in buildSucceedsForDates) return null
            val latest = clips.filter { it.vlogDate == date }.maxOfOrNull { it.startedAt } ?: 0L
            val built = VlogEntity(
                vlogDate = date,
                localPath = "/tmp/$date.mp4",
                thumbPath = "/tmp/thumb_$date.jpg",
                durationMs = 5000L,
                builtAt = latest + 100L
            )
            vlogs[date] = built
            playableDates = playableDates + date
            return built
        }

        override suspend fun deleteClip(clip: ClipEntity) {
            clips.removeAll { it.id == clip.id }
        }
    }

    @Test
    fun `never deletes expired clip if no vlog exists and build fails`() = runTest {
        val now = 100_000_000_000L
        val oldClip = ClipEntity(
            id = "c1",
            path = "/clips/c1.mp4",
            startedAt = now - ClipRetentionManager.TWENTY_FOUR_HOURS_MS - 1000L,
            durationMs = 5000L,
            vlogDate = "2026-12-10",
            status = ClipEntity.STATUS_SAVED
        )
        val store = FakeRetentionStore(
            initialClips = listOf(oldClip),
            buildSucceedsForDates = emptySet()
        )
        val manager = ClipRetentionManager(store)

        manager.cleanupExpiredClips(now)

        assertEquals(listOf("2026-12-10"), store.buildCalls)
        assertEquals(1, store.clips.size)
    }

    @Test
    fun `never deletes expired clip if vlog is not playable`() = runTest {
        val now = 100_000_000_000L
        val oldTime = now - ClipRetentionManager.TWENTY_FOUR_HOURS_MS - 5000L
        val oldClip = ClipEntity(
            id = "c1",
            path = "/clips/c1.mp4",
            startedAt = oldTime,
            durationMs = 5000L,
            vlogDate = "2026-12-10",
            status = ClipEntity.STATUS_SAVED
        )
        val unplayableVlog = VlogEntity(
            vlogDate = "2026-12-10",
            localPath = "/vlogs/2026-12-10.mp4",
            thumbPath = "/vlogs/thumb.jpg",
            durationMs = 5000L,
            builtAt = oldTime + 100L
        )
        val store = FakeRetentionStore(
            initialClips = listOf(oldClip),
            initialVlogs = mapOf("2026-12-10" to unplayableVlog),
            playableDates = emptySet(),
            buildSucceedsForDates = emptySet()
        )
        val manager = ClipRetentionManager(store)

        manager.cleanupExpiredClips(now)

        assertEquals(1, store.clips.size)
        assertEquals(listOf("2026-12-10"), store.buildCalls)
    }

    @Test
    fun `builds missing vlog first and then deletes expired clip once verified playable`() = runTest {
        val now = 100_000_000_000L
        val oldClip = ClipEntity(
            id = "c1",
            path = "/clips/c1.mp4",
            startedAt = now - ClipRetentionManager.TWENTY_FOUR_HOURS_MS - 5000L,
            durationMs = 5000L,
            vlogDate = "2026-12-10",
            status = ClipEntity.STATUS_SAVED
        )
        val store = FakeRetentionStore(
            initialClips = listOf(oldClip),
            buildSucceedsForDates = setOf("2026-12-10")
        )
        val manager = ClipRetentionManager(store)

        manager.cleanupExpiredClips(now)

        assertEquals(listOf("2026-12-10"), store.buildCalls)
        assertTrue(store.clips.isEmpty())
    }

    @Test
    fun `keeps clip recorded after existing vlog until vlog is rebuilt to include it`() = runTest {
        val now = 100_000_000_000L
        val earlyClipTime = now - ClipRetentionManager.TWENTY_FOUR_HOURS_MS - 10_000L
        val laterClipTime = now - ClipRetentionManager.TWENTY_FOUR_HOURS_MS - 2_000L
        val earlyClip = ClipEntity("c1", "/c1.mp4", earlyClipTime, 3000L, "2026-12-10", "saved")
        val laterClip = ClipEntity("c2", "/c2.mp4", laterClipTime, 3000L, "2026-12-10", "saved")
        val staleVlog = VlogEntity(
            vlogDate = "2026-12-10",
            localPath = "/vlogs/2026-12-10.mp4",
            thumbPath = "/vlogs/thumb.jpg",
            durationMs = 3000L,
            builtAt = earlyClipTime + 500L // built before laterClip
        )
        val store = FakeRetentionStore(
            initialClips = listOf(earlyClip, laterClip),
            initialVlogs = mapOf("2026-12-10" to staleVlog),
            playableDates = setOf("2026-12-10"),
            buildSucceedsForDates = emptySet() // rebuild fails
        )
        val manager = ClipRetentionManager(store)

        manager.cleanupExpiredClips(now)

        // earlyClip IS in the verified vlog, laterClip is NOT and must not be deleted
        assertEquals(listOf("2026-12-10"), store.buildCalls)
        assertFalse(store.clips.any { it.id == "c1" })
        assertTrue(store.clips.any { it.id == "c2" })
    }

    @Test
    fun `keeps clips younger than 24 hours even when verified vlog exists`() = runTest {
        val now = 100_000_000_000L
        val recentClip = ClipEntity(
            id = "c1",
            path = "/clips/c1.mp4",
            startedAt = now - 3_600_000L,
            durationMs = 5000L,
            vlogDate = "2026-12-13",
            status = ClipEntity.STATUS_SAVED
        )
        val vlog = VlogEntity("2026-12-13", "/v.mp4", "/t.jpg", 5000L, builtAt = now - 1000L)
        val store = FakeRetentionStore(
            initialClips = listOf(recentClip),
            initialVlogs = mapOf("2026-12-13" to vlog),
            playableDates = setOf("2026-12-13")
        )
        val manager = ClipRetentionManager(store)

        manager.cleanupExpiredClips(now)

        assertEquals(1, store.clips.size)
        assertTrue(store.buildCalls.isEmpty())
    }
}
