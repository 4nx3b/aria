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

/** Wide 4x2 Now Playing App Widget (ArchiveTune #33). */
@UnstableApi
class AriaWideWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, "Aria", "Tap to resume", false))
        }
    }

    companion object {
        fun updateAll(context: Context, title: String, artist: String, isPlaying: Boolean) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, AriaWideWidget::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, title, artist, isPlaying)
                ids.forEach { mgr.updateAppWidget(it, views) }
            }
        }

        private fun buildViews(context: Context, title: String, artist: String, isPlaying: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aria_wide)
            views.setTextViewText(R.id.widget_wide_title, title.ifBlank { "Aria" })
            views.setTextViewText(R.id.widget_wide_artist, artist.ifBlank { "YouTube Music" })
            views.setTextViewText(R.id.widget_wide_status, if (isPlaying) "NOW PLAYING" else "PAUSED")
            views.setImageViewResource(
                R.id.widget_wide_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )

            val openIntent = PendingIntent.getActivity(
                context,
                10,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_player", true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_wide_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_wide_prev, svcIntent(context, MusicService.ACTION_WIDGET_PREV, 11))
            views.setOnClickPendingIntent(R.id.widget_wide_play_pause, svcIntent(context, MusicService.ACTION_WIDGET_PLAY_PAUSE, 12))
            views.setOnClickPendingIntent(R.id.widget_wide_next, svcIntent(context, MusicService.ACTION_WIDGET_NEXT, 13))
            return views
        }

        private fun svcIntent(context: Context, action: String, reqCode: Int): PendingIntent =
            PendingIntent.getService(
                context,
                reqCode,
                Intent(context, MusicService::class.java).apply { this.action = action },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
