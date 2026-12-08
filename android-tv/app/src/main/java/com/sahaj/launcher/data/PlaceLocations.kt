package com.sahaj.launcher.data

import com.sahaj.launcher.i18n.Lang
import com.sahaj.launcher.i18n.Translator

/**
 * Geographic place location model containing name, latitude, and longitude.
 */
data class PlaceLocation(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val latitude: Double,
    val longitude: Double,
) {
    fun displayName(): String {
        return if (Translator.language == Lang.HI) nameHi else nameEn
    }
}

/**
 * Predefined list of places with their latitude and longitude coordinates.
 */
object PlaceLocations {
    val DEFAULT = PlaceLocation("delhi", "Delhi", "दिल्ली", 28.6139, 77.2090)

    val all: List<PlaceLocation> = listOf(
        DEFAULT,
        PlaceLocation("mumbai", "Mumbai", "मुंबई", 19.0760, 72.8777),
        PlaceLocation("gaziabad", "Gaziabad", "गाज़ियाबाद", 28.6692, 77.4538),
        PlaceLocation("bengluru", "Bangluru (Bangalore)", "बंगलुरु (बेंगलोर)", 12.9716, 77.5946),
        PlaceLocation("shilchar", "Shilchar", "सिलचर", 24.8333, 92.7789),
        PlaceLocation("kolkata", "Kolkata", "कोलकाता", 22.5726, 88.3639),
        PlaceLocation("kanpur", "Kanpur", "कानपुर", 26.4499, 80.3319),
        PlaceLocation("patna", "Patna", "पटना", 25.5941, 85.1376),
        PlaceLocation("indore", "Indore", "इंदौर", 22.7196, 75.8577),
        PlaceLocation("raipur", "Raipur", "रायपुर", 21.2514, 81.6296),
        PlaceLocation("katni", "Katni", "कटनी", 23.8343, 80.3957),
        PlaceLocation("bhopal", "Bhopal", "भोपाल", 23.2599, 77.4126),
        PlaceLocation("prayagraj", "Prayagraj", "प्रयागराज", 25.4358, 81.8463),
        PlaceLocation("nagpur", "Nagpur", "नागपुर", 21.1458, 79.0882),
    )

    fun findById(id: String?): PlaceLocation {
        return all.firstOrNull { it.id == id } ?: DEFAULT
    }
}
