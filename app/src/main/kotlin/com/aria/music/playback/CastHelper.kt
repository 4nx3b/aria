package com.aria.music.playback

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Lightweight Cast & wireless output routing helper (ArchiveTune #48).
 * Opens Android's native Cast / Wireless Display settings cleanly without bundling
 * proprietary Play Services Cast SDK bloat into the APK.
 */
object CastHelper {
    fun openCastSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("android.settings.CAST_SETTINGS"),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }
}
