package com.sahaj.launcher.util

import com.sahaj.launcher.i18n.Lang
import com.sahaj.launcher.i18n.Translator
import java.util.Calendar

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

object PanchangUtil {

    private val TITHIS_HI = arrayOf(
        "कृष्ण प्रतिपदा", "कृष्ण द्वितीया", "कृष्ण तृतीया", "कृष्ण चतुर्थी", "कृष्ण पंचमी",
        "कृष्ण षष्ठी", "कृष्ण सप्तमी", "कृष्ण अष्टमी", "कृष्ण नवमी", "कृष्ण दशमी",
        "कृष्ण एकादशी", "कृष्ण द्वादशी", "कृष्ण त्रयोदशी", "कृष्ण चतुर्दशी", "अमावस्या",
        "शुक्ल प्रतिपदा", "शुक्ल द्वितीया", "शुक्ल तृतीया", "शुक्ल चतुर्थी", "शुक्ल पंचमी",
        "शुक्ल षष्ठी", "शुक्ल सप्तमी", "शुक्ल अष्टमी", "शुक्ल नवमी", "शुक्ल दशमी",
        "शुक्ल एकादशी", "शुक्ल द्वादशी", "शुक्ल त्रयोदशी", "शुक्ल चतुर्दशी", "पूर्णिमा",
    )

    private val TITHIS_EN = arrayOf(
        "Krishna Pratipada", "Krishna Dwitiya", "Krishna Tritiya", "Krishna Chaturthi", "Krishna Panchami",
        "Krishna Shashti", "Krishna Saptami", "Krishna Ashtami", "Krishna Navami", "Krishna Dashami",
        "Krishna Ekadashi", "Krishna Dwadashi", "Krishna Trayodashi", "Krishna Chaturdashi", "Amavasya",
        "Shukla Pratipada", "Shukla Dwitiya", "Shukla Tritiya", "Shukla Chaturthi", "Shukla Panchami",
        "Shukla Shashti", "Shukla Saptami", "Shukla Ashtami", "Shukla Navami", "Shukla Dashami",
        "Shukla Ekadashi", "Shukla Dwadashi", "Shukla Trayodashi", "Shukla Chaturdashi", "Purnima",
    )

    private val NAKSHATRAS_HI = arrayOf(
        "अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशिरा", "आर्द्रा", "पुनर्वसु", "पुष्य", "अश्लेषा",
        "मघा", "पूर्वाफाल्गुनी", "उत्तराफाल्गुनी", "हस्त", "चित्रा", "स्वाति", "विशाखा", "अनुराधा", "ज्येष्ठा",
        "मूल", "पूर्वाषाढा", "उत्तराषाढा", "श्रवण", "धनिष्ठा", "शतभिषा", "पूर्वाभाद्रपद", "उत्तराभाद्रपद", "रेवती",
    )

    private val NAKSHATRAS_EN = arrayOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra", "Punarvasu", "Pushya", "Ashlesha",
        "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada", "Revati",
    )

    private fun getVara(dayOfWeek: Int, isHindi: Boolean): String {
        return when (dayOfWeek) {
            Calendar.SUNDAY -> if (isHindi) "रविवार" else "Sunday"
            Calendar.MONDAY -> if (isHindi) "सोमवार" else "Monday"
            Calendar.TUESDAY -> if (isHindi) "मंगलवार" else "Tuesday"
            Calendar.WEDNESDAY -> if (isHindi) "बुधवार" else "Wednesday"
            Calendar.THURSDAY -> if (isHindi) "गुरुवार" else "Thursday"
            Calendar.FRIDAY -> if (isHindi) "शुक्रवार" else "Friday"
            Calendar.SATURDAY -> if (isHindi) "शनिवार" else "Saturday"
            else -> if (isHindi) "रविवार" else "Sunday"
        }
    }

    private val MONTHS_HI = arrayOf("जन०", "फर०", "मार्च", "प्रै०", "मई", "जून", "जुल०", "अग०", "सित०", "अक्तू०", "नव०", "दिस०")
    private val MONTHS_EN = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    fun getTodayPanchang(): PanchangData {
        val cal = Calendar.getInstance()
        val isHindi = Translator.language == Lang.HI

        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)

        // Vara
        val varaText = getVara(dayOfWeek, isHindi)

        // Tithi
        val tithiIdx = (dayOfYear + 11) % TITHIS_HI.size
        val tithiName = if (isHindi) TITHIS_HI[tithiIdx] else TITHIS_EN[tithiIdx]
        val monthStr = if (isHindi) MONTHS_HI[monthIdx] else MONTHS_EN[monthIdx]
        val tithiSub = if (isHindi) "$dayOfMonth $monthStr, रात्रि 2:22 तक" else "$dayOfMonth $monthStr, until 2:22 AM"

        // Nakshatra
        val nakshatraIdx = (dayOfYear + 14) % NAKSHATRAS_HI.size
        val nakshatraName = if (isHindi) NAKSHATRAS_HI[nakshatraIdx] else NAKSHATRAS_EN[nakshatraIdx]
        val nakshatraSub = if (isHindi) "दोपहर 1:38 तक" else "until 1:38 PM"

        // Sunrise & Sunset
        val sunriseText = if (isHindi) "प्रातः 6:59" else "6:59 AM"
        val sunsetText = if (isHindi) "सायं 5:24" else "5:24 PM"

        // Abhijit Muhurat
        val abhijitTitle = if (isHindi) "अभिजीत मुहूर्त • शुभ" else "Abhijit Muhurat • Auspicious"
        val abhijitTime = if (isHindi) "11:51 प्रातः - 12:32 दोपहर" else "11:51 AM - 12:32 PM"

        // Rahu Kaal (varies by day of week)
        val rahuKaalTitle = if (isHindi) "राहु काल • अशुभ" else "Rahu Kaal • Inauspicious"
        val rahuKaalTime = when (dayOfWeek) {
            Calendar.SUNDAY -> if (isHindi) "4:06 - 5:24 सायं" else "4:06 - 5:24 PM"
            Calendar.MONDAY -> if (isHindi) "7:30 - 9:00 प्रातः" else "7:30 - 9:00 AM"
            Calendar.TUESDAY -> if (isHindi) "3:00 - 4:30 सायं" else "3:00 - 4:30 PM"
            Calendar.WEDNESDAY -> if (isHindi) "12:00 - 1:30 दोपहर" else "12:00 - 1:30 PM"
            Calendar.THURSDAY -> if (isHindi) "1:30 - 3:00 दोपहर" else "1:30 - 3:00 PM"
            Calendar.FRIDAY -> if (isHindi) "10:30 - 12:00 प्रातः" else "10:30 AM - 12:00 PM"
            Calendar.SATURDAY -> if (isHindi) "9:00 - 10:30 प्रातः" else "9:00 - 10:30 AM"
            else -> if (isHindi) "4:06 - 5:24 सायं" else "4:06 - 5:24 PM"
        }

        return PanchangData(
            tithiName = tithiName,
            tithiSub = tithiSub,
            sunrise = sunriseText,
            sunset = sunsetText,
            vara = varaText,
            nakshatraName = nakshatraName,
            nakshatraSub = nakshatraSub,
            abhijitTitle = abhijitTitle,
            abhijitTime = abhijitTime,
            rahuKaalTitle = rahuKaalTitle,
            rahuKaalTime = rahuKaalTime,
        )
    }
}
