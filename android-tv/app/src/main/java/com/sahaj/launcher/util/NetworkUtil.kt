package com.sahaj.launcher.util

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings

/** Internet status check and a shortcut to the TV's Wi-Fi settings. */
object NetworkUtil {

    /** True when the TV currently has a working network connection (Wi-Fi, LAN/Ethernet, Cellular). */
    fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true // Default to attempting network call if service unavailable

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = manager.activeNetwork
                if (network != null) {
                    val capabilities = manager.getNetworkCapabilities(network)
                    if (capabilities != null && (
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    )) {
                        return true
                    }
                }
            }

            @Suppress("DEPRECATION")
            val info = manager.activeNetworkInfo
            if (info != null && info.isConnected) {
                return true
            }

            // Final fallback check across all active networks
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                @Suppress("DEPRECATION")
                val networks = manager.allNetworks
                for (n in networks) {
                    val caps = manager.getNetworkCapabilities(n)
                    if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        return true
                    }
                }
            }

            false
        } catch (_: Exception) {
            true // Allow attempt on exception rather than falsely blocking API calls
        }
    }

    /**
     * Opens the TV's Wi-Fi settings (or general settings if Wi-Fi page is missing).
     * Returns false if neither could be opened.
     */
    fun openWifiSettings(context: Context): Boolean {
        val actions = arrayOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS)
        for (action in actions) {
            try {
                val intent = Intent(action)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // Not available on this TV - try the next one.
            }
        }
        return false
    }
}
