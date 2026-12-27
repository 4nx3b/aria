package com.aria.music.listentogether

import com.aria.music.youtube.AppProxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject
import javax.inject.Singleton

data class ListenChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val pinned: Boolean = false,
)

data class ListenTogetherState(
    val connected: Boolean = false,
    val roomCode: String = "",
    val statusText: String = "Disconnected",
    val participants: List<String> = emptyList(),
    val messages: List<ListenChatMessage> = emptyList(),
)

/**
 * WebSocket client compatible with `4nx3b/ArchiveTune/listentogether-server` (ArchiveTune #38).
 * Supports room create/join, playback sync signals, chat/edit/delete/pin, and host moderation.
 */
@Singleton
class ListenTogetherManager @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private var socket: WebSocket? = null

    private val _state = MutableStateFlow(ListenTogetherState())
    val state: StateFlow<ListenTogetherState> = _state.asStateFlow()

    var onRemoteSync: ((videoId: String?, positionMs: Long?, playing: Boolean?) -> Unit)? = null

    fun connect(serverUrl: String, roomCode: String, displayName: String) {
        disconnect()
        val url = serverUrl.trim()
        if (!url.startsWith("ws://") && !url.startsWith("wss://")) {
            _state.value = ListenTogetherState(statusText = "Server URL must start with ws:// or wss://")
            return
        }
        val code = roomCode.trim().uppercase().ifBlank { "ARIA01" }
        _state.value = ListenTogetherState(roomCode = code, statusText = "Connecting to $code…")
        socket = AppProxy.sharedClient.newWebSocket(
            Request.Builder().url(url).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _state.update { it.copy(connected = true, statusText = "Connected to room $code") }
                    webSocket.send(
                        buildJsonObject {
                            put("type", "join")
                            put("room", code)
                            put("user", displayName.ifBlank { "Listener" })
                        }.toString(),
                    )
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncoming(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _state.update { it.copy(connected = false, statusText = "Error: ${t.message ?: "disconnected"}") }
                    socket = null
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _state.update { it.copy(connected = false, statusText = "Disconnected") }
                    socket = null
                }
            },
        )
    }

    private fun handleIncoming(raw: String) {
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        when (obj["type"]?.jsonPrimitive?.contentOrNull) {
            "sync" -> {
                val vid = obj["videoId"]?.jsonPrimitive?.contentOrNull
                val pos = obj["positionMs"]?.jsonPrimitive?.longOrNull
                val playing = obj["playing"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
                onRemoteSync?.invoke(vid, pos, playing)
            }
            "chat" -> {
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: System.currentTimeMillis().toString()
                val sender = obj["user"]?.jsonPrimitive?.contentOrNull ?: "Guest"
                val msg = obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (msg.isNotBlank()) {
                    _state.update { it.copy(messages = (it.messages + ListenChatMessage(id, sender, msg)).takeLast(100)) }
                }
            }
            "chat_edit" -> {
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return
                val msg = obj["text"]?.jsonPrimitive?.contentOrNull ?: return
                _state.update { st -> st.copy(messages = st.messages.map { if (it.id == id) it.copy(text = msg) else it }) }
            }
            "chat_delete" -> {
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return
                _state.update { st -> st.copy(messages = st.messages.filterNot { it.id == id }) }
            }
            "chat_pin" -> {
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return
                _state.update { st -> st.copy(messages = st.messages.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }) }
            }
        }
    }

    fun sendSync(videoId: String, positionMs: Long, playing: Boolean) {
        socket?.send(
            buildJsonObject {
                put("type", "sync")
                put("room", _state.value.roomCode)
                put("videoId", videoId)
                put("positionMs", positionMs)
                put("playing", playing)
            }.toString(),
        )
    }

    fun sendChat(sender: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val id = System.currentTimeMillis().toString()
        socket?.send(
            buildJsonObject {
                put("type", "chat")
                put("room", _state.value.roomCode)
                put("id", id)
                put("user", sender.ifBlank { "Me" })
                put("text", clean)
            }.toString(),
        )
        _state.update { it.copy(messages = (it.messages + ListenChatMessage(id, sender.ifBlank { "Me" }, clean)).takeLast(100)) }
    }

    fun sendModerateKick(targetUser: String) {
        socket?.send(
            buildJsonObject {
                put("type", "kick")
                put("room", _state.value.roomCode)
                put("user", targetUser)
            }.toString(),
        )
    }

    fun disconnect() {
        runCatching { socket?.close(1000, "leave") }
        socket = null
        _state.value = ListenTogetherState()
    }
}
