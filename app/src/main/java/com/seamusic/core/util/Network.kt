package com.seamusic.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Connectivity checks used to keep the app usable offline: an online lookup is
 * only attempted when a network is actually reachable, and "Wi-Fi only" narrows
 * that further to an unmetered connection.
 */
object Network {

    fun isOnline(context: Context): Boolean {
        val capabilities = activeCapabilities(context) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isUnmetered(context: Context): Boolean {
        val capabilities = activeCapabilities(context) ?: return false
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        // Treat a connection without a cost hint as unmetered only when it is
        // clearly Wi-Fi or Ethernet.
        val unmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return unmetered && wifi
    }

    private fun activeCapabilities(context: Context): NetworkCapabilities? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        return manager.getNetworkCapabilities(network)
    }
}
