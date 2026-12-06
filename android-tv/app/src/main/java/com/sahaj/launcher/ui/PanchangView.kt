package com.sahaj.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.sahaj.launcher.config.LauncherTheme
import com.sahaj.launcher.data.PanchangRepository
import com.sahaj.launcher.i18n.Keys
import com.sahaj.launcher.i18n.TextBinder
import com.sahaj.launcher.util.PanchangData
import com.sahaj.launcher.util.PanchangUtil

/**
 * Horizontal banner component displaying Hindu Panchang details:
 * Tithi | Sunrise/Sunset | Vara | Nakshatra | Abhijit Muhurat | Rahu Kaal
 */
class PanchangView(
    private val context: Context,
    private val binder: TextBinder,
) {
    val view = LinearLayout(context)

    private val tithiTitleView = Ui.text(context, 18f, Palette.PANCHANG_GREEN_TITLE, medium = true)
    private val tithiSubView = Ui.text(context, 12f, Palette.TEXT_SOFT)

    private val sunriseLabelView = Ui.text(context, 12f, Palette.TEXT_SOFT)
    private val sunriseValueView = Ui.text(context, 14f, Palette.TEXT, medium = true)
    private val sunsetLabelView = Ui.text(context, 12f, Palette.TEXT_SOFT)
    private val sunsetValueView = Ui.text(context, 14f, Palette.TEXT, medium = true)

    private val varaLabelView = Ui.text(context, 12f, Palette.TEXT_SOFT)
    private val varaValueView = Ui.text(context, 15f, Palette.TEXT, medium = true)

    private val nakshatraLabelView = Ui.text(context, 12f, Palette.TEXT_SOFT)
    private val nakshatraValueView = Ui.text(context, 15f, Palette.TEXT, medium = true)
    private val nakshatraSubView = Ui.text(context, 12f, Palette.TEXT_SOFT)

    private val abhijitTitleView = Ui.text(context, 13f, Palette.PANCHANG_ABHIJIT_TEXT, medium = true)
    private val abhijitTimeView = Ui.text(context, 12f, Palette.PANCHANG_ABHIJIT_TEXT)
    private val abhijitCard = LinearLayout(context)

    private val rahuTitleView = Ui.text(context, 13f, Palette.PANCHANG_RAHU_TEXT, medium = true)
    private val rahuTimeView = Ui.text(context, 12f, Palette.PANCHANG_RAHU_TEXT)
    private val rahuCard = LinearLayout(context)

    private val divider1 = View(context)
    private val divider2 = View(context)
    private val divider3 = View(context)

    init {
        view.orientation = LinearLayout.HORIZONTAL
        view.gravity = Gravity.CENTER_VERTICAL
        view.setPadding(context.dp(20), context.dp(12), context.dp(20), context.dp(12))
        view.background = Ui.shape(context, Color.parseColor("#faf8f2"), 16, Palette.OUTLINE, 1)

        buildLayout()
        bindStaticLabels()
        refresh()
    }

    private fun buildLayout() {
        // Section 1: Tithi
        val tithiBox = LinearLayout(context)
        tithiBox.orientation = LinearLayout.VERTICAL
        tithiBox.addView(tithiTitleView, LinearLayout.LayoutParams(WRAP, WRAP))
        val tithiSubParams = LinearLayout.LayoutParams(WRAP, WRAP)
        tithiSubParams.topMargin = context.dp(2)
        tithiBox.addView(tithiSubView, tithiSubParams)
        view.addView(tithiBox, LinearLayout.LayoutParams(WRAP, WRAP))

        // Divider 1
        view.addView(divider1, createDividerParams())

        // Section 2: Sunrise & Sunset
        val sunBox = LinearLayout(context)
        sunBox.orientation = LinearLayout.HORIZONTAL
        sunBox.gravity = Gravity.CENTER_VERTICAL

        val sunriseCol = LinearLayout(context)
        sunriseCol.orientation = LinearLayout.VERTICAL
        sunriseCol.addView(sunriseLabelView, LinearLayout.LayoutParams(WRAP, WRAP))
        sunriseCol.addView(sunriseValueView, LinearLayout.LayoutParams(WRAP, WRAP))
        sunBox.addView(sunriseCol, LinearLayout.LayoutParams(WRAP, WRAP))

        val sunsetCol = LinearLayout(context)
        sunsetCol.orientation = LinearLayout.VERTICAL
        val sunsetParams = LinearLayout.LayoutParams(WRAP, WRAP)
        sunsetParams.leftMargin = context.dp(16)
        sunsetCol.addView(sunsetLabelView, LinearLayout.LayoutParams(WRAP, WRAP))
        sunsetCol.addView(sunsetValueView, LinearLayout.LayoutParams(WRAP, WRAP))
        sunBox.addView(sunsetCol, sunsetParams)

        view.addView(sunBox, LinearLayout.LayoutParams(WRAP, WRAP))

        // Divider 2
        view.addView(divider2, createDividerParams())

        // Section 3: Vara
        val varaBox = LinearLayout(context)
        varaBox.orientation = LinearLayout.VERTICAL
        varaBox.addView(varaLabelView, LinearLayout.LayoutParams(WRAP, WRAP))
        varaBox.addView(varaValueView, LinearLayout.LayoutParams(WRAP, WRAP))
        view.addView(varaBox, LinearLayout.LayoutParams(WRAP, WRAP))

        // Divider 3
        view.addView(divider3, createDividerParams())

        // Section 4: Nakshatra
        val nakshatraBox = LinearLayout(context)
        nakshatraBox.orientation = LinearLayout.VERTICAL
        nakshatraBox.addView(nakshatraLabelView, LinearLayout.LayoutParams(WRAP, WRAP))
        nakshatraBox.addView(nakshatraValueView, LinearLayout.LayoutParams(WRAP, WRAP))
        val nakshatraSubParams = LinearLayout.LayoutParams(WRAP, WRAP)
        nakshatraSubParams.topMargin = context.dp(1)
        nakshatraBox.addView(nakshatraSubView, nakshatraSubParams)
        view.addView(nakshatraBox, LinearLayout.LayoutParams(WRAP, WRAP))

        // Flexible spacer to push pill cards to the right
        val spacer = View(context)
        val spacerParams = LinearLayout.LayoutParams(0, 1, 1f)
        view.addView(spacer, spacerParams)

        // Section 5: Abhijit Muhurat (Green Pill Card)
        abhijitCard.orientation = LinearLayout.VERTICAL
        abhijitCard.setPadding(context.dp(12), context.dp(8), context.dp(12), context.dp(8))
        abhijitCard.background = Ui.shape(context, Palette.PANCHANG_ABHIJIT_BG, 12)
        abhijitCard.addView(abhijitTitleView, LinearLayout.LayoutParams(WRAP, WRAP))
        val abhijitTimeParams = LinearLayout.LayoutParams(WRAP, WRAP)
        abhijitTimeParams.topMargin = context.dp(2)
        abhijitCard.addView(abhijitTimeView, abhijitTimeParams)
        val abhijitParams = LinearLayout.LayoutParams(WRAP, WRAP)
        abhijitParams.leftMargin = context.dp(12)
        view.addView(abhijitCard, abhijitParams)

        // Section 6: Rahu Kaal (Beige Pill Card)
        rahuCard.orientation = LinearLayout.VERTICAL
        rahuCard.setPadding(context.dp(12), context.dp(8), context.dp(12), context.dp(8))
        rahuCard.background = Ui.shape(context, Palette.PANCHANG_RAHU_BG, 12)
        rahuCard.addView(rahuTitleView, LinearLayout.LayoutParams(WRAP, WRAP))
        val rahuTimeParams = LinearLayout.LayoutParams(WRAP, WRAP)
        rahuTimeParams.topMargin = context.dp(2)
        rahuCard.addView(rahuTimeView, rahuTimeParams)
        val rahuParams = LinearLayout.LayoutParams(WRAP, WRAP)
        rahuParams.leftMargin = context.dp(10)
        view.addView(rahuCard, rahuParams)
    }

    private fun createDividerParams(): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(context.dp(1), context.dp(32))
        params.leftMargin = context.dp(16)
        params.rightMargin = context.dp(16)
        return params
    }

    private fun bindStaticLabels() {
        binder.bind(sunriseLabelView, Keys.PANCHANG_SUNRISE)
        binder.bind(sunsetLabelView, Keys.PANCHANG_SUNSET)
        binder.bind(varaLabelView, Keys.PANCHANG_VARA)
        binder.bind(nakshatraLabelView, Keys.PANCHANG_NAKSHATRA)
    }

    fun refresh(apiUrl: String? = null) {
        updateDisplay(PanchangRepository.getPanchangOrFallback())
        PanchangRepository.fetchPanchang(context, apiUrl) { newData ->
            updateDisplay(newData)
        }
    }

    private fun updateDisplay(data: PanchangData) {
        tithiTitleView.text = data.tithiName
        tithiSubView.text = data.tithiSub

        sunriseValueView.text = data.sunrise
        sunsetValueView.text = data.sunset

        varaValueView.text = data.vara

        nakshatraValueView.text = data.nakshatraName
        nakshatraSubView.text = data.nakshatraSub

        abhijitTitleView.text = data.abhijitTitle
        abhijitTimeView.text = data.abhijitTime

        rahuTitleView.text = data.rahuKaalTitle
        rahuTimeView.text = data.rahuKaalTime
    }

    fun applyTheme(theme: LauncherTheme) {
        val isDark = theme.isDark

        val surfaceColor = theme.surface
        val outlineColor = if (isDark) Color.parseColor("#333333") else Palette.OUTLINE
        val dividerColor = if (isDark) Color.parseColor("#444444") else Palette.PANCHANG_DIVIDER

        view.background = Ui.shape(context, surfaceColor, 16, outlineColor, 1)

        divider1.setBackgroundColor(dividerColor)
        divider2.setBackgroundColor(dividerColor)
        divider3.setBackgroundColor(dividerColor)

        val mainTextColor = theme.textColor
        val softTextColor = theme.textSoft
        val greenTitleColor = if (isDark) Color.parseColor("#81c784") else Palette.PANCHANG_GREEN_TITLE

        tithiTitleView.setTextColor(greenTitleColor)
        tithiSubView.setTextColor(softTextColor)

        sunriseLabelView.setTextColor(softTextColor)
        sunriseValueView.setTextColor(mainTextColor)

        sunsetLabelView.setTextColor(softTextColor)
        sunsetValueView.setTextColor(mainTextColor)

        varaLabelView.setTextColor(softTextColor)
        varaValueView.setTextColor(mainTextColor)

        nakshatraLabelView.setTextColor(softTextColor)
        nakshatraValueView.setTextColor(mainTextColor)
        nakshatraSubView.setTextColor(softTextColor)

        val abhijitBg = if (isDark) Color.parseColor("#1f2d1e") else Palette.PANCHANG_ABHIJIT_BG
        val abhijitText = if (isDark) Color.parseColor("#a5d6a7") else Palette.PANCHANG_ABHIJIT_TEXT
        abhijitCard.background = Ui.shape(context, abhijitBg, 12)
        abhijitTitleView.setTextColor(abhijitText)
        abhijitTimeView.setTextColor(if (isDark) Color.parseColor("#c8e6c9") else Palette.PANCHANG_ABHIJIT_TEXT)

        val rahuBg = if (isDark) Color.parseColor("#2d2821") else Palette.PANCHANG_RAHU_BG
        val rahuText = if (isDark) Color.parseColor("#d7ccc8") else Palette.PANCHANG_RAHU_TEXT
        rahuCard.background = Ui.shape(context, rahuBg, 12)
        rahuTitleView.setTextColor(rahuText)
        rahuTimeView.setTextColor(if (isDark) Color.parseColor("#e0e0e0") else Palette.PANCHANG_RAHU_TEXT)
    }
}
