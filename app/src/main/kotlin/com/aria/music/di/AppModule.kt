package com.aria.music.di

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.room.Room
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.AriaDatabase
import com.aria.music.youtube.AppProxy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AriaDatabase =
        Room.databaseBuilder(context, AriaDatabase::class.java, "aria.db")
            .addMigrations(AriaDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideDao(db: AriaDatabase): AriaDao = db.ariaDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = AppProxy.sharedClient

    @Provides
    @Singleton
    @UnstableApi
    fun provideDatabaseProvider(@ApplicationContext context: Context): DatabaseProvider =
        StandaloneDatabaseProvider(context)

    @Provides
    @Singleton
    @UnstableApi
    fun providePlayerCache(
        @ApplicationContext context: Context,
        databaseProvider: DatabaseProvider,
    ): SimpleCache {
        val dir = File(context.cacheDir, "aria_media_cache")
        return SimpleCache(
            dir,
            LeastRecentlyUsedCacheEvictor(1024L * 1024L * 1024L), // 1 GB default LRU cache
            databaseProvider,
        )
    }
}
