package com.example.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RepoDao {
    @Query("SELECT * FROM cached_repos WHERE category = :category ORDER BY updatedAt DESC")
    fun observeByCategory(category: String): Flow<List<CachedRepoEntity>>

    @Query("SELECT * FROM cached_repos ORDER BY cachedAtMillis DESC LIMIT 10")
    fun observeRecent(): Flow<List<CachedRepoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(repos: List<CachedRepoEntity>)

    @Query("DELETE FROM cached_repos WHERE category = :category")
    suspend fun clearCategory(category: String)

    @Query("DELETE FROM cached_repos")
    suspend fun clearAll()
}

@Dao
interface FileCacheDao {
    @Query("SELECT * FROM cached_files WHERE `key` = :key LIMIT 1")
    suspend fun getFile(key: String): CachedFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFile(file: CachedFileEntity)

    @Query("DELETE FROM cached_files")
    suspend fun clearAll()
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM cached_notifications ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CachedNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedNotificationEntity>)

    @Query("UPDATE cached_notifications SET unread = 0 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE cached_notifications SET unread = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM cached_notifications")
    suspend fun clearAll()
}

@Dao
interface PendingActionDao {
    @Query("SELECT * FROM pending_actions ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<PendingActionEntity>>

    @Query("SELECT * FROM pending_actions ORDER BY createdAtMillis ASC")
    suspend fun getAll(): List<PendingActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(action: PendingActionEntity)

    @Query("DELETE FROM pending_actions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface StarredListDao {
    @Query("SELECT * FROM starred_lists ORDER BY name ASC")
    fun observeAll(): Flow<List<StarredListEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(list: StarredListEntity)

    @Query("DELETE FROM starred_lists WHERE id = :id")
    suspend fun deleteById(id: Long)
}
