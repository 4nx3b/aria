package com.aria.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.media3.common.util.UnstableApi
import com.aria.music.MainActivity
import com.aria.music.R
import com.aria.music.playback.MusicService

/** 2x2 Turntable App Widget inspired by Sora (`widget/TurntableWidgetReceiver.kt`). */
@UnstableApi
class AriaTurntableWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, "Aria", "Tap to play", false))
        }
    }

    companion object {
        fun updateAll(context: Context, title: String, artist: String, isPlaying: Boolean) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, AriaTurntableWidget::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, title, artist, isPlaying)
                ids.forEach { mgr.updateAppWidget(it, views) }
            }
        }

        private fun buildViews(context: Context, title: String, artist: String, isPlaying: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aria_turntable)
            views.setTextViewText(R.id.widget_turntable_title, title.ifBlank { "Aria" })
            views.setTextViewText(R.id.widget_turntable_artist, artist.ifBlank { "YouTube Music" })
            views.setTextViewText(R.id.widget_turntable_badge, if (isPlaying) "♪" else "●")
            views.setImageViewResource(
                R.id.widget_turntable_play,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )
            val openIntent = PendingIntent.getActivity(
                context,
                200,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_player", true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_turntable_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_turntable_play, widgetServiceIntent(context, MusicService.ACTION_WIDGET_PLAY_PAUSE, 201))
            views.setOnClickPendingIntent(R.id.widget_turntable_next, widgetServiceIntent(context, MusicService.ACTION_WIDGET_NEXT, 202))
            return views
        }
    }
}

/** 4x2 Synced-Lyric Tracker Widget inspired by Sora (`widget/WidgetLyricTracker.kt`). */
@UnstableApi
class AriaLyricWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, "Aria · Lyrics", "Play a track to see synced lyrics here", false))
        }
    }

    companion object {
        @Volatile private var lastHeader: String = ""
        @Volatile private var lastLine: String = ""
        @Volatile private var lastPlaying: Boolean = false

        fun updateAll(context: Context, trackTitle: String, lyricLine: String, isPlaying: Boolean) {
            if (trackTitle == lastHeader && lyricLine == lastLine && isPlaying == lastPlaying) return
            lastHeader = trackTitle
            lastLine = lyricLine
            lastPlaying = isPlaying
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, AriaLyricWidget::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, trackTitle, lyricLine, isPlaying)
                ids.forEach { mgr.updateAppWidget(it, views) }
            }
        }

        private fun buildViews(context: Context, header: String, lyricLine: String, isPlaying: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aria_lyric)
            views.setTextViewText(R.id.widget_lyric_track, header.ifBlank { "Aria · Lyrics" })
            views.setTextViewText(R.id.widget_lyric_line, lyricLine.ifBlank { "♪" })
            views.setImageViewResource(
                R.id.widget_lyric_play,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )
            val openIntent = PendingIntent.getActivity(
                context,
                300,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_player", true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_lyric_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_lyric_play, widgetServiceIntent(context, MusicService.ACTION_WIDGET_PLAY_PAUSE, 301))
            views.setOnClickPendingIntent(R.id.widget_lyric_next, widgetServiceIntent(context, MusicService.ACTION_WIDGET_NEXT, 302))
            return views
        }
    }
}

@UnstableApi
internal fun widgetServiceIntent(context: Context, action: String, reqCode: Int): PendingIntent {
    val i = Intent(context, MusicService::class.java).setAction(action)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        PendingIntent.getForegroundService(context, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    } else {
        PendingIntent.getService(context, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
