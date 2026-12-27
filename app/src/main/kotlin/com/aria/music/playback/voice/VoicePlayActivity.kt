package com.aria.music.playback.voice

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import com.aria.music.MainActivity

/**
 * Handles `android.media.action.MEDIA_PLAY_FROM_SEARCH` assistant voice requests
 * inspired by Sora (`playback/voice/VoicePlayActivity.kt`), forwarding straight into MainActivity.
 */
@UnstableApi
class VoicePlayActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val query = intent?.getStringExtra(SearchManager.QUERY).orEmpty().trim()
        val forward = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (query.isNotEmpty()) {
                putExtra("voice_play_query", query)
            }
            putExtra("open_player", true)
        }
        startActivity(forward)
        finish()
    }
}
