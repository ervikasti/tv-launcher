package com.sahaj.launcher.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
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
            val selectedKey = prefs.selectedPlaceKey
            val place = PlaceLocations.findById(selectedKey)
            val lat = place.latitude
            val lon = place.longitude
            Log.d(TAG, "Using selected location place: ${place.nameEn} (lat=$lat, lon=$lon)")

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
    fun getPanchangOrFallback(context: Context? = null): PanchangData {
        if (cachedData != null) return cachedData!!
        if (context != null) {
            val prefs = Prefs(context)
            val place = PlaceLocations.findById(prefs.selectedPlaceKey)
            return PanchangUtil.getTodayPanchang(place.latitude, place.longitude)
        }
        return PanchangUtil.getTodayPanchang()
    }
}
