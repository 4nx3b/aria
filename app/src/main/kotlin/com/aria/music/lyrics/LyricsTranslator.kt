package com.aria.music.lyrics

import com.aria.music.models.LyricsData
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.Locale

data class LyricsTranslateConfig(
    val targetLang: String = "en",
    val aiEndpoint: String = "",
    val aiApiKey: String = "",
    val aiModel: String = "gpt-4o-mini",
)

/**
 * Translates lyric lines using either a user-configured OpenAI-compatible AI endpoint
 * or free public translation fallback (`translate.googleapis.com/translate_a/single`).
 * Also provides `.lrc` & clean `.txt` export formatters (Wave 2 #15 & #16).
 */
object LyricsTranslator {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = AppProxy.sharedClient
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun translateLines(
        lines: List<String>,
        config: LyricsTranslateConfig,
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = lines.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) return@runCatching cleaned

            if (config.aiEndpoint.isNotBlank() && config.aiApiKey.isNotBlank()) {
                translateViaOpenAiCompat(cleaned, config)
            } else {
                translateViaPublicGtx(cleaned, config.targetLang.ifBlank { "en" })
            }
        }
    }

    private suspend fun translateViaOpenAiCompat(
        lines: List<String>,
        config: LyricsTranslateConfig,
    ): List<String> {
        val base = config.aiEndpoint.trim().trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val numbered = lines.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString("\n")
        val payload = buildJsonObject {
            put("model", config.aiModel.ifBlank { "gpt-4o-mini" })
            put("temperature", 0.2)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", "Translate each numbered lyric line naturally into language code '${config.targetLang}'. Keep exact line count and numbering (1., 2., ...). Return only translated lines.")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", numbered)
                        },
                    )
                },
            )
        }.toString()
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.aiApiKey.trim()}")
            .header("User-Agent", "Aria/1.0")
            .post(payload.toRequestBody(jsonType))
            .build()
        val body = http.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) error("Translation API returned HTTP ${resp.code}")
            resp.body.string()
        }
        val content = json.parseToJsonElement(body).jsonObject["choices"]
            ?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: error("Empty AI translation response")
        val parsed = content.lines().map { it.replace(Regex("""^\d+[.):]\s*"""), "").trim() }
        return List(lines.size) { idx ->
            if (lines[idx].isBlank()) "" else parsed.getOrNull(idx).orEmpty().ifBlank { lines[idx] }
        }
    }

    private suspend fun translateViaPublicGtx(
        lines: List<String>,
        targetLang: String,
    ): List<String> {
        val joined = lines.joinToString("\n")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" +
            "${URLEncoder.encode(targetLang, "UTF-8")}&dt=t&q=${URLEncoder.encode(joined, "UTF-8")}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Aria/1.0")
            .build()
        val body = http.newCall(req).await().use { resp ->
            if (!resp.isSuccessful) error("Translate service returned HTTP ${resp.code}")
            resp.body.string()
        }
        val outer = json.parseToJsonElement(body).jsonArray
        val segments = outer.firstOrNull() as? JsonArray ?: error("Unexpected translation payload")
        val rebuilt = buildString {
            segments.forEach { seg ->
                val part = (seg as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                if (part != null) append(part)
            }
        }
        val split = rebuilt.lines()
        return List(lines.size) { idx ->
            if (lines[idx].isBlank()) "" else split.getOrNull(idx)?.trim().orEmpty().ifBlank { lines[idx] }
        }
    }

    /** Formats lyrics as a standard `.lrc` file (with metadata tags & `[mm:ss.xx]` timestamps). */
    fun formatAsLrc(track: MediaMetadata, lyrics: LyricsData): String = buildString {
        appendLine("[ti:${track.title}]")
        appendLine("[ar:${track.artistText}]")
        track.album?.title?.takeIf { it.isNotBlank() }?.let { appendLine("[al:$it]") }
        if (track.duration > 0) {
            appendLine("[length:${String.format(Locale.US, "%02d:%02d", track.duration / 60, track.duration % 60)}]")
        }
        appendLine("[by:Aria (${lyrics.provider.displayName})]")
        lyrics.lines.forEach { line ->
            val ms = line.startMs.coerceAtLeast(0L)
            val min = ms / 60_000L
            val sec = (ms % 60_000L) / 1_000L
            val cent = (ms % 1_000L) / 10L
            if (lyrics.synced) {
                appendLine(String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, cent, line.text))
            } else {
                appendLine(line.text)
            }
        }
    }

    /** Formats lyrics as pretty-printed plain text with all timestamps cleanly stripped. */
    fun formatAsPlainText(track: MediaMetadata, lyrics: LyricsData): String = buildString {
        appendLine(track.title)
        appendLine(track.artistText)
        appendLine()
        lyrics.lines.forEach { line ->
            val clean = line.text.trim()
            if (clean.isNotEmpty()) appendLine(clean)
        }
    }
}
