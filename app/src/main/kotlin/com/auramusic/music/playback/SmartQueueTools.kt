/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.playback

import androidx.media3.common.Player
import com.auramusic.music.db.MusicDatabase
import com.auramusic.music.db.entities.PlaylistSongMap
import com.auramusic.music.extensions.toMediaItem
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class QueueVibe(val label: String, val querySuffix: String) {
    UPBEAT("Upbeat", "upbeat energetic remix"),
    CHILL("Chill", "chill lo-fi acoustic"),
    DEEP_CUTS("Deep Cuts", "underrated live session"),
    CLEAN("Clean", "clean radio edit"),
}

data class DuplicateGuardResult(
    val addedCount: Int,
    val skippedDuplicates: Int,
)

/**
 * Smart Queue Vibe Steering & Playlist/Queue Duplicate Guard utilities.
 */
object SmartQueueTools {

    /**
     * Removes duplicate tracks appearing after the currently playing track in the ExoPlayer queue.
     * Returns the number of duplicates removed.
     */
    fun deduplicateUpcomingQueue(player: Player): Int {
        val currentIdx = player.currentMediaItemIndex
        if (currentIdx < 0 || player.mediaItemCount <= 1) return 0

        val seen = HashSet<String>()
        for (i in 0..currentIdx) {
            seen.add(player.getMediaItemAt(i).mediaId)
        }

        val indicesToRemove = mutableListOf<Int>()
        for (i in (currentIdx + 1) until player.mediaItemCount) {
            val id = player.getMediaItemAt(i).mediaId
            if (!seen.add(id)) {
                indicesToRemove.add(i)
            }
        }

        // Remove from back to front so indices stay valid
        for (idx in indicesToRemove.asReversed()) {
            player.removeMediaItem(idx)
        }
        return indicesToRemove.size
    }

    /**
     * Steers the upcoming queue by fetching fresh vibe-matched tracks based on the current artist/title
     * and appending unique items to the queue.
     */
    suspend fun steerQueueWithVibe(
        playerConnection: PlayerConnection,
        vibe: QueueVibe,
    ): Int = withContext(Dispatchers.IO) {
        val currentMeta = playerConnection.mediaMetadata.value
        val seed = listOfNotNull(
            currentMeta?.artists?.firstOrNull()?.name,
            currentMeta?.title,
        ).joinToString(" ").ifBlank { "popular music" }

        val results = runCatching {
            YouTube.search("$seed ${vibe.querySuffix}", YouTube.SearchFilter.FILTER_SONG)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                .orEmpty()
        }.getOrDefault(emptyList())

        val filtered = if (vibe == QueueVibe.CLEAN) {
            results.filter { !it.explicit }
        } else {
            results
        }

        val picked = filtered
            .filter { it.id != currentMeta?.id }
            .distinctBy { it.id }
            .take(8)

        if (picked.isNotEmpty()) {
            withContext(Dispatchers.Main) {
                playerConnection.addToQueue(picked.map { it.toMediaItem() })
                deduplicateUpcomingQueue(playerConnection.player)
            }
        }
        picked.size
    }

    /**
     * Inserts songs into a local playlist while skipping any song IDs already present.
     */
    suspend fun addSongsToPlaylistDeduplicated(
        database: MusicDatabase,
        playlistId: String,
        songIds: List<String>,
    ): DuplicateGuardResult = withContext(Dispatchers.IO) {
        val existingSongs = database.playlistSongs(playlistId).first()
        val existingIds = existingSongs.map { it.song.id }.toHashSet()
        var nextPos = (existingSongs.maxOfOrNull { it.map.position } ?: -1) + 1
        var added = 0
        var skipped = 0

        database.withTransaction {
            for (songId in songIds.distinct()) {
                if (existingIds.add(songId)) {
                    insert(
                        PlaylistSongMap(
                            songId = songId,
                            playlistId = playlistId,
                            position = nextPos++,
                        ),
                    )
                    added++
                } else {
                    skipped++
                }
            }
        }
        DuplicateGuardResult(addedCount = added, skippedDuplicates = skipped)
    }
}
