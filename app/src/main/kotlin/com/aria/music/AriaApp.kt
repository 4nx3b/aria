// Aria — built on top of Mochy-Music's YouTube Music streaming & login engine
// (https://github.com/realidkroo/Mochy-Music, GPL-3.0; ViviMusic/Metrolist lineage).
// UI & feature concepts inspired by Mornye, ArchiveTune, and Sora.
package com.aria.music

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.DataSaver
import com.aria.music.youtube.YTPlayerUtils
import com.aria.music.youtube.cipher.CipherDeobfuscator
import com.music.innertube.YouTube
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class AriaApp : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var preferences: AriaPreferencesRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        // Initialize Mochy's cipher deobfuscator & shared network pool for YouTube InnerTube
        CipherDeobfuscator.initialize(this)
        YouTube.configureSharedPool(AppProxy.connectionPool, AppProxy.dispatcher)

        appScope.launch {
            preferences.restoreYouTubeSession()
            if (YouTube.visitorData.isNullOrBlank()) {
                YouTube.refreshVisitorData()
            }
        }
        appScope.launch {
            preferences.settingsFlow
                .map { it.streamBackend to it.dataSaver }
                .distinctUntilChanged()
                .collect { (backend, dataSaver) ->
                    YTPlayerUtils.backend = backend
                    DataSaver.enabled = dataSaver
                }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { AppProxy.sharedClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("aria_image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
}
