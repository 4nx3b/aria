package com.aria.music.recognition

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

data class RecognitionConfig(
    val endpointUrl: String = "",
    val apiToken: String = "",
)

data class RecognizedTrack(
    val title: String,
    val artist: String,
    val album: String? = null,
)

/**
 * Mic-capture + configurable acoustic recognition lookup (ArchiveTune #39).
 * Caller MUST verify `Manifest.permission.RECORD_AUDIO` via 3-state permission flow first.
 * No API key is bundled; users supply an ACRCloud / AudD / custom recognition endpoint.
 */
object MusicRecognizer {
    private const val SAMPLE_RATE = 16_000
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val http = AppProxy.sharedClient

    @SuppressLint("MissingPermission")
    suspend fun recordAndIdentify(
        config: RecognitionConfig,
        recordMs: Long = 5_000L,
    ): Result<RecognizedTrack> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = config.endpointUrl.trim()
            require(endpoint.startsWith("https://") || endpoint.startsWith("http://")) {
                "Configure a recognition endpoint (e.g. AudD / ACRCloud proxy) in Sources & Recognition settings first."
            }
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                error("Microphone unavailable")
            }
            val out = ByteArrayOutputStream()
            val buf = ByteArray(minBuf)
            val targetBytes = ((recordMs / 1000.0) * SAMPLE_RATE * 2).toInt()
            try {
                recorder.startRecording()
                while (out.size() < targetBytes) {
                    currentCoroutineContext().ensureActive()
                    val n = recorder.read(buf, 0, buf.size)
                    if (n > 0) out.write(buf, 0, n)
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val payload = """{"api_token":"${config.apiToken.trim()}","audio":"$b64","return":"apple_music,spotify"}"""
            val req = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "Aria/1.0")
                .post(payload.toRequestBody(jsonType))
                .build()
            val body = http.newCall(req).await().use { r ->
                if (!r.isSuccessful) error("Recognition API HTTP ${r.code}")
                r.body.string()
            }
            val root = json.parseToJsonElement(body).jsonObject
            // Parse AudD-style `result` or generic `metadata.music[0]`
            val audd = root["result"]?.jsonObject
            if (audd != null) {
                val title = audd["title"]?.jsonPrimitive?.contentOrNull ?: error("No match found")
                val artist = audd["artist"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val album = audd["album"]?.jsonPrimitive?.contentOrNull
                return@runCatching RecognizedTrack(title, artist, album)
            }
            val acr = root["metadata"]?.jsonObject?.get("music")?.jsonArray?.firstOrNull()?.jsonObject
            if (acr != null) {
                val title = acr["title"]?.jsonPrimitive?.contentOrNull ?: error("No match found")
                val artist = acr["artists"]?.jsonArray?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                val album = acr["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                return@runCatching RecognizedTrack(title, artist, album)
            }
            error("No song match returned")
        }
    }
}
