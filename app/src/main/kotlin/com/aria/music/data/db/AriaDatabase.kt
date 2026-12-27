package com.aria.music.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        SavedAlbumEntity::class,
        FollowedArtistEntity::class,
        PlayEventEntity::class,
        SearchHistoryEntity::class,
        PinnedItemEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AriaDatabase : RoomDatabase() {
    abstract fun ariaDao(): AriaDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
