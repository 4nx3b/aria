package com.aria.music.ui.screens.player

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.theme.ArtworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class CardStyle(val label: String) {
    ARTWORK("Artwork"),
    MIDNIGHT("Midnight"),
    LIGHT("Paper"),
}

/** Mornye-inspired shareable lyrics card generator & Android Sharesheet exporter. */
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

    val (topColor, botColor, fgColor) = when (style) {
        CardStyle.ARTWORK -> Triple(artworkColors.midBackground, artworkColors.deepBackground, Color.White)
        CardStyle.MIDNIGHT -> Triple(Color(0xFF1A1926), Color(0xFF0A0A10), Color.White)
        CardStyle.LIGHT -> Triple(Color(0xFFF6F4F0), Color(0xFFE7E2D8), Color(0xFF18171C))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share lyric card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(topColor, botColor)))
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        lines.forEach { l ->
                            Text(
                                text = l,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = fgColor,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${track.title} · ${track.artistText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = fgColor.copy(alpha = 0.72f),
                        )
                        Text(
                            text = "ARIA",
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor.copy(alpha = 0.50f),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CardStyle.entries.forEach { s ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(
                                    if (style == s) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable { style = s }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        val file = renderLyricCardPng(
                            context = context,
                            track = track,
                            lines = lines,
                            topColor = topColor.toArgb(),
                            bottomColor = botColor.toArgb(),
                            textColor = fgColor.toArgb(),
                        )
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
                            context.startActivity(Intent.createChooser(intent, "Share lyric card"))
                        }
                        onDismiss()
                    }
                },
            ) { Text("Share PNG") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private suspend fun renderLyricCardPng(
    context: Context,
    track: MediaMetadata,
    lines: List<String>,
    topColor: Int,
    bottomColor: Int,
    textColor: Int,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w * 0.4f, h.toFloat(), topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Optional small rounded album art at top-left
        val artBmp = track.thumbnailUrl?.let { url ->
            runCatching {
                val res = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(url).size(200, 200).allowHardware(false).build(),
                )
                res.image?.toBitmap()
            }.getOrNull()
        }
        if (artBmp != null) {
            val dest = RectF(84f, 96f, 224f, 236f)
            val clipPath = android.graphics.Path().apply { addRoundRect(dest, 28f, 28f, android.graphics.Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(artBmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            alpha = 190
            textSize = 32f
        }
        canvas.drawText(track.title.take(28), if (artBmp != null) 256f else 84f, 158f, titlePaint)
        canvas.drawText(track.artistText.take(36), if (artBmp != null) 256f else 84f, 208f, subPaint)

        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val joined = lines.joinToString("\n\n")
        val layout = StaticLayout.Builder.obtain(joined, 0, joined.length, lyricPaint, w - 168)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(12f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(84f, 340f)
        layout.draw(canvas)
        canvas.restore()

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            alpha = 140
            textSize = 32f
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ARIA · YOUTUBE MUSIC", 84f, h - 88f, brandPaint)

        val dir = File(context.cacheDir, "lyric_cards").apply { mkdirs() }
        val file = File(dir, "aria_lyric_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()
        file
    }.getOrNull()
}
