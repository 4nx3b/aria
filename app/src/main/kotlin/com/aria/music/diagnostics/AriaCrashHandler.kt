package com.aria.music.diagnostics

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.aria.music.BuildConfig
import com.aria.music.nativecore.RustCore
import com.aria.music.youtube.PlaybackLogManager
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Uncaught exception trap & automatic crash-log exporter.
 *
 * Crash configuration is mirrored into lightweight SharedPreferences (`aria_crash_prefs`)
 * so the uncaught exception handler can synchronously save logs without touching DataStore
 * or coroutines during a failing state (including early startup or OOM crashes).
 *
 * Export priority when auto-save is enabled:
 * 1. User-selected SAF folder URI (if configured and writable).
 * 2. Public `Downloads/Aria/` via `MediaStore.Downloads` (API 29+) or legacy Downloads dir (API 24–28).
 * 3. Always saves an internal fallback copy at `filesDir/aria_crashes/latest_crash.txt`.
 */
object AriaCrashHandler {
    private const val PREFS_NAME = "aria_crash_prefs"
    private const val KEY_AUTO_SAVE = "auto_save_enabled"
    private const val KEY_FOLDER_URI = "folder_uri"
    private const val KEY_FOLDER_LABEL = "folder_label"
    private const val KEY_LAST_SAVED = "last_saved_location"

    private const val CRASH_DIR = "aria_crashes"
    private const val LATEST_FILE = "latest_crash.txt"
    const val DEFAULT_SUBFOLDER = "Aria"

    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = buildCrashReport(thread, throwable)
                writeInternalLatest(appCtx, report)
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val autoSave = prefs.getBoolean(KEY_AUTO_SAVE, true)
                if (autoSave) {
                    val customUri = prefs.getString(KEY_FOLDER_URI, "").orEmpty()
                    val customLabel = prefs.getString(KEY_FOLDER_LABEL, "").orEmpty()
                    val saved = saveReportToDestination(
                        context = appCtx,
                        report = report,
                        customTreeUri = customUri,
                        customLabel = customLabel,
                        filePrefix = "aria-crash",
                    )
                    saved.getOrNull()?.let { location ->
                        prefs.edit().putString(KEY_LAST_SAVED, location).commit()
                    }
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun syncConfig(
        context: Context,
        autoSave: Boolean,
        folderUri: String,
        folderLabel: String,
    ) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTO_SAVE, autoSave)
                .putString(KEY_FOLDER_URI, folderUri)
                .putString(KEY_FOLDER_LABEL, folderLabel)
                .apply()
        }
    }

    fun getLastSavedLocation(context: Context): String? =
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_SAVED, null)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()

    private fun buildCrashReport(thread: Thread, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        return buildString {
            appendLine("=== Aria Crash Report ===")
            appendLine("Time: $ts")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
            appendLine("Thread: ${thread.name}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("Rust DSP loaded: ${runCatching { RustCore.isAvailable }.getOrDefault(false)}")
            appendLine()
            appendLine("=== Stack Trace ===")
            appendLine(sw.toString())
            val logs = runCatching { PlaybackLogManager.logs.value.takeLast(60) }.getOrDefault(emptyList())
            if (logs.isNotEmpty()) {
                appendLine("=== Recent Playback Log ===")
                logs.forEach { e ->
                    appendLine("[${e.timestamp}] ${e.level}: ${e.message}${e.details?.let { " — $it" }.orEmpty()}")
                }
            }
        }
    }

    private fun writeInternalLatest(context: Context, report: String) {
        val dir = File(context.filesDir, CRASH_DIR).apply { mkdirs() }
        File(dir, LATEST_FILE).writeText(report)
    }

    /**
     * Writes a harmless test file into the active crash-log destination so users can verify
     * folder permissions immediately from Settings without triggering a real crash.
     */
    fun saveTestLog(
        context: Context,
        customTreeUri: String,
        customLabel: String,
    ): Result<String> {
        val report = buildString {
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
            appendLine("=== Aria Crash-Log Save Test ===")
            appendLine("Time: $ts")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("If you can read this file, automatic crash-log saving is working.")
        }
        return saveReportToDestination(
            context = context.applicationContext,
            report = report,
            customTreeUri = customTreeUri,
            customLabel = customLabel,
            filePrefix = "aria-crash-test",
        ).onSuccess { loc ->
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_SAVED, loc)
                .apply()
        }
    }

    private fun saveReportToDestination(
        context: Context,
        report: String,
        customTreeUri: String,
        customLabel: String,
        filePrefix: String,
    ): Result<String> {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "$filePrefix-$stamp.txt"
        val bytes = report.toByteArray(Charsets.UTF_8)

        // 1. Custom user-selected SAF directory
        if (customTreeUri.isNotBlank()) {
            val safResult = writeToSafTree(context, Uri.parse(customTreeUri), fileName, bytes)
            if (safResult.isSuccess) {
                val label = customLabel.ifBlank { formatFolderLabel(Uri.parse(customTreeUri)) }
                return Result.success("$label/$fileName")
            }
        }

        // 2. Default public Downloads/Aria directory
        return writeToDownloads(context, fileName, bytes)
    }

    private fun writeToSafTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        bytes: ByteArray,
    ): Result<Unit> = runCatching {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val docUri = DocumentsContract.createDocument(resolver, parentUri, "text/plain", fileName)
            ?: error("Could not create crash log in selected folder")
        resolver.openOutputStream(docUri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Could not open output stream for selected folder")
    }

    @Suppress("DEPRECATION")
    private fun writeToDownloads(
        context: Context,
        fileName: String,
        bytes: ByteArray,
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DEFAULT_SUBFOLDER"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore.Downloads insert returned null")
            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("MediaStore.Downloads output stream was null")
                val done = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(itemUri, done, null, null)
                "Downloads/$DEFAULT_SUBFOLDER/$fileName"
            } catch (e: Throwable) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        } else {
            val downloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                DEFAULT_SUBFOLDER,
            )
            if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
                error("Could not create ${downloadsDir.absolutePath}")
            }
            val outFile = File(downloadsDir, fileName)
            outFile.writeBytes(bytes)
            "Downloads/$DEFAULT_SUBFOLDER/$fileName"
        }
    }

    fun formatFolderLabel(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        if (docId.isBlank()) return "Custom folder"
        val afterColon = docId.substringAfter(':', docId).trim('/')
        return when {
            afterColon.isBlank() -> "Selected folder"
            docId.startsWith("primary:") -> "Internal/$afterColon"
            else -> afterColon
        }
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
        appendLine("Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("Rust DSP loaded: ${runCatching { RustCore.isAvailable }.getOrDefault(false)}")
        getLastSavedLocation(context)?.let { appendLine("Last auto-saved crash log: $it") }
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
