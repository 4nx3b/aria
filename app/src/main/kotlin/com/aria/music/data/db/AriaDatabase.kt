package com.aria.music.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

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
    version = 1,
    exportSchema = false,
)
abstract class AriaDatabase : RoomDatabase() {
    abstract fun ariaDao(): AriaDao
}
