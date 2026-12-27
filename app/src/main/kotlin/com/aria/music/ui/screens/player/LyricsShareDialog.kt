package com.aria.music.ui.screens.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.aria.music.extensions.formatDurationSeconds
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.theme.ArtworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class CardStyle(val label: String) {
    ARTWORK("Artwork"),
    POSTER("Poster"),
    RECEIPT("Receipt"),
    MIDNIGHT("Midnight"),
    LIGHT("Paper"),
}

/**
 * Song & Lyrics Poster Share Card Maker inspired by Sora (`ui/player/share/*`):
 * 5 editorial templates (Artwork, Poster, Thermal Receipt, Midnight, Paper),
 * alignment toggle, watermark toggle, PNG share sheet, and Save to Gallery.
 */
@Composable
fun LyricsShareDialog(
    track: MediaMetadata,
    lines: List<String>,
    artworkColors: ArtworkColors,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(CardStyle.ARTWORK) }
    var centered by remember { mutableStateOf(false) }
    var showWatermark by remember { mutableStateOf(true) }

    val (topColor, botColor, fgColor) = when (style) {
        CardStyle.ARTWORK -> Triple(artworkColors.midBackground, artworkColors.deepBackground, Color.White)
        CardStyle.POSTER -> Triple(artworkColors.primary.copy(alpha = 0.85f), Color(0xFF0A090F), Color.White)
        CardStyle.RECEIPT -> Triple(Color(0xFFFBF8F1), Color(0xFFEDE6D6), Color(0xFF1E1C1A))
        CardStyle.MIDNIGHT -> Triple(Color(0xFF1A1926), Color(0xFF0A0A10), Color.White)
        CardStyle.LIGHT -> Triple(Color(0xFFF6F4F0), Color(0xFFE7E2D8), Color(0xFF18171C))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share lyric poster") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (style == CardStyle.RECEIPT) 8.dp else 24.dp))
                        .background(Brush.verticalGradient(listOf(topColor, botColor)))
                        .padding(20.dp),
                ) {
                    Column(
                        horizontalAlignment = if (centered || style == CardStyle.POSTER) Alignment.CenterHorizontally else Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (style == CardStyle.RECEIPT) {
                            Text(
                                "ARIA RECEIPT · ${track.duration.formatDurationSeconds()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = fgColor.copy(alpha = 0.65f),
                            )
                        }
                        lines.forEach { l ->
                            Text(
                                text = l,
                                style = if (style == CardStyle.RECEIPT) {
                                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                                } else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = if (centered || style == CardStyle.POSTER) TextAlign.Center else TextAlign.Start,
                                color = fgColor,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${track.title} · ${track.artistText}",
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = if (centered || style == CardStyle.POSTER) TextAlign.Center else TextAlign.Start,
                            color = fgColor.copy(alpha = 0.74f),
                        )
                        if (showWatermark) {
                            Text(
                                text = "ARIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = fgColor.copy(alpha = 0.50f),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CardStyle.entries, key = { it.name }) { s ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (style == s) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable { style = s }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Center text", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = centered, onCheckedChange = { centered = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show watermark", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = showWatermark, onCheckedChange = { showWatermark = it })
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        scope.launch {
                            val bmp = renderLyricCardBitmap(
                                context = context,
                                track = track,
                                lines = lines,
                                style = style,
                                centered = centered || style == CardStyle.POSTER,
                                showWatermark = showWatermark,
                                topColor = topColor.toArgb(),
                                bottomColor = botColor.toArgb(),
                                textColor = fgColor.toArgb(),
                            )
                            val ok = bmp != null && saveBitmapToGallery(context, bmp)
                            bmp?.recycle()
                            Toast.makeText(context, if (ok) "Saved to Pictures/Aria" else "Save failed", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    },
                ) { Text("Save") }
                Button(
                    onClick = {
                        scope.launch {
                            val bmp = renderLyricCardBitmap(
                                context = context,
                                track = track,
                                lines = lines,
                                style = style,
                                centered = centered || style == CardStyle.POSTER,
                                showWatermark = showWatermark,
                                topColor = topColor.toArgb(),
                                bottomColor = botColor.toArgb(),
                                textColor = fgColor.toArgb(),
                            )
                            val file = bmp?.let { writeCachePng(context, it) }
                            bmp?.recycle()
                            if (file != null) {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file,
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share lyric poster"))
                            }
                            onDismiss()
                        }
                    },
                ) { Text("Share PNG") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private suspend fun renderLyricCardBitmap(
    context: Context,
    track: MediaMetadata,
    lines: List<String>,
    style: CardStyle,
    centered: Boolean,
    showWatermark: Boolean,
    topColor: Int,
    bottomColor: Int,
    textColor: Int,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w * 0.4f, h.toFloat(), topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val artBmp = track.thumbnailUrl?.let { url ->
            runCatching {
                val res = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(url).size(if (style == CardStyle.POSTER) 540 else 200).allowHardware(false).build(),
                )
                res.image?.toBitmap()
            }.getOrNull()
        }

        if (style == CardStyle.POSTER && artBmp != null) {
            val dest = RectF(0f, 0f, w.toFloat(), h * 0.62f)
            canvas.drawBitmap(artBmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 110 })
            val fadePaint = Paint().apply {
                shader = LinearGradient(0f, h * 0.25f, 0f, h * 0.68f, android.graphics.Color.TRANSPARENT, bottomColor, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, h * 0.25f, w.toFloat(), h * 0.70f, fadePaint)
        } else if (artBmp != null && style != CardStyle.RECEIPT) {
            val dest = RectF(84f, 96f, 224f, 236f)
            val clipPath = android.graphics.Path().apply { addRoundRect(dest, 28f, 28f, android.graphics.Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(artBmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val family = if (style == CardStyle.RECEIPT) Typeface.MONOSPACE else Typeface.DEFAULT
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 42f
            typeface = Typeface.create(family, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            alpha = 190
            textSize = 32f
            typeface = family
        }
        val textX = if (artBmp != null && style != CardStyle.POSTER && style != CardStyle.RECEIPT) 256f else 84f
        canvas.drawText(track.title.take(28), textX, 158f, titlePaint)
        canvas.drawText(track.artistText.take(36), textX, 208f, subPaint)

        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = if (style == CardStyle.RECEIPT) 44f else 62f
            typeface = Typeface.create(family, Typeface.BOLD)
        }
        val joined = lines.joinToString("\n\n")
        val align = if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
        val layout = StaticLayout.Builder.obtain(joined, 0, joined.length, lyricPaint, w - 168)
            .setAlignment(align)
            .setLineSpacing(12f, 1.12f)
            .build()
        canvas.save()
        canvas.translate(84f, if (style == CardStyle.POSTER) 540f else 340f)
        layout.draw(canvas)
        canvas.restore()

        // Thermal receipt barcode footer
        if (style == CardStyle.RECEIPT) {
            val barPaint = Paint().apply { color = textColor; alpha = 190 }
            var bx = 84f
            val seed = track.id.hashCode()
            var i = 0
            while (bx < w - 84f) {
                val barW = if (((seed shr (i % 16)) xor i) and 1 == 0) 6f else 12f
                canvas.drawRect(bx, h - 220f, bx + barW, h - 140f, barPaint)
                bx += barW + 8f
                i++
            }
        }

        if (showWatermark) {
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                alpha = 140
                textSize = 32f
                letterSpacing = 0.16f
                typeface = Typeface.create(family, Typeface.BOLD)
            }
            canvas.drawText("ARIA · YOUTUBE MUSIC", 84f, h - 82f, brandPaint)
        }
        bmp
    }.getOrNull()
}

private fun writeCachePng(context: Context, bmp: Bitmap): File? = runCatching {
    val dir = File(context.cacheDir, "lyric_cards").apply { mkdirs() }
    val file = File(dir, "aria_lyric_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
    file
}.getOrNull()

private suspend fun saveBitmapToGallery(context: Context, bmp: Bitmap): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val fileName = "aria_poster_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aria")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) } ?: return@runCatching false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            true
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Aria").apply { mkdirs() }
            FileOutputStream(File(dir, fileName)).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
            true
        }
    }.getOrDefault(false)
}
