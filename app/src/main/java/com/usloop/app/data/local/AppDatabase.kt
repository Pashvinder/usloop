package com.usloop.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(clip: ClipEntity)

    @Query("SELECT * FROM clips WHERE vlogDate = :date AND status = 'saved' ORDER BY startedAt ASC")
    fun observeSavedClipsForDate(date: String): Flow<List<ClipEntity>>

    @Query("SELECT COUNT(*) FROM clips WHERE vlogDate = :date AND status = 'saved'")
    fun observeSavedCountForDate(date: String): Flow<Int>

    @Query("SELECT * FROM clips WHERE vlogDate = :date AND status = 'saved' ORDER BY startedAt ASC")
    suspend fun getSavedClipsForDate(date: String): List<ClipEntity>

    @Query("SELECT * FROM clips WHERE status = 'pending'")
    suspend fun getPendingClips(): List<ClipEntity>

    @Query("SELECT * FROM clips WHERE status = 'saved'")
    suspend fun getAllSavedClips(): List<ClipEntity>

    @Query("SELECT * FROM clips WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ClipEntity?

    @Query("UPDATE clips SET status = :status, durationMs = :durationMs WHERE id = :id")
    suspend fun markStatus(id: String, status: String, durationMs: Long)

    @Query("UPDATE clips SET durationMs = :durationMs WHERE id = :id")
    suspend fun updateDuration(id: String, durationMs: Long)

    @Query("DELETE FROM clips WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT DISTINCT vlogDate FROM clips WHERE status = 'saved'")
    suspend fun getDatesWithSavedClips(): List<String>

    @Query("SELECT MAX(startedAt) FROM clips WHERE status = 'saved'")
    suspend fun getLastSavedClipTime(): Long?

    @Query("SELECT * FROM clips WHERE status = 'saved' ORDER BY startedAt DESC")
    fun observeAllSavedClips(): Flow<List<ClipEntity>>
}

@Dao
interface VlogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(vlog: VlogEntity)

    @Query("SELECT * FROM vlogs WHERE vlogDate = :date LIMIT 1")
    fun observeVlogForDate(date: String): Flow<VlogEntity?>

    @Query("SELECT * FROM vlogs WHERE vlogDate = :date LIMIT 1")
    suspend fun getVlogForDate(date: String): VlogEntity?

    @Query("SELECT * FROM vlogs ORDER BY vlogDate DESC")
    fun observeAllVlogs(): Flow<List<VlogEntity>>

    @Query("SELECT * FROM vlogs ORDER BY vlogDate DESC")
    suspend fun getAllVlogs(): List<VlogEntity>
}

@Dao
interface SocialCacheDao {
    @Query("SELECT * FROM cached_friends")
    fun observeFriends(): Flow<List<CachedFriendEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriends(list: List<CachedFriendEntity>)

    @Query("DELETE FROM cached_friends")
    suspend fun clearFriends()

    @Query(
        "SELECT * FROM cached_messages " +
            "WHERE (sender = :myId AND receiver = :friendId) OR (sender = :friendId AND receiver = :myId) " +
            "ORDER BY COALESCE(serverId, 9223372036854775807) DESC, createdAt DESC LIMIT :limit"
    )
    fun observeConversation(myId: String, friendId: String, limit: Int): Flow<List<CachedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(list: List<CachedMessageEntity>)

    @Query("DELETE FROM cached_messages WHERE localId = :localId")
    suspend fun deleteMessageByLocalId(localId: String)

    @Query("SELECT * FROM cached_profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: String): Flow<CachedProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CachedProfileEntity)

    @Query("SELECT * FROM cached_remote_vlogs")
    fun observeRemoteVlogs(): Flow<List<CachedRemoteVlogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemoteVlogs(list: List<CachedRemoteVlogEntity>)
}

@Database(
    entities = [
        ClipEntity::class,
        VlogEntity::class,
        CachedFriendEntity::class,
        CachedMessageEntity::class,
        CachedProfileEntity::class,
        CachedRemoteVlogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clipDao(): ClipDao
    abstract fun vlogDao(): VlogDao
    abstract fun socialCacheDao(): SocialCacheDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "usloop.db"
                ).fallbackToDestructiveMigration(true).build().also { instance = it }
            }
        }
    }
}
