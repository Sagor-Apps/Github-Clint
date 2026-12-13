package dev.sagor.gitx.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedRepoEntity::class,
        CachedFileEntity::class,
        CachedNotificationEntity::class,
        PendingActionEntity::class,
        StarredListEntity::class,
        ApiCacheEntity::class,
        OfflineRepoEntity::class,
        OfflineFileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GitxDatabase : RoomDatabase() {
    abstract fun repoDao(): RepoDao
    abstract fun fileCacheDao(): FileCacheDao
    abstract fun notificationDao(): NotificationDao
    abstract fun pendingActionDao(): PendingActionDao
    abstract fun starredListDao(): StarredListDao
    abstract fun apiCacheDao(): ApiCacheDao
    abstract fun offlineRepoDao(): OfflineRepoDao
}
