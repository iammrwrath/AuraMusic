/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.auramusic.music.db.MusicDatabase
import com.auramusic.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlbumViewModel
@Inject
constructor(
    database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val albumId = requireNotNull(savedStateHandle.get<String>("albumId")) { "albumId must not be null" }
    val playlistId = MutableStateFlow("")
    val albumWithSongs =
        database
            .albumWithSongs(albumId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var otherVersions = MutableStateFlow<List<AlbumItem>>(emptyList())

    /**
     * Live personal play counts per track observed from existing Room PlayCountEntity DAO queries.
     */
    val personalPlaysBySongId: StateFlow<Map<String, Int>> =
        albumWithSongs
            .flatMapLatest { album ->
                val songs = album?.songs.orEmpty()
                if (songs.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    combine(
                        songs.map { song ->
                            database.getLifetimePlayCount(song.id).map { count -> song.id to count }
                        },
                    ) { pairs ->
                        pairs.toMap()
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * Aggregate personal play count across all tracks on this album.
     */
    val totalAlbumPersonalPlays: StateFlow<Int> =
        personalPlaysBySongId
            .map { counts -> counts.values.sum() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _globalPlaysBySongId = MutableStateFlow<Map<String, Long>>(emptyMap())
    val globalPlaysBySongId: StateFlow<Map<String, Long>> = _globalPlaysBySongId.asStateFlow()

    private val fetchedGlobalIds = mutableSetOf<String>()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val album = database.album(albumId).first()
            YouTube
                .album(albumId)
                .onSuccess {
                    playlistId.value = it.album.playlistId
                    otherVersions.value = it.otherVersions
                    database.transaction {
                        if (album == null) {
                            insert(it)
                        } else {
                            update(album.album, it, album.artists)
                        }
                    }
                }.onFailure {
                    reportException(it)
                    if (it.message?.contains("NOT_FOUND") == true) {
                        database.query {
                            album?.album?.let(::delete)
                        }
                    }
                }
        }

        // Lazily hydrate YouTube global play/view counts per album track without blocking UI
        viewModelScope.launch(Dispatchers.IO) {
            albumWithSongs.collect { album ->
                val idsToFetch = album?.songs
                    ?.map { it.id }
                    ?.filter { it.isNotBlank() && fetchedGlobalIds.add(it) }
                    .orEmpty()
                if (idsToFetch.isEmpty()) return@collect

                idsToFetch.chunked(4).forEach { batch ->
                    val batchResults = coroutineScope {
                        batch.map { songId ->
                            async {
                                val views = runCatching {
                                    YouTube.getMediaInfo(songId).getOrNull()?.viewCount?.toLong()
                                }.getOrNull()
                                songId to views
                            }
                        }.awaitAll()
                    }
                    val validEntries = batchResults.mapNotNull { (id, count) ->
                        count?.takeIf { it > 0L }?.let { id to it }
                    }
                    if (validEntries.isNotEmpty()) {
                        _globalPlaysBySongId.update { existing -> existing + validEntries }
                    }
                }
            }
        }
    }
}
