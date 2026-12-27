package com.aria.music.link

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * Opt-in lightweight LAN Remote Control HTTP Server inspired by Sora (`link`).
 * Serves a PIN-protected mobile web remote + JSON endpoints on local Wi-Fi only
 * while explicitly enabled by the user. Zero background wake-locks or external relays.
 */
object LanRemoteServer {
    data class RemoteSnapshot(
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    @Volatile var runningPort: Int = 0
        private set
    @Volatile var activePin: String = "0000"
        private set

    fun isRunning(): Boolean = serverSocket != null && serverSocket?.isClosed == false

    fun localIpAddress(): String = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
            ?.hostAddress
    }.getOrNull() ?: "127.0.0.1"

    fun start(
        port: Int = 8765,
        pin: String,
        snapshotProvider: () -> RemoteSnapshot,
        onPlayPause: () -> Unit,
        onNext: () -> Unit,
        onPrev: () -> Unit,
    ): String {
        stop()
        activePin = pin.trim().ifBlank { "1234" }
        val sock = ServerSocket(port.coerceIn(1024, 65000))
        serverSocket = sock
        runningPort = sock.localPort
        acceptJob = scope.launch {
            while (isActive && !sock.isClosed) {
                val client = runCatching { sock.accept() }.getOrNull() ?: break
                launch { handleClient(client, snapshotProvider, onPlayPause, onNext, onPrev) }
            }
        }
        return "http://${localIpAddress()}:$runningPort/?pin=$activePin"
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runningPort = 0
    }

    private fun handleClient(
        socket: Socket,
        snapshotProvider: () -> RemoteSnapshot,
        onPlayPause: () -> Unit,
        onNext: () -> Unit,
        onPrev: () -> Unit,
    ) {
        socket.use { s ->
            s.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val reqLine = reader.readLine() ?: return
            val pathWithQuery = reqLine.split(" ").getOrNull(1).orEmpty()
            val path = pathWithQuery.substringBefore("?")
            val query = pathWithQuery.substringAfter("?", "")
            val pinParam = query.split("&")
                .firstOrNull { it.startsWith("pin=") }
                ?.substringAfter("=")
                .orEmpty()

            if (path.startsWith("/api/") && pinParam != activePin) {
                writeResponse(s, "401 Unauthorized", "application/json", """{"error":"invalid_pin"}""")
                return
            }

            when (path) {
                "/api/status" -> {
                    val snap = snapshotProvider()
                    val t = snap.title.replace("\"", "'")
                    val a = snap.artist.replace("\"", "'")
                    writeResponse(s, "200 OK", "application/json", """{"title":"$t","artist":"$a","playing":${snap.isPlaying}}""")
                }
                "/api/playpause" -> {
                    onPlayPause()
                    writeResponse(s, "200 OK", "application/json", """{"ok":true}""")
                }
                "/api/next" -> {
                    onNext()
                    writeResponse(s, "200 OK", "application/json", """{"ok":true}""")
                }
                "/api/prev" -> {
                    onPrev()
                    writeResponse(s, "200 OK", "application/json", """{"ok":true}""")
                }
                else -> {
                    val html = """
                        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                        <title>Aria Remote</title>
                        <style>body{background:#0f0e14;color:#fff;font-family:system-ui;text-align:center;padding:36px}
                        button{background:#ff5c8a;color:#fff;border:0;border-radius:999px;padding:16px 26px;font-size:16px;margin:8px}
                        .sub{opacity:.7;margin-top:6px}</style></head>
                        <body><h2 id="t">Aria Remote</h2><div class="sub" id="a">Connecting...</div><br>
                        <button onclick="cmd('prev')">Prev</button>
                        <button onclick="cmd('playpause')">Play / Pause</button>
                        <button onclick="cmd('next')">Next</button>
                        <script>const p=new URLSearchParams(location.search).get('pin')||'';
                        async function poll(){try{const r=await fetch('/api/status?pin='+encodeURIComponent(p));
                        if(!r.ok){document.getElementById('a').textContent='Invalid PIN';return;}
                        const d=await r.json();document.getElementById('t').textContent=d.title||'Aria';
                        document.getElementById('a').textContent=(d.artist||'')+(d.playing?' (Playing)':' (Paused)');}catch(e){}}
                        async function cmd(c){await fetch('/api/'+c+'?pin='+encodeURIComponent(p));setTimeout(poll,250);}
                        poll();setInterval(poll,2000);</script></body></html>
                    """.trimIndent()
                    writeResponse(s, "200 OK", "text/html; charset=utf-8", html)
                }
            }
        }
    }

    private fun writeResponse(socket: Socket, status: String, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(headers.toByteArray(Charsets.US_ASCII))
            write(bytes)
            flush()
        }
    }
}
