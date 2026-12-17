package com.auramusic.music.desktop.ui.strings

import java.util.Locale

/**
 * Centralized, locale-ready string table for AuraMusic Desktop UI.
 */
object DesktopStrings {
    val locale: Locale get() = Locale.getDefault()

    // Navigation & Library
    const val LIBRARY_TITLE = "Your Music Library"
    const val TAB_FAVORITES = "Favorites"
    const val TAB_HISTORY = "History"
    const val TAB_YOUTUBE_PLAYLISTS = "YouTube Playlists"
    const val SHUFFLE_ALL = "Shuffle All"
    const val PLAY_ALL = "Play All"
    const val BACK_TO_LIBRARY = "Back to Library"
    const val FILTER_PLAYLIST_PLACEHOLDER = "Search in playlist (title or artist)..."
    const val NO_MATCHING_TRACKS = "No matching tracks in this playlist"
    const val SORT_CREATE_DATE = "Create Date"
    const val SORT_NAME = "Name"
    const val SORT_ARTIST = "Artist"
    const val SORT_PLAY_TIME = "Play Time"
    const val SORT_ASCENDING = "Ascending"
    const val SORT_DESCENDING = "Descending"

    // Search Badges
    const val IN_LIBRARY = "In Library"
    const val IN_PLAYLIST = "In Playlist"

    // Now Playing & Audio Controls
    const val NOW_PLAYING = "Now Playing"
    const val EXPAND_NOW_PLAYING = "Expand Now Playing"
    const val COLLAPSE_NOW_PLAYING = "Collapse Now Playing"
    const val AUDIO_AND_MIX = "Audio & Mix"
    const val AUTOMIX_DJ = "Automix DJ / Crossfade"
    const val EQUALIZER = "Equalizer"
    const val REPLAY_GAIN = "ReplayGain Normalization"
    const val SPEED_AND_PITCH = "Speed & Pitch"
    const val SPEED = "Speed"
    const val PITCH = "Pitch"
    const val RESET = "Reset"
    const val SLEEP_TIMER = "Sleep Timer"
    const val SLEEP_TIMER_OFF = "Off"
    const val LYRICS = "Lyrics"
    const val QUEUE = "Queue"
    const val VOLUME = "Volume"
    const val PLAYBACK_ERROR = "Playback failed"
    const val RETRY = "Retry"
    const val SEARCH_ERROR = "Search failed. Please try again."
}
