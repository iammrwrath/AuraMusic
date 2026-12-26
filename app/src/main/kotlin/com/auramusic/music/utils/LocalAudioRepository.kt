/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.utils

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata as ExoMediaMetadata
import com.auramusic.music.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val mimeType: String,
    val formatBadge: String,
    val sizeBytes: Long,
) {
    val mediaId: String get() = "local:$id"

    fun toAuraMediaMetadata(): MediaMetadata = MediaMetadata(
        id = mediaId,
        title = title,
        artists = listOf(MediaMetadata.Artist(id = null, name = artist)),
        duration = (durationMs / 1000L).toInt().coerceAtLeast(1),
        thumbnailUrl = albumArtUri?.toString(),
        album = MediaMetadata.Album(id = "local_album_$album", title = album),
        explicit = false,
    )

    fun toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(contentUri)
            .setCustomCacheKey(mediaId)
            .setTag(toAuraMediaMetadata())
            .setMediaMetadata(
                ExoMediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .build(),
            )
            .build()
}

/**
 * Queries device local audio files (FLAC, ALAC, WAV, OPUS, MP3, M4A) via Android MediaStore
 * without modifying the Room database schema, enabling hybrid local + YouTube Music playback
 * through AuraMusic's Parametric EQ, AutoEQ, and NeuralMix DSP chain.
 */
object LocalAudioRepository {
    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanLocalAudio(context: Context): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<LocalAudioTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 10000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Local Files" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol)
                    val mime = cursor.getString(mimeCol).orEmpty()
                    val size = cursor.getLong(sizeCol)

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val artUri = if (albumId > 0) ContentUris.withAppendedId(albumArtBaseUri, albumId) else null

                    val badge = when {
                        mime.contains("flac", true) -> "FLAC"
                        mime.contains("wav", true) || mime.contains("x-wav", true) -> "WAV"
                        mime.contains("opus", true) -> "OPUS"
                        mime.contains("alac", true) -> "ALAC"
                        mime.contains("mp4", true) || mime.contains("aac", true) || mime.contains("m4a", true) -> "M4A"
                        mime.contains("ogg", true) -> "OGG"
                        else -> "MP3"
                    }

                    tracks.add(
                        LocalAudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            contentUri = contentUri,
                            albumArtUri = artUri,
                            mimeType = mime,
                            formatBadge = badge,
                            sizeBytes = size,
                        ),
                    )
                }
            }
        }
        tracks
    }
}
