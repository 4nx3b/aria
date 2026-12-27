package com.aria.music.core.updater

import com.aria.music.BuildConfig
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

data class ReleaseUpdateInfo(
    val currentVersion: String,
    val latestTag: String,
    val updateAvailable: Boolean,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
)

/**
 * In-app GitHub Releases updater & changelog checker inspired by Sora
 * (`core/updater`, `core/changelog`). Uses read-only public GitHub API and hands off
 * APK download safely to the user's browser (no risky silent self-install permission).
 */
object AriaUpdater {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/4nx3b/aria/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Aria/${BuildConfig.VERSION_NAME}")
                .build()
            val body = AppProxy.sharedClient.newCall(req).await().use { resp ->
                if (!resp.isSuccessful) error("GitHub API HTTP ${resp.code}")
                resp.body.string()
            }
            val obj = json.parseToJsonElement(body).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = obj["html_url"]?.jsonPrimitive?.contentOrNull ?: "https://github.com/4nx3b/aria/releases/latest"
            val notes = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "No changelog notes provided." }
            val apkUrl = obj["assets"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
            val current = BuildConfig.VERSION_NAME
            ReleaseUpdateInfo(
                currentVersion = current,
                latestTag = tag,
                updateAvailable = compareVersions(tag.removePrefix("v"), current.removePrefix("v")) > 0,
                releaseNotes = notes,
                releaseUrl = url,
                apkDownloadUrl = apkUrl,
            )
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val da = pa.getOrElse(i) { 0 }
            val db = pb.getOrElse(i) { 0 }
            if (da != db) return da.compareTo(db)
        }
        return 0
    }
}
