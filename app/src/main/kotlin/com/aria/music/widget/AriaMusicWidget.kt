package com.aria.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.media3.common.util.UnstableApi
import com.aria.music.MainActivity
import com.aria.music.R
import com.aria.music.playback.MusicService

/**
 * Lightweight Material You Home Screen Music Widget (inspired by Mornye).
 * Uses zero background timers or oversized bitmaps to stay tiny and instant.
 */
@UnstableApi
class AriaMusicWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, lastTitle, lastArtist, lastPlaying))
        }
    }

    companion object {
        @Volatile private var lastTitle: String = "Aria"
        @Volatile private var lastArtist: String = "Tap to open music"
        @Volatile private var lastPlaying: Boolean = false

        fun updateAll(context: Context, title: String, artist: String, isPlaying: Boolean) {
            lastTitle = title
            lastArtist = artist
            lastPlaying = isPlaying
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, AriaMusicWidget::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, title, artist, isPlaying)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private fun buildViews(context: Context, title: String, artist: String, isPlaying: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aria_player)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )

            val openIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_player", true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            fun servicePendingIntent(action: String, code: Int): PendingIntent {
                val i = Intent(context, MusicService::class.java).setAction(action)
                return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    PendingIntent.getForegroundService(
                        context,
                        code,
                        i,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                } else {
                    PendingIntent.getService(
                        context,
                        code,
                        i,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
            }

            views.setOnClickPendingIntent(R.id.widget_prev, servicePendingIntent(MusicService.ACTION_WIDGET_PREV, 101))
            views.setOnClickPendingIntent(R.id.widget_play_pause, servicePendingIntent(MusicService.ACTION_WIDGET_PLAY_PAUSE, 102))
            views.setOnClickPendingIntent(R.id.widget_next, servicePendingIntent(MusicService.ACTION_WIDGET_NEXT, 103))
            return views
        }
    }
}
