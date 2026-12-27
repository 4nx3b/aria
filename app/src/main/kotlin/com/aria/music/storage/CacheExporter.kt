package com.aria.music.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class CachedItemInfo(
    val mediaId: String,
    val cachedBytes: Long,
)

/**
 * Granular Storage Manager & offline-cache exporter inspired by Sora
 * (`ui/screens/settings/storage`): inspects individual SimpleCache items and
 * exports cached offline streams into public `Downloads/AriaMusic/`.
 */
@UnstableApi
object CacheExporter {
    fun listCachedItems(cache: SimpleCache): List<CachedItemInfo> = runCatching {
        cache.keys.mapNotNull { key ->
            val bytes = cache.getCachedSpans(key).sumOf { it.length.coerceAtLeast(0L) }
            if (bytes > 0L) CachedItemInfo(key, bytes) else null
        }.sortedByDescending { it.cachedBytes }
    }.getOrDefault(emptyList())

    suspend fun exportCachedTrackToDownloads(
        context: Context,
        cache: SimpleCache,
        mediaId: String,
        displayTitle: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = displayTitle.replace(Regex("""[\\/:*?"<>|]"""), "_").take(70).ifBlank { mediaId }
            val fileName = "$safeName.m4a"
            val ds = CacheDataSource.Factory()
                .setCache(cache)
                .setCacheReadDataSourceFactory(FileDataSource.Factory())
                .setFlags(CacheDataSource.FLAG_BLOCK_ON_CACHE)
                .createDataSource()
            val spec = DataSpec.Builder().setKey(mediaId).setUri(mediaId).build()
            val totalLen = ds.open(spec)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "audio/mp4")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AriaMusic")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore.Downloads insert failed")
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        copyDataSource(ds, out)
                    } ?: error("Output stream unavailable")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AriaMusic").apply { mkdirs() }
                    FileOutputStream(File(dir, fileName)).use { out ->
                        copyDataSource(ds, out)
                    }
                }
                "Downloads/AriaMusic/$fileName (${if (totalLen > 0) "${totalLen / 1024} KB" else "exported"})"
            } finally {
                runCatching { ds.close() }
            }
        }
    }

    private fun copyDataSource(ds: androidx.media3.datasource.DataSource, out: java.io.OutputStream) {
        val buf = ByteArray(16 * 1024)
        while (true) {
            val read = ds.read(buf, 0, buf.size)
            if (read <= 0) break
            out.write(buf, 0, read)
        }
        out.flush()
    }
}
