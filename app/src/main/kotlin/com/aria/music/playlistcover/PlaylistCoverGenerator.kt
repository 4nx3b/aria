package com.aria.music.playlistcover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Custom playlist cover generator inspired by Sora (`playlistcover/PlaylistCovers.kt`):
 * - 2x2 track-artwork mosaic collage PNG
 * - Editorial gradient + bold title / monogram PNG
 */
object PlaylistCoverGenerator {
    suspend fun generateGradientCover(
        context: Context,
        playlistId: String,
        title: String,
        topColor: Int,
        bottomColor: Int,
        monogram: String = "",
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val size = 640
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), topColor, bottomColor, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bg)

            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(42, 255, 255, 255)
            }
            canvas.drawCircle(size * 0.82f, size * 0.22f, size * 0.34f, glow)

            val label = monogram.trim().ifBlank { title.take(2).uppercase() }
            val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(72, 255, 255, 255)
                textSize = 210f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(label, 52f, 250f, monoPaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder.obtain(title.take(40), 0, title.take(40).length, titlePaint, size - 104)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(52f, size - 190f)
            layout.draw(canvas)
            canvas.restore()

            saveCover(context, playlistId, bmp)
        }.getOrNull()
    }

    suspend fun generateMosaicCover(
        context: Context,
        playlistId: String,
        thumbnailUrls: List<String>,
    ): String? = withContext(Dispatchers.IO) {
        val urls = thumbnailUrls.filter { it.isNotBlank() }.distinct().take(4)
        if (urls.isEmpty()) return@withContext null
        runCatching {
            val size = 640
            val half = size / 2f
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(android.graphics.Color.rgb(20, 18, 28))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val loaded = urls.mapNotNull { url ->
                runCatching {
                    val res = context.imageLoader.execute(
                        ImageRequest.Builder(context).data(url).size(320, 320).allowHardware(false).build(),
                    )
                    res.image?.toBitmap()
                }.getOrNull()
            }
            if (loaded.isEmpty()) {
                bmp.recycle()
                return@runCatching null
            }
            val slots = listOf(
                RectF(0f, 0f, half, half),
                RectF(half, 0f, size.toFloat(), half),
                RectF(0f, half, half, size.toFloat()),
                RectF(half, half, size.toFloat(), size.toFloat()),
            )
            slots.forEachIndexed { idx, dest ->
                canvas.drawBitmap(loaded[idx % loaded.size], null, dest, paint)
            }
            saveCover(context, playlistId, bmp)
        }.getOrNull()
    }

    private fun saveCover(context: Context, playlistId: String, bmp: Bitmap): String {
        val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
        val safeId = playlistId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "$safeId.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 92, out) }
        bmp.recycle()
        return file.toURI().toString()
    }
}
