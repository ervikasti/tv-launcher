package com.sahaj.launcher.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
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

    private const val TAG = "PanchangRepository"
    private const val MAX_REDIRECTS = 5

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
            var lat: Double? = null
            var lon: Double? = null

            val baseApiUrl: String = if (apiUrl != null && apiUrl.length > 0) apiUrl else LauncherConfig.PANCHANG_API_URL

            val prefs = Prefs(context)
            lat = prefs.latitude
            lon = prefs.longitude

            if (baseApiUrl.length > 0 && NetworkUtil.isOnline(context)) {
                // 1. Fetch TV's latitude and longitude via IP address geolocation
                val location = IpLocationUtil.fetchLocationByIp()

                if (location != null) {
                    prefs.latitude = location.latitude
                    prefs.longitude = location.longitude
                    lat = location.latitude
                    lon = location.longitude
                }

                Log.d(TAG, "Location coordinates: lat=$lat, lon=$lon (city=${location?.city}, country=${location?.country})")

                // 2. Append latitude and longitude query parameters to API URL
                val targetUrl = appendCoordinatesToUrl(baseApiUrl, lat, lon)

                Log.d(TAG, "Fetching Panchang from targetUrl: $targetUrl")
                // 3. Make the Panchang API call
                data = downloadPanchangFromApi(targetUrl)

                // Fallback attempt with base URL if specific coordinates URL request failed
                if (data == null && targetUrl != baseApiUrl) {
                    Log.d(TAG, "Target URL fetch failed. Retrying with base URL: $baseApiUrl")
                    data = downloadPanchangFromApi(baseApiUrl)
                }
            } else {
                Log.w(TAG, "Network offline or baseApiUrl empty. Using local calculation fallback.")
            }

            // Fallback to local Panchang calculations if API call fails or is null
            if (data == null) {
                Log.i(TAG, "API Panchang data is null. Using local PanchangUtil calculation.")
                data = PanchangUtil.getTodayPanchang(lat, lon)
            } else {
                Log.i(TAG, "Successfully fetched Panchang from API: $data")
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

        val str = baseUrl as java.lang.String
        if (str.indexOf("lat=") >= 0 || str.indexOf("latitude=") >= 0) return baseUrl

        val separator = if (str.indexOf("?") >= 0) "&" else "?"
        return "$baseUrl${separator}lat=$lat&lon=$lon&latitude=$lat&longitude=$lon"
    }

    private fun downloadPanchangFromApi(apiUrl: String, redirectCount: Int = 0): PanchangData? {
        if (redirectCount > MAX_REDIRECTS) {
            Log.e(TAG, "Too many redirects fetching $apiUrl")
            return null
        }

        var connection: HttpURLConnection? = null
        return try {
            val url = URL(apiUrl)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false // Handle redirects manually for HTTP<->HTTPS & custom headers

            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV; SahajTVLauncher/1.0)")
            connection.setRequestProperty("Accept", "application/json")

            if (LauncherConfig.VERCEL_BYPASS_KEY.length > 0) {
                connection.setRequestProperty("x-vercel-protection-bypass", LauncherConfig.VERCEL_BYPASS_KEY)
                connection.setRequestProperty("x-vercel-set-bypass-cookie", "samesite")
            }

            val responseCode = connection.responseCode
            Log.d(TAG, "HTTP response code: $responseCode for URL: $apiUrl")

            if (responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val response = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    response.append(line)
                    line = reader.readLine()
                }
                reader.close()
                parsePanchangJson(response.toString())
            } else if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
                responseCode == 307 || responseCode == 308
            ) {
                val location = connection.getHeaderField("Location")
                if (location != null && location.length > 0) {
                    val redirectUrl = URL(url, location).toString()
                    Log.d(TAG, "Following HTTP $responseCode redirect to: $redirectUrl")
                    downloadPanchangFromApi(redirectUrl, redirectCount + 1)
                } else {
                    Log.e(TAG, "HTTP $responseCode redirect missing Location header")
                    null
                }
            } else {
                val errorSb = StringBuilder()
                try {
                    val stream = connection.errorStream
                    if (stream != null) {
                        val reader = BufferedReader(InputStreamReader(stream))
                        var line = reader.readLine()
                        while (line != null) {
                            errorSb.append(line)
                            line = reader.readLine()
                        }
                        reader.close()
                    }
                } catch (_: Exception) {}

                val errorMsg = errorSb.toString()
                if ((errorMsg as java.lang.String).indexOf("Vercel Authentication") >= 0) {
                    Log.e(TAG, "Vercel Protection SSO redirect! Set VERCEL_BYPASS_KEY in local.properties or disable Vercel Protection.")
                } else {
                    Log.e(TAG, "API request failed with HTTP $responseCode. Error body: $errorMsg")
                }
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception downloading Panchang from API ($apiUrl): ${e.message}", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parsePanchangJson(jsonStr: String): PanchangData? {
        return try {
            var json = JSONObject(jsonStr)
            val fallback = PanchangUtil.getTodayPanchang()

            // Unwrap root object if enclosed in "data", "result", "panchang", or "response"
            if (!json.has("tithi_name") && !json.has("tithi") && !json.has("sunrise")) {
                val dataObj = json.optJSONObject("data")
                    ?: json.optJSONObject("result")
                    ?: json.optJSONObject("panchang")
                    ?: json.optJSONObject("response")
                if (dataObj != null) {
                    json = dataObj
                }
            }

            // --- Tithi ---
            var tithiName = json.optString("tithi_name", json.optString("tithiName", ""))
            var tithiSub = json.optString("tithi_sub", json.optString("tithiSub", ""))
            if (tithiName.length == 0) {
                val tithiVal = json.opt("tithi")
                if (tithiVal is JSONObject) {
                    val name = tithiVal.optString("name", tithiVal.optString("tithi_name", ""))
                    val paksha = tithiVal.optString("paksha", tithiVal.optString("tithi_sub", ""))
                    tithiName = name
                    if (paksha.length > 0 && tithiSub.length == 0) {
                        tithiSub = if ((paksha as java.lang.String).indexOf("पक्ष") >= 0) paksha else "$paksha पक्ष"
                    }
                } else if (tithiVal is String && tithiVal.length > 0) {
                    tithiName = tithiVal
                }
            }
            if (tithiName.length == 0) tithiName = fallback.tithiName
            if (tithiSub.length == 0) tithiSub = fallback.tithiSub

            // --- Sunrise / Sunset ---
            val sunrise = json.optString("sunrise", json.optString("sun_rise", json.optString("sunRise", fallback.sunrise)))
            val sunset = json.optString("sunset", json.optString("sun_set", json.optString("sunSet", fallback.sunset)))

            // --- Vara ---
            val vara = json.optString("weekday", json.optString("vara", json.optString("day", json.optString("day_name", fallback.vara))))

            // --- Nakshatra ---
            var nakshatraName = json.optString("nakshatra_name", json.optString("nakshatraName", ""))
            var nakshatraSub = json.optString("nakshatra_sub", json.optString("nakshatraSub", ""))
            if (nakshatraName.length == 0) {
                val nakVal = json.opt("nakshatra")
                if (nakVal is JSONObject) {
                    nakshatraName = nakVal.optString("name", nakVal.optString("nakshatra_name", ""))
                    if (nakshatraSub.length == 0) {
                        nakshatraSub = nakVal.optString("sub", nakVal.optString("pada", ""))
                    }
                } else if (nakVal is String && nakVal.length > 0) {
                    nakshatraName = nakVal
                }
            }
            if (nakshatraName.length == 0) nakshatraName = fallback.nakshatraName
            if (nakshatraSub.length == 0) nakshatraSub = fallback.nakshatraSub

            // --- Abhijit Muhurat ---
            var abhijitTime = json.optString("abhijit_time", json.optString("abhijitTime", ""))
            if (abhijitTime.length == 0) {
                val abhijitVal = json.opt("abhijit") ?: json.opt("abhijitMuhurat") ?: json.opt("abhijit_muhurat")
                if (abhijitVal is JSONObject) {
                    val start = abhijitVal.optString("start", abhijitVal.optString("start_time", ""))
                    val end = abhijitVal.optString("end", abhijitVal.optString("end_time", ""))
                    if (start.length > 0 && end.length > 0) {
                        abhijitTime = "$start - $end"
                    }
                } else if (abhijitVal is String && abhijitVal.length > 0) {
                    abhijitTime = abhijitVal
                }
            }
            if (abhijitTime.length == 0) abhijitTime = fallback.abhijitTime

            // --- Rahu Kaal ---
            var rahuTime = json.optString("rahu_kaal_time", json.optString("rahuKaalTime", json.optString("rahu_kalam", "")))
            if (rahuTime.length == 0) {
                val rahuVal = json.opt("rahuKaal") ?: json.opt("rahu_kaal") ?: json.opt("rahu_kalam") ?: json.opt("rahukaal")
                if (rahuVal is JSONObject) {
                    val start = rahuVal.optString("start", rahuVal.optString("start_time", ""))
                    val end = rahuVal.optString("end", rahuVal.optString("end_time", ""))
                    if (start.length > 0 && end.length > 0) {
                        rahuTime = "$start - $end"
                    }
                } else if (rahuVal is String && rahuVal.length > 0) {
                    rahuTime = rahuVal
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
                abhijitTitle = json.optString("abhijit_title", json.optString("abhijitTitle", fallback.abhijitTitle)),
                abhijitTime = abhijitTime,
                rahuKaalTitle = json.optString("rahu_kaal_title", json.optString("rahuKaalTitle", fallback.rahuKaalTitle)),
                rahuKaalTime = rahuTime,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Panchang JSON: ${e.message}", e)
            null
        }
    }
}




