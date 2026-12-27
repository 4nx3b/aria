package com.aria.music.integrations

import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight Discord Gateway Rich Presence updater (ArchiveTune #36).
 * Requires a user-supplied token; automatically disconnects when disabled or signed out.
 */
object DiscordRpcClient {
    private var socket: WebSocket? = null
    private val connected = AtomicBoolean(false)

    fun updatePresence(token: String, track: MediaMetadata?, playing: Boolean) {
        val tok = token.trim()
        if (tok.isEmpty() || track == null || !playing) {
            clearPresence()
            return
        }
        if (socket == null) {
            val req = Request.Builder()
                .url("wss://gateway.discord.gg/?v=10&encoding=json")
                .build()
            socket = AppProxy.sharedClient.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        connected.set(true)
                        val identify = buildJsonObject {
                            put("op", 2)
                            put(
                                "d",
                                buildJsonObject {
                                    put("token", tok)
                                    put(
                                        "properties",
                                        buildJsonObject {
                                            put("os", "Android")
                                            put("browser", "Aria")
                                            put("device", "Aria")
                                        },
                                    )
                                },
                            )
                        }.toString()
                        webSocket.send(identify)
                        sendPresence(webSocket, track)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        connected.set(false)
                        socket = null
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        connected.set(false)
                        socket = null
                    }
                },
            )
        } else if (connected.get()) {
            socket?.let { sendPresence(it, track) }
        }
    }

    private fun sendPresence(ws: WebSocket, track: MediaMetadata) {
        val payload = buildJsonObject {
            put("op", 3)
            put(
                "d",
                buildJsonObject {
                    put("since", System.currentTimeMillis())
                    put("status", "online")
                    put("afk", false)
                    put(
                        "activities",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("name", track.title)
                                    put("type", 2) // Listening
                                    put("state", track.artistText)
                                    put("details", track.title)
                                },
                            )
                        },
                    )
                },
            )
        }.toString()
        ws.send(payload)
    }

    fun clearPresence() {
        runCatching { socket?.close(1000, "idle") }
        socket = null
        connected.set(false)
    }
}
