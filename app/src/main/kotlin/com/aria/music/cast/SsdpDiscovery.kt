package com.aria.music.cast

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredRenderer(
    val host: String,
    val server: String,
    val location: String,
    val usn: String,
)

/**
 * Pure-Kotlin FOSS SSDP / DLNA MediaRenderer discovery inspired by Sora (`app/src/foss/.../cast`).
 * Discovers UPnP / DLNA audio receivers on local Wi-Fi without requiring Google Play Services.
 */
object SsdpDiscovery {
    private const val MULTICAST_ADDR = "239.255.255.250"
    private const val MULTICAST_PORT = 1900

    suspend fun discoverRenderers(timeoutMs: Int = 2800): List<DiscoveredRenderer> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredRenderer>()
        runCatching {
            val payload = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: $MULTICAST_ADDR:$MULTICAST_PORT\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
                ).toByteArray(Charsets.US_ASCII)

            DatagramSocket().use { socket ->
                socket.soTimeout = 500
                socket.broadcast = true
                val group = InetAddress.getByName(MULTICAST_ADDR)
                socket.send(DatagramPacket(payload, payload.size, group, MULTICAST_PORT))

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val headers = text.lines()
                            .mapNotNull { line ->
                                val idx = line.indexOf(':')
                                if (idx > 0) line.substring(0, idx).trim().lowercase() to line.substring(idx + 1).trim()
                                else null
                            }.toMap()
                        val loc = headers["location"].orEmpty()
                        val usn = headers["usn"].orEmpty()
                        val key = loc.ifBlank { packet.address.hostAddress.orEmpty() }
                        if (key.isNotBlank() && key !in found) {
                            found[key] = DiscoveredRenderer(
                                host = packet.address.hostAddress.orEmpty(),
                                server = headers["server"].orEmpty().ifBlank { "DLNA / UPnP Renderer" },
                                location = loc,
                                usn = usn,
                            )
                        }
                    } catch (_: SocketTimeoutException) {
                        // continue until deadline
                    }
                }
            }
        }
        found.values.toList()
    }
}
