package com.aria.music.ui.screens.recap

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.aria.music.data.db.PlayEventEntity
import com.aria.music.ui.components.ArtImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Animated Story Recap ("Aria Rewrap") inspired by Sora (`ui/screens/recap`):
 * 5 swipe/tap story slides generated purely on-device from Room play history,
 * complete with a shareable thermal receipt PNG exporter.
 */
@Composable
fun RewrapStoryScreen(
    history: List<PlayEventEntity>,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var slide by remember { mutableIntStateOf(0) }
    val totalSlides = 5

    val totalMinutes = remember(history) { (history.sumOf { it.durationPlayedMs } / 60_000L).toInt() }
    val totalPlays = history.size
    val topArtist = remember(history) {
        history.groupBy { it.artistName }.maxByOrNull { it.value.sumOf { e -> e.durationPlayedMs } }
    }
    val topTrack = remember(history) {
        history.groupBy { it.songId }.maxByOrNull { it.value.sumOf { e -> e.durationPlayedMs } }
    }
    val topFive = remember(history) {
        history.groupBy { it.songId }
            .mapValues { (_, evs) -> evs.first() to evs.sumOf { it.durationPlayedMs } }
            .values.sortedByDescending { it.second }.take(5)
    }

    val palettes = listOf(
        Color(0xFF1F1635) to Color(0xFF0A0910),
        Color(0xFF3E1838) to Color(0xFF0E0912),
        Color(0xFF0D2842) to Color(0xFF070C12),
        Color(0xFF12362C) to Color(0xFF060E0B),
        Color(0xFFFBF8F1) to Color(0xFFEDE6D6),
    )
    val (bgTop, bgBot) = palettes[slide]
    val fg = if (slide == 4) Color(0xFF1B1916) else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .clickable { slide = (slide + 1) % totalSlides }
            .padding(22.dp),
    ) {
        // Progress segments
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(totalSlides) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(if (idx <= slide) fg else fg.copy(alpha = 0.25f)),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ARIA REWRAP", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = fg.copy(alpha = 0.72f))
                IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Close, "Close recap", tint = fg)
                }
            }
        }

        AnimatedContent(
            targetState = slide,
            transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut()) },
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            label = "rewrapSlide",
        ) { idx ->
            when (idx) {
                0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your listening story", style = MaterialTheme.typography.titleLarge, color = fg.copy(alpha = 0.76f))
                    Text("$totalMinutes min", fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, color = fg, style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"))
                    Text("across $totalPlays recorded plays", style = MaterialTheme.typography.bodyLarge, color = fg.copy(alpha = 0.72f))
                }
                1 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your #1 Artist", style = MaterialTheme.typography.titleLarge, color = fg.copy(alpha = 0.76f))
                    ArtImage(topArtist?.value?.firstOrNull()?.thumbnailUrl, topArtist?.key, shape = CircleShape, modifier = Modifier.size(164.dp))
                    Text(topArtist?.key ?: "Keep listening", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = fg, textAlign = TextAlign.Center)
                    topArtist?.let {
                        Text("${it.value.sumOf { e -> e.durationPlayedMs } / 60_000L} minutes · ${it.value.size} plays", style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.72f))
                    }
                }
                2 -> {
                    val ev = topTrack?.value?.firstOrNull()
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("On Repeat", style = MaterialTheme.typography.titleLarge, color = fg.copy(alpha = 0.76f))
                        ArtImage(ev?.thumbnailUrl, ev?.title, shape = RoundedCornerShape(28.dp), modifier = Modifier.size(200.dp))
                        Text(ev?.title ?: "No plays yet", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = fg, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(ev?.artistName.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = fg.copy(alpha = 0.72f))
                    }
                }
                3 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Top 5 Tracks", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = fg, modifier = Modifier.padding(bottom = 8.dp))
                    topFive.forEachIndexed { rank, (ev, ms) ->
                        Surface(shape = RoundedCornerShape(16.dp), color = fg.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("#${rank + 1}", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = fg, fontWeight = FontWeight.ExtraBold)
                                ArtImage(ev.thumbnailUrl, ev.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(44.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.title, color = fg, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ev.artistName, color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                Text("${ms / 60_000L}m", color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                            }
                        }
                    }
                }
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ARIA LISTENING RECEIPT", style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = Color.Black, fontWeight = FontWeight.Bold)
                            Text("--------------------------------", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = Color.Gray)
                            topFive.forEachIndexed { rank, (ev, ms) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${rank + 1}. ${ev.title.take(22)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Color.Black)
                                    Text("${ms / 60_000L}m", style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Color.Black)
                                }
                            }
                            Text("--------------------------------", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = Color.Gray)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("TOTAL", style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = Color.Black, fontWeight = FontWeight.Bold)
                                Text("$totalMinutes min", style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val file = exportReceiptPng(context, totalMinutes, totalPlays, topFive.map { it.first.title to (it.second / 60_000L) })
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val i = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(i, "Share Aria Rewrap"))
                                }
                            }
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Share receipt PNG")
                    }
                }
            }
        }

        Text(
            "Tap anywhere for next slide (${slide + 1}/$totalSlides)",
            style = MaterialTheme.typography.labelSmall,
            color = fg.copy(alpha = 0.5f),
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

private suspend fun exportReceiptPng(
    context: android.content.Context,
    totalMinutes: Int,
    totalPlays: Int,
    rows: List<Pair<String, Long>>,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val w = 960
        val h = 1280
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.rgb(251, 248, 241))
        val hdr = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(24, 22, 20)
            textSize = 52f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(42, 40, 36)
            textSize = 36f
            typeface = Typeface.MONOSPACE
        }
        c.drawText("ARIA RECEIPT", 84f, 150f, hdr)
        c.drawText("PLAYS: $totalPlays   TOTAL: ${totalMinutes}m", 84f, 220f, body)
        c.drawText("--------------------------------", 84f, 280f, body)
        var y = 370f
        rows.forEachIndexed { idx, (t, m) ->
            c.drawText("${idx + 1}. ${t.take(24)}", 84f, y, body)
            c.drawText("${m}m", 770f, y, body)
            y += 76f
        }
        c.drawText("--------------------------------", 84f, y + 20f, body)
        c.drawText("MADE ON-DEVICE BY ARIA", 84f, h - 100f, body)
        val dir = File(context.cacheDir, "rewrap").apply { mkdirs() }
        val file = File(dir, "aria_rewrap_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()
        file
    }.getOrNull()
}
