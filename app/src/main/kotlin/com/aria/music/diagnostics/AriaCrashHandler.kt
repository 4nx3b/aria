package com.aria.music.diagnostics

import android.content.Context
import android.os.Build
import com.aria.music.nativecore.RustCore
import com.aria.music.youtube.PlaybackLogManager
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Uncaught exception trap & diagnostics bundle exporter (ArchiveTune #32).
 * Captures crashes atomically into `filesDir/aria_crashes/latest_crash.txt`
 * before delegating back to the system default handler.
 */
object AriaCrashHandler {
    private const val CRASH_DIR = "aria_crashes"
    private const val LATEST_FILE = "latest_crash.txt"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                writeCrashReport(appCtx, thread, throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashReport(context: Context, thread: Thread, throwable: Throwable) {
        val dir = File(context.filesDir, CRASH_DIR).apply { mkdirs() }
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        val report = buildString {
            appendLine("=== Aria Crash Report ===")
            appendLine("Time: $ts")
            appendLine("Thread: ${thread.name}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("Rust DSP loaded: ${RustCore.isAvailable}")
            appendLine()
            appendLine(sw.toString())
        }
        File(dir, LATEST_FILE).writeText(report)
    }

    fun readLatestCrash(context: Context): String? {
        val file = File(File(context.filesDir, CRASH_DIR), LATEST_FILE)
        return file.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    }

    fun clearLatestCrash(context: Context) {
        runCatching { File(File(context.filesDir, CRASH_DIR), LATEST_FILE).delete() }
    }

    fun buildDiagnosticsBundle(context: Context): String = buildString {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        appendLine("=== Aria Diagnostics Bundle ===")
        appendLine("Generated: $ts")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("Rust DSP loaded: ${RustCore.isAvailable}")
        appendLine()
        val crash = readLatestCrash(context)
        if (crash != null) {
            appendLine(crash)
            appendLine()
        } else {
            appendLine("No crash reports captured.")
            appendLine()
        }
        appendLine("=== Recent Playback Log ===")
        PlaybackLogManager.logs.value.takeLast(80).forEach { e ->
            appendLine("[${e.timestamp}] ${e.level}: ${e.message}${e.details?.let { " — $it" }.orEmpty()}")
        }
    }
}
