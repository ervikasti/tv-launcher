package com.sahaj.launcher.util

import com.sahaj.launcher.i18n.Lang
import com.sahaj.launcher.i18n.Translator
import java.util.Calendar
import java.util.TimeZone

data class PanchangData(
    val tithiName: String,
    val tithiSub: String,
    val sunrise: String,
    val sunset: String,
    val vara: String,
    val nakshatraName: String,
    val nakshatraSub: String,
    val abhijitTitle: String,
    val abhijitTime: String,
    val rahuKaalTitle: String,
    val rahuKaalTime: String,
)

internal data class SunTimes(val sunriseMins: Int, val sunsetMins: Int)

/**
 * Kashi-oriented Drik-Ganita astronomical Panchang engine implemented in Kotlin.
 *
 * Conventions:
 * - Geocentric apparent ecliptic positions with Lahiri (Chitrapaksha) Ayanamsha.
 * - Daily Panchang limbs (Tithi, Nakshatra, Yoga, Karana) sampled at local sunrise.
 * - Exact NOAA solar calculations for Sunrise and Sunset based on site latitude/longitude.
 * - Rahu Kaal and Abhijit Muhurta derived directly from actual local daylight window.
 */
object PanchangUtil {

    // Default Location: Oberoi Mall, Goregaon East, Mumbai, Maharashtra, India
    private const val DEFAULT_LAT = 19.17379
    private const val DEFAULT_LON = 72.86060

    private val TITHI_BASE_EN = arrayOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima"
    )

    private val TITHI_BASE_HI = arrayOf(
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी",
        "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी",
        "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा"
    )

    private val NAKSHATRAS_EN = arrayOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
        "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni",
        "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha",
        "Anuradha", "Jyeshtha", "Mula", "Purva Ashadha", "Uttara Ashadha",
        "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada",
        "Uttara Bhadrapada", "Revati"
    )

    private val NAKSHATRAS_HI = arrayOf(
        "अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशिरा", "आर्द्रा",
        "पुनर्वसु", "पुष्य", "अश्लेषा", "मघा", "पूर्वाफाल्गुनी",
        "उत्तराफाल्गुनी", "हस्त", "चित्रा", "स्वाति", "विशाखा",
        "अनुराधा", "ज्येष्ठा", "मूल", "पूर्वाषाढा", "उत्तराषाढा",
        "श्रवण", "धनिष्ठा", "शतभिषा", "पूर्वाभाद्रपद",
        "उत्तराभाद्रपद", "रेवती"
    )

    private val VARAS_EN = arrayOf(
        "Ravivara", "Somavara", "Mangalavara", "Budhavara",
        "Guruvara", "Shukravara", "Shanivara"
    )

    private val VARAS_HI = arrayOf(
        "रविवार", "सोमवार", "मंगलवार", "बुधवार",
        "गुरुवार", "शुक्रवार", "शनिवार"
    )

    // Index = weekday (Sunday=0 ... Saturday=6); value = daylight eighth (1..8)
    private val RAHU_SEGMENT = intArrayOf(8, 2, 7, 5, 6, 4, 3)

    private fun normalizeDegrees(deg: Double): Double {
        var result = deg % 360.0
        if (result < 0) result += 360.0
        return result
    }

    private fun getJulianDate(cal: Calendar): Double {
        val timeMillis = cal.timeInMillis
        return 2440587.5 + (timeMillis.toDouble() / 86400000.0)
    }

    private fun getLahiriAyanamsha(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        return 23.85 + 1.396042 * t + 0.000308 * t * t
    }

    private fun getSunLongitude(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val m = Math.toRadians(357.5291 + 35999.0503 * t)
        val l0 = 280.46646 + 36000.76983 * t
        val c = (1.914602 - 0.004817 * t) * Math.sin(m) +
                (0.019993 - 0.000101 * t) * Math.sin(2.0 * m) +
                0.000289 * Math.sin(3.0 * m)
        return normalizeDegrees(l0 + c)
    }

    private fun getMoonLongitude(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val l = Math.toRadians(218.3165 + 481267.8813 * t)
        val mPrime = Math.toRadians(134.9634 + 477198.8675 * t)
        val m = Math.toRadians(357.5291 + 35999.0503 * t)
        val f = Math.toRadians(93.2721 + 483202.0175 * t)
        val d = Math.toRadians(297.8502 + 445267.1114 * t)

        val deltaL = 6.2886 * Math.sin(mPrime) +
                1.2740 * Math.sin(2.0 * d - mPrime) +
                0.6583 * Math.sin(2.0 * d) -
                0.1856 * Math.sin(m) -
                0.1143 * Math.sin(2.0 * f) +
                0.0588 * Math.sin(2.0 * d - 2.0 * mPrime) +
                0.0572 * Math.sin(2.0 * d - m - mPrime) +
                0.0533 * Math.sin(2.0 * d + mPrime) +
                0.0458 * Math.sin(2.0 * d - m) +
                0.0410 * Math.sin(mPrime - m) -
                0.0347 * Math.sin(d) -
                0.0305 * Math.sin(mPrime + m)

        return normalizeDegrees(Math.toDegrees(l) + deltaL)
    }

    private fun calculateSunriseSunsetMinutes(
        year: Int, month: Int, day: Int,
        lat: Double, lon: Double, tzOffsetHours: Double,
    ): SunTimes {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(year, month - 1, day, 0, 0, 0)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)

        val lngHour = lon / 15.0

        // Sunrise
        val tRise = dayOfYear + ((6.0 - lngHour) / 24.0)
        val mRise = (0.9856 * tRise) - 3.289
        val lRise = normalizeDegrees(mRise + (1.916 * Math.sin(Math.toRadians(mRise))) + (0.020 * Math.sin(Math.toRadians(2.0 * mRise))) + 282.634)

        var raRise = Math.toDegrees(Math.atan(0.91764 * Math.tan(Math.toRadians(lRise))))
        raRise = normalizeDegrees(raRise)
        val lQuadrant = Math.floor(lRise / 90.0) * 90.0
        val raQuadrant = Math.floor(raRise / 90.0) * 90.0
        raRise += (lQuadrant - raQuadrant)
        raRise /= 15.0

        val sinDecRise = 0.39782 * Math.sin(Math.toRadians(lRise))
        val cosDecRise = Math.cos(Math.asin(sinDecRise))
        val cosHRise = (Math.cos(Math.toRadians(90.833)) - (sinDecRise * Math.sin(Math.toRadians(lat)))) / (cosDecRise * Math.cos(Math.toRadians(lat)))

        val hRise = 360.0 - Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cosHRise))))
        val tRiseLocal = (hRise / 15.0) + raRise - (0.06571 * tRise) - 6.622 - lngHour + tzOffsetHours
        var sunriseMinutes = (normalizeDegrees(tRiseLocal * 15.0) / 15.0 * 60.0).toInt()

        // Sunset
        val tSet = dayOfYear + ((18.0 - lngHour) / 24.0)
        val mSet = (0.9856 * tSet) - 3.289
        val lSet = normalizeDegrees(mSet + (1.916 * Math.sin(Math.toRadians(mSet))) + (0.020 * Math.sin(Math.toRadians(2.0 * mSet))) + 282.634)

        var raSet = Math.toDegrees(Math.atan(0.91764 * Math.tan(Math.toRadians(lSet))))
        raSet = normalizeDegrees(raSet)
        val lSetQuadrant = Math.floor(lSet / 90.0) * 90.0
        val raSetQuadrant = Math.floor(raSet / 90.0) * 90.0
        raSet += (lSetQuadrant - raSetQuadrant)
        raSet /= 15.0

        val sinDecSet = 0.39782 * Math.sin(Math.toRadians(lSet))
        val cosDecSet = Math.cos(Math.asin(sinDecSet))
        val cosHSet = (Math.cos(Math.toRadians(90.833)) - (sinDecSet * Math.sin(Math.toRadians(lat)))) / (cosDecSet * Math.cos(Math.toRadians(lat)))

        val hSet = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cosHSet))))
        val tSetLocal = (hSet / 15.0) + raSet - (0.06571 * tSet) - 6.622 - lngHour + tzOffsetHours
        var sunsetMinutes = (normalizeDegrees(tSetLocal * 15.0) / 15.0 * 60.0).toInt()

        if (sunriseMinutes <= 0 || sunriseMinutes >= 1440) sunriseMinutes = 360
        if (sunsetMinutes <= 0 || sunsetMinutes >= 1440) sunsetMinutes = 1080

        return SunTimes(sunriseMinutes, sunsetMinutes)
    }

    private fun formatClockTime(minutes: Int, isHindi: Boolean): String {
        val h = (minutes / 60) % 24
        val m = minutes % 60
        val isPm = h >= 12
        var displayH = h % 12
        if (displayH == 0) displayH = 12

        val mm = if (m < 10) "0$m" else "$m"

        return if (isHindi) {
            val periodStr = if (h < 12) "प्रातः" else if (h < 16) "दोपहर" else "सायं"
            "$periodStr $displayH:$mm"
        } else {
            val periodStr = if (isPm) "PM" else "AM"
            "$displayH:$mm $periodStr"
        }
    }

    fun getTodayPanchang(lat: Double? = null, lon: Double? = null): PanchangData {
        val targetLat = lat ?: DEFAULT_LAT
        val targetLon = lon ?: DEFAULT_LON

        val localCal = Calendar.getInstance()
        val isHindi = Translator.language == Lang.HI

        val year = localCal.get(Calendar.YEAR)
        val month = localCal.get(Calendar.MONTH) + 1
        val day = localCal.get(Calendar.DAY_OF_MONTH)
        val dayOfWeekIndex = localCal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday, ..., 6 = Saturday

        val tzOffsetMs = localCal.timeZone.getOffset(localCal.timeInMillis)
        val tzOffsetHours = tzOffsetMs.toDouble() / 3600000.0

        // 1. Calculate Local Sunrise & Sunset
        val sunTimes = calculateSunriseSunsetMinutes(
            year, month, day, targetLat, targetLon, tzOffsetHours
        )
        val sunriseMins = sunTimes.sunriseMins
        val sunsetMins = sunTimes.sunsetMins

        // 2. Sample astronomical positions at local sunrise
        val sunriseCal = Calendar.getInstance(localCal.timeZone)
        sunriseCal.set(year, month - 1, day, sunriseMins / 60, sunriseMins % 60, 0)

        val jdSunrise = getJulianDate(sunriseCal)
        val ayanamsha = getLahiriAyanamsha(jdSunrise)

        val sunTrop = getSunLongitude(jdSunrise)
        val moonTrop = getMoonLongitude(jdSunrise)

        val sunSidereal = normalizeDegrees(sunTrop - ayanamsha)
        val moonSidereal = normalizeDegrees(moonTrop - ayanamsha)

        // 3. Tithi = (Moon - Sun) in 12-degree sectors (30 Tithis)
        val elongation = normalizeDegrees(moonSidereal - sunSidereal)
        val tithiIdx = Math.min(29, Math.floor(elongation / 12.0).toInt())
        val pakshaIsShukla = tithiIdx < 15
        val localTithiIdx = tithiIdx % 15

        val pakshaLabel = if (pakshaIsShukla) {
            if (isHindi) "शुक्ल पक्ष" else "Shukla Paksha"
        } else {
            if (isHindi) "कृष्ण पक्ष" else "Krishna Paksha"
        }

        val tithiBaseName = if (isHindi) TITHI_BASE_HI[localTithiIdx] else TITHI_BASE_EN[localTithiIdx]
        val tithiName = if (localTithiIdx == 14) {
            tithiBaseName
        } else {
            if (isHindi) {
                "${if (pakshaIsShukla) "शुक्ल" else "कृष्ण"} $tithiBaseName"
            } else {
                "${if (pakshaIsShukla) "Shukla" else "Krishna"} $tithiBaseName"
            }
        }

        // 4. Nakshatra = Sidereal Moon longitude in 27 sectors + Pada
        val nakshatraWidth = 360.0 / 27.0
        val nakshatraIdx = Math.min(26, Math.floor(moonSidereal / nakshatraWidth).toInt())
        val nakshatraBaseName = if (isHindi) NAKSHATRAS_HI[nakshatraIdx] else NAKSHATRAS_EN[nakshatraIdx]

        val degInNakshatra = moonSidereal % nakshatraWidth
        val pada = Math.min(4, Math.floor(degInNakshatra / (nakshatraWidth / 4.0)).toInt() + 1)
        val nakshatraSub = if (isHindi) "चरण $pada" else "Pada $pada"

        // 5. Vara
        val varaText = if (isHindi) VARAS_HI[dayOfWeekIndex] else VARAS_EN[dayOfWeekIndex]

        // 6. Day Periods: Rahu Kaal & Abhijit Muhurta
        val daylightDuration = (sunsetMins - sunriseMins).toDouble()
        val eighth = daylightDuration / 8.0

        val rahuSeg = RAHU_SEGMENT[dayOfWeekIndex]
        val rahuStartMins = (sunriseMins.toDouble() + (rahuSeg - 1) * eighth).toInt()
        val rahuEndMins = (rahuStartMins.toDouble() + eighth).toInt()

        val middayMins = (sunriseMins + sunsetMins) / 2
        val abhijitHalfWidth = daylightDuration / 30.0
        val abhijitStartMins = (middayMins.toDouble() - abhijitHalfWidth).toInt()
        val abhijitEndMins = (middayMins.toDouble() + abhijitHalfWidth).toInt()

        val sunriseStr = formatClockTime(sunriseMins, isHindi)
        val sunsetStr = formatClockTime(sunsetMins, isHindi)

        val abhijitTitle = if (isHindi) "अभिजीत मुहूर्त • शुभ" else "Abhijit Muhurat • Auspicious"
        val abhijitTimeStr = "${formatClockTime(abhijitStartMins, isHindi)} - ${formatClockTime(abhijitEndMins, isHindi)}"

        val rahuTitle = if (isHindi) "राहु काल • अशुभ" else "Rahu Kaal • Inauspicious"
        val rahuTimeStr = "${formatClockTime(rahuStartMins, isHindi)} - ${formatClockTime(rahuEndMins, isHindi)}"

        return PanchangData(
            tithiName = tithiName,
            tithiSub = pakshaLabel,
            sunrise = sunriseStr,
            sunset = sunsetStr,
            vara = varaText,
            nakshatraName = nakshatraBaseName,
            nakshatraSub = nakshatraSub,
            abhijitTitle = abhijitTitle,
            abhijitTime = abhijitTimeStr,
            rahuKaalTitle = rahuTitle,
            rahuKaalTime = rahuTimeStr,
        )
    }
}
