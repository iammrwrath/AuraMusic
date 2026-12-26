package com.auramusic.music.desktop.connect

import com.auramusic.music.desktop.audio.DesktopAudioPlayer
import com.auramusic.music.desktop.data.DesktopPlaybackState
import com.auramusic.music.desktop.data.DesktopTrack
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Executors

@Serializable
data class AuraConnectStatusPayload(
    val deviceName: String,
    val isPlaying: Boolean,
    val trackId: String?,
    val title: String?,
    val artist: String?,
    val positionMs: Long,
    val durationMs: Long,
    val volume: Float,
)

@Serializable
data class AuraConnectHandoffPayload(
    val trackId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Int = 0,
    val positionMs: Long = 0L,
)

/**
 * AuraConnect LAN Server for Desktop:
 * - Listens on HTTP port 47822 for Android remote control & 1-tap playback handoff.
 * - Responds to UDP discovery probes on port 47821 so phones on the same Wi-Fi find Desktop automatically.
 */
object AuraConnectServer {
    const val HTTP_PORT = 47822
    const val DISCOVERY_PORT = 47821
    private const val DISCOVERY_MAGIC = "AURACONNECT_DISCOVER_V1"

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var httpServer: HttpServer? = null

    @Volatile
    private var httpExecutor: java.util.concurrent.ExecutorService? = null

    @Volatile
    private var discoverySocket: DatagramSocket? = null

    @Volatile
    private var running = false

    private val deviceName: String by lazy {
        runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("AuraMusic Desktop")
    }

    fun start() {
        if (running) return
        running = true
        startHttpServer()
        startDiscoveryResponder()
    }

    fun stop() {
        running = false
        runCatching { httpServer?.stop(0) }
        httpServer = null
        runCatching { httpExecutor?.shutdownNow() }
        httpExecutor = null
        runCatching { discoverySocket?.close() }
        discoverySocket = null
    }

    private fun startHttpServer() {
        runCatching {
            val server = HttpServer.create(InetSocketAddress(HTTP_PORT), 0)
            server.createContext("/status") { exchange -> handleStatus(exchange) }
            server.createContext("/control") { exchange -> handleControl(exchange) }
            server.createContext("/handoff") { exchange -> handleHandoff(exchange) }
            val exec = Executors.newCachedThreadPool { r ->
                Thread(r, "AuraConnectHttp").apply { isDaemon = true }
            }
            server.executor = exec
            server.start()
            httpExecutor = exec
            httpServer = server
            println("[AuraConnect] HTTP server listening on port $HTTP_PORT ($deviceName)")
        }.onFailure { err ->
            println("[AuraConnect] Could not bind HTTP port $HTTP_PORT: ${err.message}")
        }
    }

    private fun startDiscoveryResponder() {
        scope.launch {
            runCatching {
                val socket = DatagramSocket(DISCOVERY_PORT).apply { broadcast = true }
                discoverySocket = socket
                val buf = ByteArray(512)
                while (running && !socket.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    if (msg == DISCOVERY_MAGIC) {
                        val reply = "AURACONNECT_DESKTOP_V1|$deviceName|$HTTP_PORT".toByteArray(Charsets.UTF_8)
                        val response = DatagramPacket(reply, reply.size, packet.address, packet.port)
                        socket.send(response)
                    }
                }
            }.onFailure { err ->
                if (running) println("[AuraConnect] Discovery listener stopped: ${err.message}")
            }
        }
    }

    private fun handleStatus(exchange: HttpExchange) {
        val track = DesktopAudioPlayer.currentTrack.value
        val payload = AuraConnectStatusPayload(
            deviceName = deviceName,
            isPlaying = DesktopAudioPlayer.playbackState.value == DesktopPlaybackState.PLAYING,
            trackId = track?.id,
            title = track?.title,
            artist = track?.artist,
            positionMs = DesktopAudioPlayer.currentPositionMs.value,
            durationMs = DesktopAudioPlayer.durationMs.value,
            volume = DesktopAudioPlayer.volume.value,
        )
        respondJson(exchange, 200, json.encodeToString(payload))
    }

    private fun handleControl(exchange: HttpExchange) {
        val params = parseQuery(exchange.requestURI.rawQuery)
        when (params["action"]?.lowercase()) {
            "play" -> DesktopAudioPlayer.resume()
            "pause" -> DesktopAudioPlayer.pause()
            "toggle" -> DesktopAudioPlayer.togglePlayPause()
            "next" -> DesktopAudioPlayer.next()
            "prev", "previous" -> DesktopAudioPlayer.previous()
            "seek" -> params["pos"]?.toLongOrNull()?.let { DesktopAudioPlayer.seekTo(it) }
            "volume" -> params["level"]?.toFloatOrNull()?.let { DesktopAudioPlayer.setVolume(it) }
        }
        respondJson(exchange, 200, """{"ok":true}""")
    }

    private fun handleHandoff(exchange: HttpExchange) {
        if (!exchange.requestMethod.equals("POST", ignoreCase = true)) {
            respondJson(exchange, 405, """{"error":"POST required"}""")
            return
        }
        val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val payload = runCatching { json.decodeFromString<AuraConnectHandoffPayload>(body) }.getOrNull()
        if (payload == null || payload.trackId.isBlank()) {
            respondJson(exchange, 400, """{"error":"Invalid handoff payload"}""")
            return
        }

        val track = DesktopTrack(
            id = payload.trackId,
            title = payload.title,
            artist = payload.artist,
            durationSeconds = payload.durationSeconds,
            thumbnailUrl = payload.thumbnailUrl,
        )
        DesktopAudioPlayer.playTrack(track)
        if (payload.positionMs > 1_000L) {
            scope.launch {
                delay(1_200L)
                if (DesktopAudioPlayer.currentTrack.value?.id == payload.trackId) {
                    DesktopAudioPlayer.seekTo(payload.positionMs)
                }
            }
        }
        respondJson(exchange, 200, """{"ok":true}""")
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split("&").mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
        }.toMap()
    }

    private fun respondJson(exchange: HttpExchange, code: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
