/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.auramusic.music.db.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime

data class SmartMixtapeSyncResult(
    val queuedCount: Int,
    val skippedReason: String? = null,
)

/**
 * Smart Offline Mixtape: automatically queues the user's top played & liked songs
 * for offline listening (Wi-Fi-only by default, capped to a configurable track count).
 */
object SmartOfflineMixtapeManager {

    suspend fun syncMixtape(
        context: Context,
        database: MusicDatabase,
        maxTracks: Int = 40,
        wifiOnly: Boolean = true,
    ): SmartMixtapeSyncResult = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnUnmeteredWifi(context)) {
            return@withContext SmartMixtapeSyncResult(
                queuedCount = 0,
                skippedReason = "Waiting for Wi-Fi connection",
            )
        }

        val topSongs = runCatching {
            database.mostPlayedSongs(LocalDateTime.of(1970, 1, 1, 0, 0), limit = maxTracks / 2).first()
        }.getOrDefault(emptyList())

        val likedSongs = runCatching {
            database.likedSongsByCreateDateAsc().first().reversed().take(maxTracks / 2)
        }.getOrDefault(emptyList())

        val candidates = (topSongs + likedSongs)
            .distinctBy { it.id }
            .filter { !it.id.startsWith("local:") }
            .take(maxTracks)

        var queued = 0
        for (song in candidates) {
            try {
                val request = DownloadRequest.Builder(song.id, song.id.toUri())
                    .setCustomCacheKey(song.id)
                    .setData(song.title.toByteArray())
                    .build()
                DownloadService.sendAddDownload(
                    context,
                    ExoDownloadService::class.java,
                    request,
                    false,
                )
                queued++
            } catch (e: Exception) {
                Timber.tag("SmartMixtape").w(e, "Failed to queue ${song.id}")
            }
        }

        SmartMixtapeSyncResult(queuedCount = queued)
    }

    private fun isOnUnmeteredWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
