// Aria — built on top of Mochy-Music's YouTube Music streaming & login engine
// (https://github.com/realidkroo/Mochy-Music, GPL-3.0; ViviMusic/Metrolist lineage).
// UI & feature concepts inspired by Mornye, ArchiveTune, and Sora.
package com.aria.music

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.os.Build
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.nativecore.RustCore
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.DataSaver
import com.aria.music.youtube.PlaybackLogManager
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
        com.aria.music.diagnostics.AriaCrashHandler.install(this)
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        Timber.i("Aria native Rust DSP core loaded: %s", RustCore.isAvailable)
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
        // Per Android bitmap-memory-analyzer guidance: because MusicService is a foreground
        // service, Android suppresses TRIM_MEMORY_UI_HIDDEN while music plays in background.
        // Observing ProcessLifecycleOwner ON_STOP guarantees timely memory eviction.
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    YTPlayerUtils.trimMemory()
                    PlaybackLogManager.trimMemory()
                    appScope.launch { YTPlayerUtils.releaseWebViews() }
                    runCatching {
                        SingletonImageLoader.get(this@AriaApp).memoryCache?.trimToSize(0L)
                    }
                }
            },
        )
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val am = getSystemService<ActivityManager>()
        val isLowRam = am?.isLowRamDevice == true
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { AppProxy.sharedClient }))
            }
            // Keep decoded cover art off the Java heap on API 26+ (GPU hardware bitmaps)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    bitmapConfig(Bitmap.Config.HARDWARE)
                    allowHardware(true)
                }
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, if (isLowRam) 0.12 else 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("aria_image_cache"))
                    .maxSizeBytes(if (isLowRam) 160L * 1024L * 1024L else 256L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // Release InnerTubeX's parsed player JS AST & older diagnostic logs when UI hides
            YTPlayerUtils.trimMemory()
            PlaybackLogManager.trimMemory()
            appScope.launch {
                YTPlayerUtils.releaseWebViews()
            }
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            runCatching {
                SingletonImageLoader.get(this).memoryCache?.trimToSize(0L)
            }
        }
    }
}
