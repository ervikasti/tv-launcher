package com.sahaj.launcher.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.sahaj.launcher.util.IpLocationUtil
import com.sahaj.launcher.util.NetworkUtil
import com.sahaj.launcher.util.PanchangData
import com.sahaj.launcher.util.PanchangUtil
import java.util.concurrent.Executors

/**
 * Handles calculating Panchang data asynchronously, incorporating IP-based
 * geographic location (latitude and longitude) for accurate astronomical calculation.
 */
object PanchangRepository {

    private const val TAG = "PanchangRepository"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cachedData: PanchangData? = null

    /**
     * Calculates Panchang data asynchronously using the TV's IP location.
     * Returns results via [callback] on the main UI thread.
     */
    fun fetchPanchang(
        context: Context,
        callback: (PanchangData) -> Unit,
    ) {
        executor.execute {
            val prefs = Prefs(context)
            var lat: Double? = prefs.latitude
            var lon: Double? = prefs.longitude

            if (NetworkUtil.isOnline(context)) {
                // Fetch TV's latitude and longitude via IP address geolocation
                val location = IpLocationUtil.fetchLocationByIp()

                if (location != null) {
                    prefs.latitude = location.latitude
                    prefs.longitude = location.longitude
                    lat = location.latitude
                    lon = location.longitude
                }

                Log.d(TAG, "Location coordinates: lat=$lat, lon=$lon (city=${location?.city}, country=${location?.country})")
            } else {
                Log.w(TAG, "Network offline. Using saved location or default fallback location.")
            }

            // Calculate Panchang details using local calculation engine
            val data = PanchangUtil.getTodayPanchang(lat, lon)
            Log.i(TAG, "Calculated Panchang: $data")

            cachedData = data
            mainHandler.post {
                callback(data)
            }
        }
    }

    /** Returns currently cached data if available, or computes local Panchang. */
    fun getPanchangOrFallback(): PanchangData {
        return cachedData ?: PanchangUtil.getTodayPanchang()
    }
}
