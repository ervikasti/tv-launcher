package com.sahaj.launcher.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.sahaj.launcher.config.LauncherConfig
import com.sahaj.launcher.util.IpLocationUtil
import com.sahaj.launcher.util.NetworkUtil
import com.sahaj.launcher.util.PanchangData
import com.sahaj.launcher.util.PanchangUtil
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Handles fetching live Panchang data from a remote API endpoint asynchronously,
 * incorporating IP-based geographic location (latitude and longitude), and
 * falling back gracefully to local calculations if offline or request fails.
 */
object PanchangRepository {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cachedData: PanchangData? = null

    /**
     * Fetches Panchang data asynchronously using the TV's IP location.
     * [apiUrl] optional endpoint URL (defaults to LauncherConfig.PANCHANG_API_URL).
     * Returns results via [callback] on the main UI thread.
     */
    fun fetchPanchang(
        context: Context,
        apiUrl: String? = null,
        callback: (PanchangData) -> Unit,
    ) {
        executor.execute {
            var data: PanchangData? = null

            val baseApiUrl: String = if (apiUrl != null && apiUrl.length > 0) apiUrl else LauncherConfig.PANCHANG_API_URL

            if (baseApiUrl.length > 0 && NetworkUtil.isOnline(context)) {
                val prefs = Prefs(context)

                // 1. Fetch TV's latitude and longitude via IP address geolocation
                val location = IpLocationUtil.fetchLocationByIp()
                val lat: Double?
                val lon: Double?

                if (location != null) {
                    prefs.latitude = location.latitude
                    prefs.longitude = location.longitude
                    lat = location.latitude
                    lon = location.longitude
                } else {
                    lat = prefs.latitude
                    lon = prefs.longitude
                }

                // 2. Append latitude and longitude query parameters to API URL
                val targetUrl = appendCoordinatesToUrl(baseApiUrl, lat, lon)

                // 3. Make the Panchang API call
                data = downloadPanchangFromApi(targetUrl)

                // Fallback attempt with base URL if specific coordinates URL request failed
                if (data == null && targetUrl != baseApiUrl) {
                    data = downloadPanchangFromApi(baseApiUrl)
                }
            }

            // Fallback to local Panchang calculations if API call fails or is null
            if (data == null) {
                data = PanchangUtil.getTodayPanchang()
            }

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

    private fun appendCoordinatesToUrl(baseUrl: String, lat: Double?, lon: Double?): String {
        if (lat == null || lon == null) return baseUrl

        if (baseUrl.indexOf("lat=") >= 0 || baseUrl.indexOf("latitude=") >= 0) return baseUrl

        val separator = if (baseUrl.indexOf("?") >= 0) "&" else "?"
        return "$baseUrl${separator}lat=$lat&lon=$lon&latitude=$lat&longitude=$lon"
    }

    private fun downloadPanchangFromApi(apiUrl: String): PanchangData? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(apiUrl)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            if (LauncherConfig.VERCEL_BYPASS_KEY.length > 0) {
                connection.setRequestProperty("x-vercel-protection-bypass", LauncherConfig.VERCEL_BYPASS_KEY)
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val response = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    response.append(line)
                    line = reader.readLine()
                }
                reader.close()
                parsePanchangJson(response.toString())
            } else {
                null
            }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parsePanchangJson(jsonStr: String): PanchangData? {
        return try {
            val json = JSONObject(jsonStr)
            val fallback = PanchangUtil.getTodayPanchang()

            var tithiName = json.optString("tithi_name", "")
            var tithiSub = json.optString("tithi_sub", "")
            if (tithiName.length == 0 && json.has("tithi")) {
                val tithiObj = json.optJSONObject("tithi")
                if (tithiObj != null) {
                    val name = tithiObj.optString("name", "")
                    val paksha = tithiObj.optString("paksha", "")
                    tithiName = name
                    if (paksha.length > 0) {
                        tithiSub = "$paksha पक्ष"
                    }
                }
            }
            if (tithiName.length == 0) tithiName = fallback.tithiName
            if (tithiSub.length == 0) tithiSub = fallback.tithiSub

            val sunrise = json.optString("sunrise", fallback.sunrise)
            val sunset = json.optString("sunset", fallback.sunset)
            val vara = json.optString("weekday", json.optString("vara", fallback.vara))

            var nakshatraName = json.optString("nakshatra_name", "")
            var nakshatraSub = json.optString("nakshatra_sub", "")
            if (nakshatraName.length == 0 && json.has("nakshatra")) {
                val nakObj = json.optJSONObject("nakshatra")
                if (nakObj != null) {
                    nakshatraName = nakObj.optString("name", "")
                }
            }
            if (nakshatraName.length == 0) nakshatraName = fallback.nakshatraName
            if (nakshatraSub.length == 0) nakshatraSub = fallback.nakshatraSub

            var abhijitTime = json.optString("abhijit_time", "")
            if (abhijitTime.length == 0 && json.has("abhijitMuhurat")) {
                val abhijitObj = json.optJSONObject("abhijitMuhurat")
                if (abhijitObj != null) {
                    val start = abhijitObj.optString("start", "")
                    val end = abhijitObj.optString("end", "")
                    if (start.length > 0 && end.length > 0) {
                        abhijitTime = "$start - $end"
                    }
                }
            }
            if (abhijitTime.length == 0) abhijitTime = fallback.abhijitTime

            var rahuTime = json.optString("rahu_kaal_time", "")
            if (rahuTime.length == 0 && json.has("rahuKaal")) {
                val rahuObj = json.optJSONObject("rahuKaal")
                if (rahuObj != null) {
                    val start = rahuObj.optString("start", "")
                    val end = rahuObj.optString("end", "")
                    if (start.length > 0 && end.length > 0) {
                        rahuTime = "$start - $end"
                    }
                }
            }
            if (rahuTime.length == 0) rahuTime = fallback.rahuKaalTime

            PanchangData(
                tithiName = tithiName,
                tithiSub = tithiSub,
                sunrise = sunrise,
                sunset = sunset,
                vara = vara,
                nakshatraName = nakshatraName,
                nakshatraSub = nakshatraSub,
                abhijitTitle = json.optString("abhijit_title", fallback.abhijitTitle),
                abhijitTime = abhijitTime,
                rahuKaalTitle = json.optString("rahu_kaal_title", fallback.rahuKaalTitle),
                rahuKaalTime = rahuTime,
            )
        } catch (e: Exception) {
            null
        }
    }
}
