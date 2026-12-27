package com.aria.music.floating

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.aria.music.playback.MusicService
import kotlin.math.abs

/**
 * Lightweight opt-in Floating Lyrics Pill Overlay inspired by Sora (`floating/FloatingLyrics.kt`).
 *
 * Uses a pure Android View capsule instead of Compose inside a Service (<2 MB RAM),
 * draggable across the screen with play/pause tap & one-tap dismiss button.
 * Always guarded by explicit `Settings.canDrawOverlays(context)` check.
 */
class FloatingLyricsService : Service() {
    private var wm: WindowManager? = null
    private var overlayView: View? = null
    private var lyricTextView: TextView? = null
    private var playBtnView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        isRunning = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildAndAttachOverlay()
        lyricTextView?.text = lastLyricLine.ifBlank { "Aria · Waiting for lyrics" }
        playBtnView?.text = if (lastPlaying) "❚❚" else "▶"
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        intent?.getStringExtra(EXTRA_LINE)?.let { updateLine(it, intent.getBooleanExtra(EXTRA_PLAYING, lastPlaying)) }
        return START_NOT_STICKY
    }

    private fun buildAndAttachOverlay() {
        val density = resources.displayMetrics.density
        val padH = (16 * density).toInt()
        val padV = (10 * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padH, padV, (10 * density).toInt(), padV)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 999f * density
                setColor(Color.parseColor("#E61A1822"))
                setStroke((1 * density).toInt(), Color.parseColor("#44FFFFFF"))
            }
        }

        val textView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = (240 * density).toInt()
            text = "Aria"
        }
        lyricTextView = textView

        val playBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#FFFF82A7"))
            textSize = 14f
            setPadding((12 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
            text = "▶"
            setOnClickListener {
                val i = Intent(this@FloatingLyricsService, MusicService::class.java)
                    .setAction(MusicService.ACTION_WIDGET_PLAY_PAUSE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
            }
        }
        playBtnView = playBtn

        val closeBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#AAFFFFFF"))
            textSize = 14f
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
            text = "✕"
            setOnClickListener { stopSelf() }
        }

        root.addView(textView)
        root.addView(playBtn)
        root.addView(closeBtn)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = (120 * density).toInt()
        }
        layoutParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = startX + dx
                    params.y = (startY + dy).coerceAtLeast(0)
                    runCatching { wm?.updateViewLayout(root, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) root.performClick()
                    true
                }
                else -> false
            }
        }

        overlayView = root
        runCatching { wm?.addView(root, params) }.onFailure { stopSelf() }
    }

    private fun updateLine(line: String, playing: Boolean) {
        lyricTextView?.post {
            lyricTextView?.text = line.ifBlank { "♪" }
            playBtnView?.text = if (playing) "❚❚" else "▶"
        }
    }

    override fun onDestroy() {
        overlayView?.let { runCatching { wm?.removeView(it) } }
        overlayView = null
        lyricTextView = null
        playBtnView = null
        instance = null
        isRunning = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.aria.music.FLOATING_LYRICS_STOP"
        const val EXTRA_LINE = "extra_line"
        const val EXTRA_PLAYING = "extra_playing"

        @Volatile var isRunning: Boolean = false
            private set
        @Volatile private var instance: FloatingLyricsService? = null
        @Volatile private var lastLyricLine: String = ""
        @Volatile private var lastPlaying: Boolean = false

        fun pushUpdate(line: String, playing: Boolean) {
            lastLyricLine = line
            lastPlaying = playing
            instance?.updateLine(line, playing)
        }

        fun canDrawOverlays(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        fun start(context: Context) {
            if (!canDrawOverlays(context)) return
            runCatching {
                context.startService(Intent(context, FloatingLyricsService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FloatingLyricsService::class.java))
            }
        }
    }
}
