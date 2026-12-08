package com.sahaj.launcher.util

import com.sahaj.launcher.data.PlaceLocation
import com.sahaj.launcher.data.PlaceLocations
import com.sahaj.launcher.i18n.Lang
import com.sahaj.launcher.i18n.Translator
import java.util.Calendar

data class PanchangData(
    val tithiName: String,
    val tithiSub: String,
    val tithiEndsAt: String,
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

internal data class SunTimes(
    val sunriseMins: Double,
    val sunsetMins: Double,
    val sunriseJD: Double,
    val sunsetJD: Double,
)

/**
 * Kashi-oriented Drik-Ganita astronomical Panchang engine in pure Kotlin.
 *
 * Conventions:
 * - Apparent geocentric ecliptic positions with Lahiri (Chitrapaksha) Ayanamsha.
 * - Daily Panchang limbs sampled at exact local sunrise (NOAA solar algorithm).
 * - Tithi = elongation (Moon - Sun) in 12-degree sectors (1..30).
 * - Nakshatra = sidereal Moon longitude in 27 equal sectors + Pada (1..4).
 * - Rahu Kaal and Abhijit Muhurta derived from exact local daylight duration.
 */
object PanchangUtil {

    private const val JD_UNIX_EPOCH = 2440587.5
    private const val DAY_MS = 86400000.0

    private val TITHI_BASE_EN = arrayOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi"
    )

    private val TITHI_BASE_HI = arrayOf(
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी",
        "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी",
        "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी"
    )

    private val MONTHS_HI = arrayOf(
        "जन०", "फर०", "मार्च", "अप्", "मई", "जून",
        "जुला०", "अग०", "सित०", "अक्टू०", "नव०", "दिस०"
    )

    private val MONTHS_EN = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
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
        val result = deg % 360.0
        return if (result < 0.0) result + 360.0 else result
    }

    private fun toRad(deg: Double): Double = Math.toRadians(deg)
    private fun toDeg(rad: Double): Double = Math.toDegrees(rad)

    /** Standard Lahiri (Chitrapaksha) Ayanamsha in degrees. */
    private fun getLahiriAyanamsha(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        return 23.85305556 + 1.396971278 * t + 0.0003086 * t * t
    }

    /** Apparent geocentric tropical Sun longitude (Jean Meeus, Ch. 25). */
    private fun getApparentSunLongitude(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val l0 = normalizeDegrees(280.46646 + 36000.76983 * t + 0.0003032 * t * t)
        val m = toRad(normalizeDegrees(357.52911 + 35999.05029 * t - 0.0001537 * t * t))

        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * Math.sin(m) +
                (0.019993 - 0.000101 * t) * Math.sin(2.0 * m) +
                0.000289 * Math.sin(3.0 * m)

        val trueLong = l0 + c
        val omega = toRad(125.04 - 1934.136 * t)
        // Apparent longitude corrected for nutation and aberration
        val apparentLong = trueLong - 0.00569 - 0.00478 * Math.sin(omega)
        return normalizeDegrees(apparentLong)
    }

    /** Apparent geocentric tropical Moon longitude (Jean Meeus, Ch. 47). */
    private fun getApparentMoonLongitude(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val t2 = t * t
        val t3 = t2 * t
        val t4 = t3 * t

        val lPrime = normalizeDegrees(218.3164477 + 481267.88123421 * t - 0.0015786 * t2 + t3 / 538841.0 - t4 / 65194000.0)
        val d = toRad(normalizeDegrees(297.8501921 + 445267.1114034 * t - 0.0018819 * t2 + t3 / 545868.0 - t4 / 113065000.0))
        val m = toRad(normalizeDegrees(357.5291092 + 35999.0502909 * t - 0.0001536 * t2 + t3 / 24490000.0))
        val mPrime = toRad(normalizeDegrees(134.9633964 + 477198.8675055 * t + 0.0087414 * t2 + t3 / 69699.0 - t4 / 14712000.0))
        val f = toRad(normalizeDegrees(93.2720950 + 483202.0175233 * t - 0.0036539 * t2 - t3 / 3526000.0 + t4 / 863310000.0))
        val e = 1.0 - 0.002516 * t - 0.0000074 * t2

        val deltaL =
            6.288774 * Math.sin(mPrime) +
                    1.274027 * Math.sin(2.0 * d - mPrime) +
                    0.658314 * Math.sin(2.0 * d) +
                    0.213618 * Math.sin(2.0 * mPrime) -
                    0.185116 * e * Math.sin(m) -
                    0.114332 * Math.sin(2.0 * f) +
                    0.058793 * Math.sin(2.0 * d - 2.0 * mPrime) +
                    0.057066 * e * Math.sin(2.0 * d - m - mPrime) +
                    0.053322 * Math.sin(2.0 * d + mPrime) +
                    0.045758 * e * Math.sin(2.0 * d - m) -
                    0.040923 * e * Math.sin(m - mPrime) -
                    0.034720 * Math.sin(d) -
                    0.030383 * e * Math.sin(m + mPrime) +
                    0.015327 * Math.sin(2.0 * d - 2.0 * f) -
                    0.012528 * Math.sin(mPrime + 2.0 * f) +
                    0.010980 * Math.sin(mPrime - 2.0 * f) +
                    0.010675 * Math.sin(4.0 * d - mPrime) +
                    0.010034 * Math.sin(3.0 * mPrime) +
                    0.008548 * Math.sin(4.0 * d - 2.0 * mPrime) -
                    0.007888 * e * Math.sin(2.0 * d + m - mPrime)

        // Nutation in longitude (principal term)
        val omega = toRad(125.04 - 1934.136 * t)
        val nutation = -0.00478 * Math.sin(omega)

        return normalizeDegrees(lPrime + deltaL + nutation)
    }

    /**
     * Exact NOAA solar calculation for local sunrise and sunset.
     * Uses standard atmospheric refraction (90.833 deg zenith).
     */
    private fun calculateNoaaSunTimes(
        localMidnightMillis: Long,
        lat: Double,
        lon: Double,
        tzOffsetHours: Double,
    ): SunTimes {
        val localMidnightJD = JD_UNIX_EPOCH + (localMidnightMillis.toDouble() / DAY_MS)
        // Evaluate solar parameters at local noon (midnight + 0.5 day)
        val jdNoon = localMidnightJD + 0.5
        val t = (jdNoon - 2451545.0) / 36525.0

        val geomMeanLongSun = normalizeDegrees(280.46646 + t * (36000.76983 + t * 0.0003032))
        val geomMeanAnomSun = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val anomRad = toRad(geomMeanAnomSun)
        val sunEqOfCtr = Math.sin(anomRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                Math.sin(2.0 * anomRad) * (0.019993 - 0.000101 * t) +
                Math.sin(3.0 * anomRad) * 0.000289

        val sunTrueLong = geomMeanLongSun + sunEqOfCtr
        val sunAppLong = sunTrueLong - 0.00569 - 0.00478 * Math.sin(toRad(125.04 - 1934.136 * t))

        val meanObliqEcliptic = 23.0 + (26.0 + ((21.448 - t * (46.815 + t * (0.00059 - t * 0.001813)))) / 60.0) / 60.0
        val obliqCorr = meanObliqEcliptic + 0.00256 * Math.cos(toRad(125.04 - 1934.136 * t))

        val sunDeclin = toDeg(Math.asin(Math.sin(toRad(obliqCorr)) * Math.sin(toRad(sunAppLong))))
        val halfTan = Math.tan(toRad(obliqCorr / 2.0))
        val varY = halfTan * halfTan

        val lRad = toRad(geomMeanLongSun)
        val eqOfTime = 4.0 * toDeg(
            varY * Math.sin(2.0 * lRad) -
                    2.0 * eccentEarthOrbit * Math.sin(anomRad) +
                    4.0 * eccentEarthOrbit * varY * Math.sin(anomRad) * Math.cos(2.0 * lRad) -
                    0.5 * varY * varY * Math.sin(4.0 * lRad) -
                    1.25 * eccentEarthOrbit * eccentEarthOrbit * Math.sin(2.0 * anomRad)
        )

        val latRad = toRad(lat)
        val decRad = toRad(sunDeclin)
        val cosHa = (Math.cos(toRad(90.833)) / (Math.cos(latRad) * Math.cos(decRad))) - (Math.tan(latRad) * Math.tan(decRad))
        val clampedCosHa = Math.max(-1.0, Math.min(1.0, cosHa))
        val haSunriseDeg = toDeg(Math.acos(clampedCosHa))

        val solarNoonMins = 720.0 - 4.0 * lon - eqOfTime + tzOffsetHours * 60.0
        val sunriseMins = Math.max(0.0, Math.min(1440.0, solarNoonMins - haSunriseDeg * 4.0))
        val sunsetMins = Math.max(0.0, Math.min(1440.0, solarNoonMins + haSunriseDeg * 4.0))

        val sunriseJD = localMidnightJD + (sunriseMins / 1440.0)
        val sunsetJD = localMidnightJD + (sunsetMins / 1440.0)

        return SunTimes(sunriseMins, sunsetMins, sunriseJD, sunsetJD)
    }

    private fun formatClockTime(minutesFloat: Double, isHindi: Boolean): String {
        val roundedMins = Math.round(minutesFloat).toInt()
        val totalMinutes = Math.max(0, Math.min(1439, roundedMins))
        val h = (totalMinutes / 60) % 24
        val m = totalMinutes % 60
        val isPm = h >= 12
        val displayH = if (h % 12 == 0) 12 else h % 12
        val mm = if (m < 10) "0$m" else "$m"

        return if (isHindi) {
            val periodStr = when {
                h < 12 -> "प्रातः"
                h < 16 -> "दोपहर"
                else -> "सायं"
            }
            "$periodStr $displayH:$mm"
        } else {
            val periodStr = if (isPm) "PM" else "AM"
            "$displayH:$mm $periodStr"
        }
    }

    private fun calculateTithiEndJD(
        jdSunrise: Double,
        tithiIdx: Int,
    ): Double {
        val targetElongation = (tithiIdx + 1) * 12.0
        var tMin = jdSunrise
        var tMax = jdSunrise + 1.6

        for (i in 0..16) {
            val mid = (tMin + tMax) / 2.0
            val ayanamsha = getLahiriAyanamsha(mid)
            val sunSid = normalizeDegrees(getApparentSunLongitude(mid) - ayanamsha)
            val moonSid = normalizeDegrees(getApparentMoonLongitude(mid) - ayanamsha)
            val elong = normalizeDegrees(moonSid - sunSid)

            val currentElong = if (targetElongation == 360.0 && elong < 180.0) {
                elong + 360.0
            } else {
                elong
            }

            if (currentElong < targetElongation) {
                tMin = mid
            } else {
                tMax = mid
            }
        }
        return (tMin + tMax) / 2.0
    }

    fun getTodayPanchang(location: PlaceLocation): PanchangData {
        return getTodayPanchang(location.latitude, location.longitude)
    }

    fun getTodayPanchang(lat: Double? = null, lon: Double? = null): PanchangData {
        val targetLat = lat ?: PlaceLocations.DEFAULT.latitude
        val targetLon = lon ?: PlaceLocations.DEFAULT.longitude

        val localCal = Calendar.getInstance()
        val isHindi = Translator.language == Lang.HI

        val dayOfWeekIndex = localCal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday ... 6 = Saturday

        // Local midnight timestamp for today
        val midnightCal = localCal.clone() as Calendar
        midnightCal.set(Calendar.HOUR_OF_DAY, 0)
        midnightCal.set(Calendar.MINUTE, 0)
        midnightCal.set(Calendar.SECOND, 0)
        midnightCal.set(Calendar.MILLISECOND, 0)

        val tzOffsetHours = localCal.timeZone.getOffset(midnightCal.timeInMillis).toDouble() / 3600000.0

        // 1. Exact Local Sunrise & Sunset
        val sunTimes = calculateNoaaSunTimes(
            localMidnightMillis = midnightCal.timeInMillis,
            lat = targetLat,
            lon = targetLon,
            tzOffsetHours = tzOffsetHours
        )

        // 2. Sample sidereal positions at exact sunrise JD
        val jdSunrise = sunTimes.sunriseJD
        val ayanamsha = getLahiriAyanamsha(jdSunrise)
        val sunSidereal = normalizeDegrees(getApparentSunLongitude(jdSunrise) - ayanamsha)
        val moonSidereal = normalizeDegrees(getApparentMoonLongitude(jdSunrise) - ayanamsha)

        // 3. Tithi = elongation (Moon - Sun) in 12-degree sectors (0..29)
        val elongation = normalizeDegrees(moonSidereal - sunSidereal)
        val tithiIdx = Math.min(29, Math.floor((elongation + 1e-10) / 12.0).toInt())
        val pakshaIsShukla = tithiIdx < 15
        val localTithiIdx = tithiIdx % 15

        val endJD = calculateTithiEndJD(jdSunrise, tithiIdx)
        val endTimestampMs = Math.round((endJD - JD_UNIX_EPOCH) * DAY_MS)
        val endCal = Calendar.getInstance()
        endCal.timeInMillis = endTimestampMs

        val endDay = endCal.get(Calendar.DAY_OF_MONTH)
        val endMonth = endCal.get(Calendar.MONTH)
        val endHour = endCal.get(Calendar.HOUR_OF_DAY)
        val endMin = endCal.get(Calendar.MINUTE)

        val displayH = if (endHour % 12 == 0) 12 else endHour % 12
        val mm = if (endMin < 10) "0$endMin" else "$endMin"

        val tithiEndsAt = if (isHindi) {
            val monthStr = MONTHS_HI[endMonth]
            val periodStr = when {
                endHour in 4..11 -> "प्रातः"
                endHour in 12..15 -> "दोपहर"
                endHour in 16..19 -> "सायं"
                else -> "रात्रि"
            }
            "$endDay $monthStr, $periodStr $displayH:$mm तक"
        } else {
            val monthStr = MONTHS_EN[endMonth]
            val periodStr = if (endHour >= 12) "PM" else "AM"
            "$endDay $monthStr, $displayH:$mm $periodStr till"
        }

        val tithiName = when {
            tithiIdx == 14 -> if (isHindi) "पूर्णिमा" else "Purnima"
            tithiIdx == 29 -> if (isHindi) "अमावस्या" else "Amavasya"
            else -> {
                val base = if (isHindi) TITHI_BASE_HI[localTithiIdx] else TITHI_BASE_EN[localTithiIdx]
                val prefix = if (pakshaIsShukla) {
                    if (isHindi) "शुक्ल" else "Shukla"
                } else {
                    if (isHindi) "कृष्ण" else "Krishna"
                }
                "$prefix $base"
            }
        }

        // 4. Nakshatra = Sidereal Moon longitude in 27 sectors + Pada (1..4)
        val nakshatraWidth = 360.0 / 27.0
        val nakshatraIdx = Math.min(26, Math.floor((moonSidereal + 1e-10) / nakshatraWidth).toInt())
        val nakshatraBaseName = if (isHindi) NAKSHATRAS_HI[nakshatraIdx] else NAKSHATRAS_EN[nakshatraIdx]

        val degInNakshatra = (moonSidereal + 1e-10) % nakshatraWidth
        val pada = Math.min(4, Math.floor(degInNakshatra / (nakshatraWidth / 4.0)).toInt() + 1)
        val nakshatraSub = if (isHindi) "चरण $pada" else "Pada $pada"

        // 5. Vara
        val varaText = if (isHindi) VARAS_HI[dayOfWeekIndex] else VARAS_EN[dayOfWeekIndex]

        // 6. Day Periods: Rahu Kaal & Abhijit Muhurta (exact Double math)
        val daylightDuration = sunTimes.sunsetMins - sunTimes.sunriseMins
        val eighth = daylightDuration / 8.0

        val rahuSeg = RAHU_SEGMENT[dayOfWeekIndex]
        val rahuStartMins = sunTimes.sunriseMins + (rahuSeg - 1) * eighth
        val rahuEndMins = rahuStartMins + eighth

        val middayMins = (sunTimes.sunriseMins + sunTimes.sunsetMins) / 2.0
        val abhijitHalfWidth = daylightDuration / 30.0
        val abhijitStartMins = middayMins - abhijitHalfWidth
        val abhijitEndMins = middayMins + abhijitHalfWidth

        return PanchangData(
            tithiName = tithiName,
            tithiSub = tithiEndsAt,
            tithiEndsAt = tithiEndsAt,
            sunrise = formatClockTime(sunTimes.sunriseMins, isHindi),
            sunset = formatClockTime(sunTimes.sunsetMins, isHindi),
            vara = varaText,
            nakshatraName = nakshatraBaseName,
            nakshatraSub = nakshatraSub,
            abhijitTitle = if (isHindi) "अभिजीत मुहूर्त • शुभ" else "Abhijit Muhurat • Auspicious",
            abhijitTime = "${formatClockTime(abhijitStartMins, isHindi)} - ${formatClockTime(abhijitEndMins, isHindi)}",
            rahuKaalTitle = if (isHindi) "राहु काल • अशुभ" else "Rahu Kaal • Inauspicious",
            rahuKaalTime = "${formatClockTime(rahuStartMins, isHindi)} - ${formatClockTime(rahuEndMins, isHindi)}",
        )
    }
}