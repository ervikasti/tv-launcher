package com.sahaj.launcher.util

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Data holder for latitude and longitude retrieved via IP geolocation. */
data class LocationCoordinates(
    val latitude: Double,
    val longitude: Double,
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
)

/**
 * Utility to fetch the TV's geographic location (latitude and longitude)
 * based on its public internet IP address.
 */
object IpLocationUtil {

    private const val USER_AGENT = "Mozilla/5.0 (Android TV; SahajTVLauncher/1.0)"

    /**
     * Fetches latitude and longitude using the device's public IP address.
     * Tries multiple IP geolocation APIs for resilience.
     * MUST be called from a background thread.
     */
    fun fetchLocationByIp(): LocationCoordinates? {
        return fetchFromIpApi() ?: fetchFromIpApiCo() ?: fetchFromIpInfo()
    }

    private fun sanitize(str: String?): String? {
        return if (str != null && str.length > 0) str else null
    }

    private fun fetchFromIpApi(): LocationCoordinates? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("http://ip-api.com/json/?fields=status,lat,lon,city,regionName,country")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val sb = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()

                val json = JSONObject(sb.toString())
                if ("success" == json.optString("status")) {
                    val lat = json.optDouble("lat", Double.NaN)
                    val lon = json.optDouble("lon", Double.NaN)
                    if (!java.lang.Double.isNaN(lat) && !java.lang.Double.isNaN(lon)) {
                        LocationCoordinates(
                            latitude = lat,
                            longitude = lon,
                            city = sanitize(json.optString("city", "")),
                            region = sanitize(json.optString("regionName", "")),
                            country = sanitize(json.optString("country", "")),
                        )
                    } else null
                } else null
            } else null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchFromIpApiCo(): LocationCoordinates? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("https://ipapi.co/json/")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val sb = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()

                val json = JSONObject(sb.toString())
                val lat = json.optDouble("latitude", Double.NaN)
                val lon = json.optDouble("longitude", Double.NaN)
                if (!java.lang.Double.isNaN(lat) && !java.lang.Double.isNaN(lon)) {
                    LocationCoordinates(
                        latitude = lat,
                        longitude = lon,
                        city = sanitize(json.optString("city", "")),
                        region = sanitize(json.optString("region", "")),
                        country = sanitize(json.optString("country_name", "")),
                    )
                } else null
            } else null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchFromIpInfo(): LocationCoordinates? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("https://ipinfo.io/json")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val sb = StringBuilder()
                var line = reader.readLine()
                while (line != null) {
                    sb.append(line)
                    line = reader.readLine()
                }
                reader.close()

                val json = JSONObject(sb.toString())
                val locStr = json.optString("loc", "") as java.lang.String
                val commaPos = locStr.indexOf(",")
                if (commaPos > 0) {
                    val latStr = locStr.substring(0, commaPos)
                    val lonStr = locStr.substring(commaPos + 1)
                    val lat = try { java.lang.Double.parseDouble(latStr) } catch (_: Exception) { null }
                    val lon = try { java.lang.Double.parseDouble(lonStr) } catch (_: Exception) { null }
                    if (lat != null && lon != null) {
                        LocationCoordinates(
                            latitude = lat,
                            longitude = lon,
                            city = sanitize(json.optString("city", "")),
                            region = sanitize(json.optString("region", "")),
                            country = sanitize(json.optString("country", "")),
                        )
                    } else null
                } else null
            } else null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}

