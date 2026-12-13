package com.example.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedRepoEntity::class,
        CachedFileEntity::class,
        CachedNotificationEntity::class,
        PendingActionEntity::class,
        StarredListEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GitGlassDatabase : RoomDatabase() {
    abstract fun repoDao(): RepoDao
    abstract fun fileCacheDao(): FileCacheDao
    abstract fun notificationDao(): NotificationDao
    abstract fun pendingActionDao(): PendingActionDao
    abstract fun starredListDao(): StarredListDao
}
