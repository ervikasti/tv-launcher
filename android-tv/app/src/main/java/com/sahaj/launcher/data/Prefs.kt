package com.sahaj.launcher.data

import android.content.Context
import com.sahaj.launcher.i18n.Lang

/**
 * Saves the viewer's choices on the TV (language, colour theme, large text),
 * so they are remembered after restart.
 */
class Prefs(context: Context) {
    private val store = context.getSharedPreferences("sahaj_prefs", Context.MODE_PRIVATE)

    /** "hi" or "en". Hindi by default. */
    var language: String
        get() = store.getString(KEY_LANGUAGE, Lang.HI) ?: Lang.HI
        set(value) = store.edit().putString(KEY_LANGUAGE, value).apply()

    /** Theme id, see Themes.kt. Default is black theme ("night"). */
    var themeId: String
        get() = store.getString(KEY_THEME, "night") ?: "night"
        set(value) = store.edit().putString(KEY_THEME, value).apply()

    /** True = bigger labels on the app tiles. */
    var largeText: Boolean
        get() = store.getBoolean(KEY_LARGE, false)
        set(value) = store.edit().putBoolean(KEY_LARGE, value).apply()

    /**
     * The apps chosen for the home row, in order (see AppChoices for the key format).
     * null = the viewer never chose, so the default list is used.
     */
    var appKeys: List<String>?
        get() = store.getString(KEY_APPS, null)?.split(",")?.filter { it.isNotEmpty() }
        set(value) {
            val editor = store.edit()
            if (value == null) editor.remove(KEY_APPS) else editor.putString(KEY_APPS, value.joinToString(","))
            editor.apply()
        }

    /** Latitude fetched via IP location. */
    var latitude: Double?
        get() {
            val str = store.getString(KEY_LATITUDE, null) ?: return null
            return try { java.lang.Double.parseDouble(str) } catch (_: Exception) { null }
        }
        set(value) {
            val editor = store.edit()
            if (value == null) editor.remove(KEY_LATITUDE) else editor.putString(KEY_LATITUDE, value.toString())
            editor.apply()
        }

    /** Longitude fetched via IP location. */
    var longitude: Double?
        get() {
            val str = store.getString(KEY_LONGITUDE, null) ?: return null
            return try { java.lang.Double.parseDouble(str) } catch (_: Exception) { null }
        }
        set(value) {
            val editor = store.edit()
            if (value == null) editor.remove(KEY_LONGITUDE) else editor.putString(KEY_LONGITUDE, value.toString())
            editor.apply()
        }

    /** Selected place location ID (e.g. "delhi", "mumbai", etc.). Default is "delhi". */
    var selectedPlaceKey: String
        get() = store.getString(KEY_SELECTED_PLACE, "delhi") ?: "delhi"
        set(value) = store.edit().putString(KEY_SELECTED_PLACE, value).apply()

    private companion object {
        const val KEY_APPS = "apps"
        const val KEY_LANGUAGE = "language"
        const val KEY_THEME = "theme"
        const val KEY_LARGE = "large_text"
        const val KEY_LATITUDE = "latitude"
        const val KEY_LONGITUDE = "longitude"
        const val KEY_SELECTED_PLACE = "selected_place"
    }
}
