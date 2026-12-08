package com.sahaj.launcher.ui

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.sahaj.launcher.R
import com.sahaj.launcher.config.LauncherConfig
import com.sahaj.launcher.config.LauncherTheme
import com.sahaj.launcher.config.Themes
import com.sahaj.launcher.config.displayName
import com.sahaj.launcher.data.AppChoices
import com.sahaj.launcher.data.Choice
import com.sahaj.launcher.data.PlaceLocation
import com.sahaj.launcher.data.PlaceLocations
import com.sahaj.launcher.data.Prefs
import com.sahaj.launcher.i18n.Keys
import com.sahaj.launcher.i18n.Lang
import com.sahaj.launcher.i18n.TextBinder
import com.sahaj.launcher.i18n.Translator
import com.sahaj.launcher.util.AppLauncher

/**
 * The Settings pop-up with five tabs:
 *   1. "Look & feel"      - choose a colour theme
 *   2. "Language & text"  - choose Hindi / English and larger labels
 *   3. "Choose apps"      - choose which apps appear on the home row
 *   4. "Location"         - select place for Panchang calculations
 *   5. "TV Settings"      - open default TV system settings
 * Changes apply immediately and are saved through [Prefs].
 */
class SettingsDialog(
    private val context: Context,
    private val prefs: Prefs,
    private val listener: Listener,
) {
    /** Tells the home screen to redraw after a change. */
    interface Listener {
        fun onLanguageChanged()
        fun onThemeChanged()
        fun onLargeTextChanged()
        /** Called once, when the pop-up closes, if the chosen apps were changed. */
        fun onAppsChanged()
        /** Called when location place selection is changed. */
        fun onLocationChanged()
    }

    val dialog = Dialog(context, R.style.Theme_Sahaj_Dialog)

    private val binder = TextBinder()          // texts inside this pop-up
    private val themeCards = ArrayList<ThemeCard>()
    private val languageButtons = ArrayList<Pair<String, LinearLayout>>()
    private val languageChecks = ArrayList<ImageView>()

    // "Choose apps" tab state
    private val chosenKeys = ArrayList<String>(prefs.appKeys ?: AppChoices.defaultKeys())
    private val appRows = ArrayList<AppRow>()
    private var appsBuilt = false      // the list is built only when the tab is first opened (saves time)
    private var appsDirty = false      // true once the viewer changed the apps
    private lateinit var countView: TextView

    // "Location" tab state
    private val locationRows = ArrayList<Pair<PlaceLocation, LinearLayout>>()
    private val locationChecks = ArrayList<ImageView>()
    private lateinit var dropdownButton: LinearLayout
    private lateinit var dropdownText: TextView
    private lateinit var dropdownArrow: TextView
    private lateinit var dropdownListContainer: LinearLayout
    private var isDropdownExpanded = false

    private lateinit var card: ScrollView
    private lateinit var tabTheme: TextView
    private lateinit var tabGeneral: TextView
    private lateinit var tabApps: TextView
    private lateinit var tabLocation: TextView
    private lateinit var tabTvSettings: TextView
    private lateinit var themePanel: View
    private lateinit var generalPanel: View
    private lateinit var appsPanel: LinearLayout
    private lateinit var locationPanel: View
    private lateinit var tvSettingsPanel: View
    private lateinit var toggleTrack: LinearLayout
    private lateinit var tabTrack: LinearLayout
    private var currentTab = TAB_THEME

    /** One theme choice in the grid. */
    private class ThemeCard(val theme: LauncherTheme, val root: LinearLayout, val check: ImageView)

    /** One app line in the "Choose apps" list. */
    private class AppRow(val key: String, val root: LinearLayout, val check: ImageView)

    init {
        dialog.setContentView(buildRoot())
        dialog.window?.setLayout(MATCH, MATCH)
        dialog.setOnShowListener { tabTheme.requestFocus() }
        dialog.setOnDismissListener { if (appsDirty) listener.onAppsChanged() }
        updateTabs()
        updateThemeCards()
        updateLanguageButtons()
        updateToggle()
    }

    fun show() = dialog.show()

    // ------------------------------------------------------------ structure

    private fun buildRoot(): View {
        val root = FrameLayout(context)
        root.setOnClickListener { dialog.dismiss() }   // tap outside closes (touch only)

        card = ScrollView(context)
        card.isClickable = true
        card.isVerticalScrollBarEnabled = false
        card.overScrollMode = View.OVER_SCROLL_NEVER
        card.clipToOutline = true
        card.background = Ui.shape(context, Themes.byId(prefs.themeId).surface, 28)

        val column = LinearLayout(context)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(context.dp(28), context.dp(24), context.dp(28), context.dp(24))
        column.addView(buildTitleRow(), LinearLayout.LayoutParams(MATCH, WRAP))
        column.addView(buildTabs(), marginTop(20))

        themePanel = buildThemePanel()
        generalPanel = buildGeneralPanel()
        appsPanel = LinearLayout(context)          // filled later, when the tab is opened
        appsPanel.orientation = LinearLayout.VERTICAL
        locationPanel = buildLocationPanel()
        tvSettingsPanel = buildTvSettingsPanel()

        column.addView(themePanel, marginTop(16))
        column.addView(generalPanel, marginTop(16))
        column.addView(appsPanel, marginTop(16))
        column.addView(locationPanel, marginTop(16))
        column.addView(tvSettingsPanel, marginTop(16))

        val note = Ui.text(context, 12f, Palette.TEXT_MUTED)
        binder.bind(note, Keys.PREFS_SAVED)
        column.addView(note, marginTop(18))
        card.addView(column)

        val cardParams = FrameLayout.LayoutParams(context.dp(560), WRAP, Gravity.CENTER)
        cardParams.topMargin = context.dp(20)
        cardParams.bottomMargin = context.dp(20)
        root.addView(card, cardParams)
        return root
    }

    /** Title on the left, round close (X) button on the right. */
    private fun buildTitleRow(): View {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val title = Ui.text(context, 22f, Palette.TEXT, medium = true)
        binder.bind(title, Keys.SETTINGS_TITLE)
        row.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f))

        val close = FrameLayout(context)
        Ui.makeFocusable(close)
        close.background = Ui.focusStates(
            Ui.circle(Palette.CLOSE_BG),
            ringCircle(Palette.CLOSE_BG),
        )
        close.addView(
            Ui.icon(context, R.drawable.ic_close, Palette.TEXT),
            FrameLayout.LayoutParams(context.dp(22), context.dp(22), Gravity.CENTER),
        )
        close.setOnClickListener { dialog.dismiss() }
        row.addView(close, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        return row
    }

    /** The five tab buttons. */
    private fun buildTabs(): View {
        tabTrack = LinearLayout(context)
        tabTrack.orientation = LinearLayout.HORIZONTAL
        tabTrack.setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4))
        tabTrack.background = Ui.shape(context, Palette.TAB_TRACK, 16)

        tabTheme = buildTab(Keys.TAB_THEME) { currentTab = TAB_THEME; updateTabs() }
        tabGeneral = buildTab(Keys.TAB_GENERAL) { currentTab = TAB_GENERAL; updateTabs() }
        tabApps = buildTab(Keys.TAB_APPS) { currentTab = TAB_APPS; updateTabs() }
        tabLocation = buildTab(Keys.TAB_LOCATION) { currentTab = TAB_LOCATION; updateTabs() }
        tabTvSettings = buildTab(Keys.TAB_TV_SETTINGS) { currentTab = TAB_TV_SETTINGS; updateTabs() }

        for (tab in listOf(tabTheme, tabGeneral, tabApps, tabLocation, tabTvSettings)) {
            val params = LinearLayout.LayoutParams(0, context.dp(44), 1f)
            params.leftMargin = context.dp(2)
            params.rightMargin = context.dp(2)
            tabTrack.addView(tab, params)
        }
        return tabTrack
    }

    private fun buildTab(key: String, onClick: () -> Unit): TextView {
        val tab = Ui.text(context, 11f, Palette.TAB_TEXT, medium = true)
        tab.gravity = Gravity.CENTER
        Ui.makeFocusable(tab)
        binder.bind(tab, key)
        tab.setOnClickListener { onClick() }
        return tab
    }

    // ---------------------------------------------------------- theme panel

    private fun buildThemePanel(): View {
        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL

        val hint = Ui.text(context, 13f, Palette.TEXT_MUTED)
        binder.bind(hint, Keys.THEME_HINT)
        panel.addView(hint, LinearLayout.LayoutParams(MATCH, WRAP))

        // 2 columns grid of theme cards
        var row: LinearLayout? = null
        Themes.all.forEachIndexed { index, theme ->
            if (index % 2 == 0) {
                row = LinearLayout(context)
                row!!.orientation = LinearLayout.HORIZONTAL
                panel.addView(row, marginTop(10))
            }
            val themeCard = buildThemeCard(theme)
            themeCards.add(themeCard)
            val params = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (index % 2 == 0) params.rightMargin = context.dp(6) else params.leftMargin = context.dp(6)
            row!!.addView(themeCard.root, params)
        }

        val current = Ui.text(context, 13f, Palette.TEXT_MUTED)
        binder.bind(current) { Translator.t(Keys.THEME_CURRENT, Translator.t(Themes.byId(prefs.themeId).nameKey)) }
        panel.addView(current, marginTop(14))
        return panel
    }

    private fun buildThemeCard(theme: LauncherTheme): ThemeCard {
        val root = LinearLayout(context)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(context.dp(10), context.dp(10), context.dp(10), context.dp(10))
        Ui.makeFocusable(root)

        // Preview strip: theme background with three colour chips
        val preview = LinearLayout(context)
        preview.orientation = LinearLayout.HORIZONTAL
        preview.gravity = Gravity.CENTER
        preview.background = Ui.shape(context, theme.background, 8)
        val chips = if (theme.isDark) {
            listOf(theme.accent, Color.parseColor("#333333"), Color.parseColor("#ffffff"))
        } else {
            listOf(theme.accent, Color.parseColor("#e0e8d9"), Color.parseColor("#e7e7f2"))
        }
        for (chip in chips) {
            val view = View(context)
            view.background = Ui.shape(context, chip, 6)
            val params = LinearLayout.LayoutParams(context.dp(28), context.dp(20))
            params.leftMargin = context.dp(4)
            params.rightMargin = context.dp(4)
            preview.addView(view, params)
        }
        root.addView(preview, LinearLayout.LayoutParams(MATCH, context.dp(40)))

        // Name + tick
        val line = LinearLayout(context)
        line.orientation = LinearLayout.HORIZONTAL
        line.gravity = Gravity.CENTER_VERTICAL
        val nameColor = if (theme.isDark) Color.WHITE else Palette.TEXT
        val name = Ui.text(context, 14f, nameColor, medium = true)
        binder.bind(name, theme.nameKey)
        line.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
        val check = Ui.icon(context, R.drawable.ic_check, nameColor)
        line.addView(check, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))
        root.addView(line, marginTop(8))

        root.setOnClickListener {
            prefs.themeId = theme.id
            card.background = Ui.shape(context, theme.surface, 28)
            updateThemeCards()
            binder.refresh()              // "Current theme: ..." line
            listener.onThemeChanged()
        }
        return ThemeCard(theme, root, check)
    }

    /** Re-draws borders and ticks so the chosen theme is marked. */
    private fun updateThemeCards() {
        for (item in themeCards) {
            val chosen = item.theme.id == prefs.themeId
            val border = if (chosen) {
                if (item.theme.isDark) Color.parseColor("#81c784") else Palette.THEME_SELECTED_BORDER
            } else {
                if (item.theme.isDark) Color.parseColor("#333333") else Palette.THEME_BORDER
            }
            val focusRing = if (item.theme.isDark) Color.parseColor("#81c784") else Palette.FOCUS_RING
            item.root.background = Ui.focusStates(
                Ui.shape(context, item.theme.surface, 16, border, 2),
                Ui.shape(context, item.theme.surface, 16, focusRing, 4),
            )
            item.check.visibility = if (chosen) View.VISIBLE else View.INVISIBLE
        }
    }

    // -------------------------------------------------------- general panel

    private fun buildGeneralPanel(): View {
        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL

        val label = Ui.text(context, 15f, Palette.TEXT, medium = true)
        binder.bind(label, Keys.LANGUAGE_LABEL)
        panel.addView(label, LinearLayout.LayoutParams(MATCH, WRAP))

        // Language buttons side by side
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        val options = listOf(Lang.HI to Keys.LANG_HINDI, Lang.EN to Keys.LANG_ENGLISH)
        options.forEachIndexed { index, option ->
            val button = buildLanguageButton(option.first, option.second)
            val params = LinearLayout.LayoutParams(0, context.dp(52), 1f)
            if (index == 0) params.rightMargin = context.dp(6) else params.leftMargin = context.dp(6)
            row.addView(button, params)
        }
        panel.addView(row, marginTop(12))

        // Larger text switch
        panel.addView(buildLargeTextRow(), marginTop(22))
        return panel
    }

    private fun buildLanguageButton(code: String, textKey: String): LinearLayout {
        val button = LinearLayout(context)
        button.orientation = LinearLayout.HORIZONTAL
        button.gravity = Gravity.CENTER_VERTICAL
        button.setPadding(context.dp(18), 0, context.dp(18), 0)
        Ui.makeFocusable(button)

        val name = Ui.text(context, 16f, Palette.TEXT)
        binder.bind(name, textKey)
        button.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
        val check = Ui.icon(context, R.drawable.ic_check, Palette.TEXT)
        button.addView(check, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))

        button.setOnClickListener {
            prefs.language = code
            Translator.language = code
            binder.refresh()              // texts in this pop-up (including the apps list)
            updateLanguageButtons()
            updateLocationDisplay()
            listener.onLanguageChanged()  // texts on the home screen
        }
        languageButtons.add(code to button)
        languageChecks.add(check)
        return button
    }

    private fun updateLanguageButtons() {
        languageButtons.forEachIndexed { index, item ->
            val chosen = item.first == prefs.language
            item.second.background = choiceBackground(chosen)
            languageChecks[index].visibility = if (chosen) View.VISIBLE else View.INVISIBLE
        }
    }

    /** Row with the text "Larger app labels" and an on/off switch. */
    private fun buildLargeTextRow(): View {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(context.dp(20), 0, context.dp(20), 0)
        Ui.makeFocusable(row)
        row.background = Ui.focusStates(
            Ui.shape(context, Palette.TOGGLE_ROW, 16),
            Ui.shape(context, Palette.TOGGLE_ROW, 16, Palette.FOCUS_RING, 3),
        )

        val text = Ui.text(context, 16f, Palette.TEXT)
        binder.bind(text, Keys.LARGE_TEXT)
        row.addView(text, LinearLayout.LayoutParams(0, WRAP, 1f))

        // The switch: a pill with a white knob that sits left (off) or right (on).
        toggleTrack = LinearLayout(context)
        toggleTrack.orientation = LinearLayout.HORIZONTAL
        toggleTrack.setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4))
        val knob = View(context)
        knob.background = Ui.circle(Color.WHITE)
        toggleTrack.addView(knob, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))
        row.addView(toggleTrack, LinearLayout.LayoutParams(context.dp(48), context.dp(28)))

        row.minimumHeight = context.dp(60)
        row.setOnClickListener {
            prefs.largeText = !prefs.largeText
            updateToggle()
            listener.onLargeTextChanged()
        }
        return row
    }

    private fun updateToggle() {
        val on = prefs.largeText
        toggleTrack.gravity = if (on) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.START or Gravity.CENTER_VERTICAL
        toggleTrack.background = Ui.shape(context, if (on) Palette.THEME_SELECTED_BORDER else Palette.TOGGLE_OFF, 14)
    }

    // ----------------------------------------------------------- apps panel

    /**
     * Builds the "Choose apps" list. Done only the first time the tab is opened,
     * because listing every installed app takes a moment on slow TVs.
     */
    private fun fillAppsPanel() {
        val choices = AppChoices.listChoices(context)

        // Forget saved apps that are no longer installed; never leave the row empty.
        val valid = choices.map { it.key }.toSet()
        chosenKeys.retainAll(valid)
        if (chosenKeys.isEmpty()) chosenKeys.addAll(AppChoices.defaultKeys())

        val hint = Ui.text(context, 13f, Palette.TEXT_MUTED)
        binder.bind(hint, Keys.APPS_HINT)
        appsPanel.addView(hint, LinearLayout.LayoutParams(MATCH, WRAP))

        countView = Ui.text(context, 13f, Palette.TEXT, medium = true)
        binder.bind(countView) { countText() }
        appsPanel.addView(countView, marginTop(8))

        appsPanel.addView(buildResetButton(), marginTop(10))

        for (choice in choices) {
            val row = buildAppRow(choice)
            appRows.add(row)
            appsPanel.addView(row.root, marginTop(8))
        }
        updateAppRows()
    }

    /** "Restore default apps" button. */
    private fun buildResetButton(): View {
        val button = LinearLayout(context)
        button.orientation = LinearLayout.HORIZONTAL
        button.gravity = Gravity.CENTER
        Ui.makeFocusable(button)
        button.background = Ui.focusStates(
            Ui.shape(context, Palette.TOGGLE_ROW, 16),
            Ui.shape(context, Palette.TOGGLE_ROW, 16, Palette.FOCUS_RING, 3),
        )
        val text = Ui.text(context, 15f, Palette.TEXT, medium = true)
        binder.bind(text, Keys.APPS_RESET)
        button.addView(text, LinearLayout.LayoutParams(WRAP, WRAP))
        button.minimumHeight = context.dp(48)
        button.setOnClickListener {
            chosenKeys.clear()
            chosenKeys.addAll(AppChoices.defaultKeys())
            saveApps()
        }
        return button
    }

    /** One line: app name + tick when chosen. Pressing OK adds / removes the app. */
    private fun buildAppRow(choice: Choice): AppRow {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(context.dp(18), context.dp(12), context.dp(18), context.dp(12))
        row.minimumHeight = context.dp(48)
        Ui.makeFocusable(row)

        val name = Ui.text(context, 15f, Palette.TEXT)
        binder.bind(name) { choiceLabel(choice) }
        row.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
        val check = Ui.icon(context, R.drawable.ic_check, Palette.TEXT)
        row.addView(check, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))

        row.setOnClickListener { toggleApp(choice.key) }
        return AppRow(choice.key, row, check)
    }

    /** Name shown in the list; built-in apps that are not installed get a small note. */
    private fun choiceLabel(choice: Choice): String {
        val entry = choice.entry ?: return choice.label ?: ""
        val name = entry.displayName()
        return if (AppLauncher.isInstalled(context, entry)) {
            name
        } else {
            name + " (" + Translator.t(Keys.APPS_NOT_INSTALLED) + ")"
        }
    }

    private fun countText(): String = Translator.t(Keys.APPS_COUNT, chosenKeys.size, LauncherConfig.MAX_APPS)

    /** Adds the app to the home row, or removes it. At least 1 and at most MAX_APPS stay. */
    private fun toggleApp(key: String) {
        if (chosenKeys.contains(key)) {
            if (chosenKeys.size <= 1) return
            chosenKeys.remove(key)
        } else {
            if (chosenKeys.size >= LauncherConfig.MAX_APPS) return
            chosenKeys.add(key)
        }
        saveApps()
    }

    /** Saves the choice; the home screen is updated when this pop-up closes. */
    private fun saveApps() {
        prefs.appKeys = chosenKeys.toList()
        appsDirty = true
        updateAppRows()
    }

    /** Ticks and borders for every line, plus the "Apps chosen: x / y" counter. */
    private fun updateAppRows() {
        for (item in appRows) {
            val chosen = chosenKeys.contains(item.key)
            item.root.background = choiceBackground(chosen)
            item.check.visibility = if (chosen) View.VISIBLE else View.INVISIBLE
        }
        countView.text = countText()
    }

    // ------------------------------------------------------- location panel

    private fun buildLocationPanel(): View {
        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL

        val hint = Ui.text(context, 13f, Palette.TEXT_MUTED)
        binder.bind(hint, Keys.LOCATION_HINT)
        panel.addView(hint, LinearLayout.LayoutParams(MATCH, WRAP))

        val label = Ui.text(context, 15f, Palette.TEXT, medium = true)
        binder.bind(label, Keys.LOCATION_LABEL)
        panel.addView(label, marginTop(12))

        // Dropdown Selector Button
        dropdownButton = LinearLayout(context)
        dropdownButton.orientation = LinearLayout.HORIZONTAL
        dropdownButton.gravity = Gravity.CENTER_VERTICAL
        dropdownButton.setPadding(context.dp(18), context.dp(12), context.dp(18), context.dp(12))
        dropdownButton.minimumHeight = context.dp(50)
        Ui.makeFocusable(dropdownButton)
        dropdownButton.background = Ui.focusStates(
            Ui.shape(context, Palette.TOGGLE_ROW, 16, Palette.CHOICE_BORDER, 1),
            Ui.shape(context, Palette.TOGGLE_ROW, 16, Palette.FOCUS_RING, 3),
        )

        val locIcon = Ui.text(context, 16f, Palette.TEXT)
        locIcon.text = "📍 "
        dropdownButton.addView(locIcon, LinearLayout.LayoutParams(WRAP, WRAP))

        dropdownText = Ui.text(context, 15f, Palette.TEXT, medium = true)
        val textParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        dropdownButton.addView(dropdownText, textParams)

        dropdownArrow = Ui.text(context, 14f, Palette.TEXT_MUTED)
        dropdownArrow.text = "▼"
        dropdownButton.addView(dropdownArrow, LinearLayout.LayoutParams(WRAP, WRAP))

        dropdownButton.setOnClickListener {
            toggleDropdown()
        }
        panel.addView(dropdownButton, marginTop(8))

        // Dropdown List Container (initially collapsed)
        dropdownListContainer = LinearLayout(context)
        dropdownListContainer.orientation = LinearLayout.VERTICAL
        dropdownListContainer.visibility = View.GONE
        dropdownListContainer.background = Ui.shape(context, Palette.TOGGLE_ROW, 16, Palette.CHOICE_BORDER, 1)
        dropdownListContainer.setPadding(context.dp(6), context.dp(6), context.dp(6), context.dp(6))

        for (place in PlaceLocations.all) {
            val row = buildLocationRow(place)
            locationRows.add(Pair(place, row.first))
            locationChecks.add(row.second)
            dropdownListContainer.addView(row.first, marginTop(4))
        }
        panel.addView(dropdownListContainer, marginTop(6))

        updateLocationDisplay()
        return panel
    }

    private fun buildLocationRow(place: PlaceLocation): Pair<LinearLayout, ImageView> {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(context.dp(14), context.dp(10), context.dp(14), context.dp(10))
        row.minimumHeight = context.dp(44)
        Ui.makeFocusable(row)

        val infoCol = LinearLayout(context)
        infoCol.orientation = LinearLayout.VERTICAL

        val name = Ui.text(context, 14f, Palette.TEXT)
        binder.bind(name) { place.displayName() }
        infoCol.addView(name, LinearLayout.LayoutParams(WRAP, WRAP))

        val coords = Ui.text(context, 11f, Palette.TEXT_MUTED)
        coords.text = "Lat: ${place.latitude}, Lon: ${place.longitude}"
        infoCol.addView(coords, LinearLayout.LayoutParams(WRAP, WRAP))

        row.addView(infoCol, LinearLayout.LayoutParams(0, WRAP, 1f))

        val check = Ui.icon(context, R.drawable.ic_check, Palette.TEXT)
        row.addView(check, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))

        row.setOnClickListener {
            prefs.selectedPlaceKey = place.id
            prefs.latitude = place.latitude
            prefs.longitude = place.longitude
            updateLocationDisplay()
            toggleDropdown(collapseOnly = true)
            dropdownButton.requestFocus()
            listener.onLocationChanged()
        }
        return Pair(row, check)
    }

    private fun toggleDropdown(collapseOnly: Boolean = false) {
        if (collapseOnly) {
            isDropdownExpanded = false
        } else {
            isDropdownExpanded = !isDropdownExpanded
        }
        dropdownListContainer.visibility = if (isDropdownExpanded) View.VISIBLE else View.GONE
        dropdownArrow.text = if (isDropdownExpanded) "▲" else "▼"
    }

    private fun updateLocationDisplay() {
        val currentPlace = PlaceLocations.findById(prefs.selectedPlaceKey)
        dropdownText.text = currentPlace.displayName()

        var index = 0
        while (index < locationRows.size) {
            val item = locationRows[index]
            val place = item.first
            val row = item.second
            val check = locationChecks[index]
            val chosen = place.id == prefs.selectedPlaceKey
            row.background = choiceBackground(chosen)
            check.visibility = if (chosen) View.VISIBLE else View.INVISIBLE
            index++
        }
    }

    // ------------------------------------------------------ tv settings panel

    private fun buildTvSettingsPanel(): View {
        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL

        val hint = Ui.text(context, 13f, Palette.TEXT_MUTED)
        binder.bind(hint, Keys.TV_SETTINGS_HINT)
        panel.addView(hint, LinearLayout.LayoutParams(MATCH, WRAP))

        val mainBtn = buildTvSettingButton(
            textKey = Keys.TV_SETTINGS_OPEN_ALL,
            iconRes = R.drawable.ic_settings,
            isPrimary = true,
        ) {
            launchSystemSettings(listOf(Settings.ACTION_SETTINGS))
        }
        panel.addView(mainBtn, marginTop(12))

        val wifiBtn = buildTvSettingButton(
            textKey = Keys.TV_SETTINGS_OPEN_WIFI,
            iconRes = R.drawable.ic_wifi,
        ) {
            launchSystemSettings(listOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS))
        }
        panel.addView(wifiBtn, marginTop(8))

        val displayBtn = buildTvSettingButton(
            textKey = Keys.TV_SETTINGS_OPEN_DISPLAY,
            iconRes = R.drawable.ic_settings,
        ) {
            launchSystemSettings(listOf(Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SETTINGS))
        }
        panel.addView(displayBtn, marginTop(8))

        val appsBtn = buildTvSettingButton(
            textKey = Keys.TV_SETTINGS_OPEN_APPS,
            iconRes = R.drawable.ic_settings,
        ) {
            launchSystemSettings(listOf(Settings.ACTION_APPLICATION_SETTINGS, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Settings.ACTION_SETTINGS))
        }
        panel.addView(appsBtn, marginTop(8))

        val deviceBtn = buildTvSettingButton(
            textKey = Keys.TV_SETTINGS_OPEN_DEVICE,
            iconRes = R.drawable.ic_settings,
        ) {
            launchSystemSettings(listOf(Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_DATE_SETTINGS, Settings.ACTION_SETTINGS))
        }
        panel.addView(deviceBtn, marginTop(8))

        return panel
    }

    private fun buildTvSettingButton(
        textKey: String,
        iconRes: Int,
        isPrimary: Boolean = false,
        onClick: () -> Unit,
    ): View {
        val button = LinearLayout(context)
        button.orientation = LinearLayout.HORIZONTAL
        button.gravity = Gravity.CENTER_VERTICAL
        button.setPadding(context.dp(18), context.dp(12), context.dp(18), context.dp(12))
        button.minimumHeight = context.dp(48)
        Ui.makeFocusable(button)

        val fill = if (isPrimary) Palette.CHOICE_SELECTED_FILL else Palette.TOGGLE_ROW
        val border = if (isPrimary) Palette.CHOICE_SELECTED_BORDER else Color.TRANSPARENT

        button.background = Ui.focusStates(
            Ui.shape(context, fill, 16, border, if (isPrimary) 1 else 0),
            Ui.shape(context, fill, 16, Palette.FOCUS_RING, 3),
        )

        button.addView(
            Ui.icon(context, iconRes, Palette.TEXT),
            LinearLayout.LayoutParams(context.dp(20), context.dp(20)),
        )

        val text = Ui.text(context, 15f, Palette.TEXT, medium = isPrimary)
        binder.bind(text, textKey)
        val textParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        textParams.leftMargin = context.dp(12)
        button.addView(text, textParams)

        button.setOnClickListener { onClick() }
        return button
    }

    private fun launchSystemSettings(actions: List<String>) {
        for (action in actions) {
            try {
                val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                dialog.dismiss()
                return
            } catch (_: Exception) {
                // Try next action
            }
        }
    }

    // -------------------------------------------------------------- helpers

    /** Border/fill used by language buttons and app lines (chosen = green tint). */
    private fun choiceBackground(chosen: Boolean) = Ui.focusStates(
        if (chosen) {
            Ui.shape(context, Palette.CHOICE_SELECTED_FILL, 16, Palette.CHOICE_SELECTED_BORDER, 1)
        } else {
            Ui.shape(context, Color.TRANSPARENT, 16, Palette.CHOICE_BORDER, 1)
        },
        Ui.shape(context, Palette.CHOICE_SELECTED_FILL, 16, Palette.FOCUS_RING, 3),
    )

    /** Shows the panel of the active tab and styles the tab buttons. */
    private fun updateTabs() {
        themePanel.visibility = if (currentTab == TAB_THEME) View.VISIBLE else View.GONE
        generalPanel.visibility = if (currentTab == TAB_GENERAL) View.VISIBLE else View.GONE
        appsPanel.visibility = if (currentTab == TAB_APPS) View.VISIBLE else View.GONE
        locationPanel.visibility = if (currentTab == TAB_LOCATION) View.VISIBLE else View.GONE
        tvSettingsPanel.visibility = if (currentTab == TAB_TV_SETTINGS) View.VISIBLE else View.GONE

        if (currentTab == TAB_APPS && !appsBuilt) {
            appsBuilt = true
            fillAppsPanel()
        }
        styleTab(tabTheme, currentTab == TAB_THEME)
        styleTab(tabGeneral, currentTab == TAB_GENERAL)
        styleTab(tabApps, currentTab == TAB_APPS)
        styleTab(tabLocation, currentTab == TAB_LOCATION)
        styleTab(tabTvSettings, currentTab == TAB_TV_SETTINGS)
    }

    private fun styleTab(tab: TextView, active: Boolean) {
        val normal = Ui.shape(context, if (active) Color.WHITE else Color.TRANSPARENT, 12)
        val focused = Ui.shape(context, if (active) Color.WHITE else Palette.FOCUS_FILL, 12, Palette.FOCUS_RING, 2)
        tab.background = Ui.focusStates(normal, focused)
        tab.setTextColor(if (active) Palette.TEXT else Palette.TAB_TEXT)
    }

    private fun ringCircle(fill: Int) = Ui.circle(fill).also { it.setStroke(context.dp(2), Palette.FOCUS_RING) }

    private fun marginTop(dp: Int): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(MATCH, WRAP)
        params.topMargin = context.dp(dp)
        return params
    }

    private companion object {
        const val TAB_THEME = 0
        const val TAB_GENERAL = 1
        const val TAB_APPS = 2
        const val TAB_LOCATION = 3
        const val TAB_TV_SETTINGS = 4
    }
}
