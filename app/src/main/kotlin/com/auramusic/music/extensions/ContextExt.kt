/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.metrolist.innertube.utils.parseCookieString
import com.auramusic.music.constants.InnerTubeCookieKey
import com.auramusic.music.constants.YtmSyncKey
import com.auramusic.music.utils.dataStore
import com.auramusic.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

suspend fun Context.isUserLoggedInSuspend(): Boolean {
    val cookie = dataStore[InnerTubeCookieKey] ?: ""
    return "SAPISID" in parseCookieString(cookie) && isInternetConnected()
}

suspend fun Context.isSyncEnabledSuspend(): Boolean {
    return dataStore.get(YtmSyncKey, true) && isUserLoggedInSuspend()
}

fun Context.isSyncEnabled(): Boolean = runBlocking(Dispatchers.IO) {
    isSyncEnabledSuspend()
}

fun Context.isUserLoggedIn(): Boolean = runBlocking(Dispatchers.IO) {
    isUserLoggedInSuspend()
}

fun Context.isInternetConnected(): Boolean {
    val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
    return networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
}
