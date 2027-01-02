/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

data class AuraDesktopPeer(
    val deviceName: String,
    val host: String,
    val port: Int,
)

/**
 * AuraConnect Android Client:
 * Discovers AuraMusic Desktop instances on the local Wi-Fi via UDP broadcast,
 * sends remote playback controls, and performs 1-tap playback handoff with exact timestamp.
 */
object AuraConnectClient {
    private const val DISCOVERY_PORT = 47821
    private const val DISCOVERY_MAGIC = "AURACONNECT_DISCOVER_V1"

    suspend fun discoverDesktopPeers(timeoutMs: Int = 1_500): List<AuraDesktopPeer> = withContext(Dispatchers.IO) {
        val peers = LinkedHashMap<String, AuraDesktopPeer>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = timeoutMs

                val probe = DISCOVERY_MAGIC.toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(
                    probe,
                    probe.size,
                    InetAddress.getByName("255.255.255.255"),
                    DISCOVERY_PORT,
                )
                socket.send(packet)

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(512)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val response = DatagramPacket(buf, buf.size)
                        socket.receive(response)
                        val text = String(response.data, 0, response.length, Charsets.UTF_8).trim()
                        if (text.startsWith("AURACONNECT_DESKTOP_V1|")) {
                            val parts = text.split("|")
                            val name = parts.getOrNull(1)?.ifBlank { "AuraMusic Desktop" } ?: "AuraMusic Desktop"
                            val port = parts.getOrNull(2)?.toIntOrNull() ?: 47822
                            val host = response.address.hostAddress.orEmpty()
                            if (host.isNotBlank()) {
                                peers["$host:$port"] = AuraDesktopPeer(name, host, port)
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                }
            }
        }
        peers.values.toList()
    }

    suspend fun sendControl(peer: AuraDesktopPeer, action: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("http://${peer.host}:${peer.port}/control?action=$action").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4_000
                readTimeout = 4_000
            }
            try {
                conn.responseCode
                Unit
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun handoffTrack(
        peer: AuraDesktopPeer,
        trackId: String,
        title: String,
        artist: String,
        thumbnailUrl: String?,
        durationSeconds: Int,
        positionMs: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("trackId", trackId)
                put("title", title)
                put("artist", artist)
                put("thumbnailUrl", thumbnailUrl)
                put("durationSeconds", durationSeconds)
                put("positionMs", positionMs)
            }.toString()

            val conn = (URL("http://${peer.host}:${peer.port}/handoff").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val code = try {
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
            } finally {
                conn.disconnect()
            }
            if (code !in 200..299) error("Desktop handoff failed with HTTP $code")
        }
    }
}
