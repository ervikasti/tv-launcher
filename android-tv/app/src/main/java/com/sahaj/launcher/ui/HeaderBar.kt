package com.sahaj.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.sahaj.launcher.R
import com.sahaj.launcher.config.LauncherTheme
import com.sahaj.launcher.i18n.Keys
import com.sahaj.launcher.i18n.TextBinder
import com.sahaj.launcher.i18n.Translator
import com.sahaj.launcher.util.TimeText

/**
 * The top strip of the home screen:
 *   [ internet status ]      [ time + date ]      [ settings ]
 */
class HeaderBar(
    private val context: Context,
    private val binder: TextBinder,
    onNetworkClick: () -> Unit,
    onSettingsClick: () -> Unit,
    private val onMoveDown: () -> Unit,
    private val onFocusChanged: () -> Unit = {},
) {
    /** The whole top strip - add this to the screen. */
    val view = FrameLayout(context)

    /** Buttons are public so the screen can move the remote's focus to them. */
    val networkButton: View
    val settingsButton: View

    private var online = true
    private val statusDot = Ui.circle(Palette.ONLINE_DOT)

    private lateinit var iconCircle: FrameLayout
    private lateinit var wifiIconView: ImageView
    private lateinit var netTitleView: TextView
    private lateinit var netSubView: TextView
    private lateinit var timeView: TextView
    private lateinit var periodView: TextView
    private lateinit var dateView: TextView
    private lateinit var settingsIconView: ImageView
    private lateinit var settingsLabelView: TextView

    init {
        view.clipChildren = false
        view.setPadding(context.dp(48), context.dp(24), context.dp(48), 0)

        networkButton = buildNetworkButton(onNetworkClick)
        settingsButton = buildSettingsButton(onSettingsClick)

        view.addView(networkButton, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.START or Gravity.TOP))
        view.addView(buildClock(), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL or Gravity.TOP))
        view.addView(settingsButton, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.END or Gravity.TOP))
    }

    /** Colours the top strip with the chosen theme. */
    fun applyTheme(theme: LauncherTheme) {
        val textMain = theme.textColor
        val textSoft = theme.textSoft
        val isDark = theme.isDark

        netTitleView.setTextColor(textMain)
        netSubView.setTextColor(textSoft)
        timeView.setTextColor(textMain)
        periodView.setTextColor(theme.clockPeriod)
        dateView.setTextColor(textSoft)
        settingsLabelView.setTextColor(textMain)
        settingsIconView.setColorFilter(textMain)

        val iconGreen = if (isDark) Color.parseColor("#81c784") else Palette.ICON_GREEN
        val iconCircleBg = if (isDark) Color.parseColor("#2a3429") else Palette.ICON_CIRCLE
        wifiIconView.setColorFilter(iconGreen)
        iconCircle.background = Ui.circle(iconCircleBg)

        val focusFill = if (isDark) Color.parseColor("#2a2a2a") else Palette.FOCUS_FILL
        val focusRing = if (isDark) Color.parseColor("#81c784") else Palette.FOCUS_RING
        val outline = if (isDark) Color.parseColor("#444444") else Palette.OUTLINE

        networkButton.background = Ui.focusStates(
            Ui.shape(context, Color.TRANSPARENT, 16),
            Ui.shape(context, focusFill, 16, focusRing, 2),
        )
        settingsButton.background = Ui.focusStates(
            Ui.shape(context, Color.TRANSPARENT, 24, outline, 1),
            Ui.shape(context, focusFill, 24, focusRing, 2),
        )
    }

    /** Tell the bar whether the internet is available (changes text + dot colour). */
    fun setOnline(isOnline: Boolean) {
        online = isOnline
        statusDot.setColor(if (isOnline) Palette.ONLINE_DOT else Palette.OFFLINE_DOT)
    }

    // ------------------------------------------------------------------ left

    private fun buildNetworkButton(onClick: () -> Unit): View {
        val button = LinearLayout(context)
        button.orientation = LinearLayout.HORIZONTAL
        button.gravity = Gravity.CENTER_VERTICAL
        button.setPadding(context.dp(8), context.dp(6), context.dp(16), context.dp(6))
        Ui.makeFocusable(button)
        button.background = Ui.focusStates(
            Ui.shape(context, Color.TRANSPARENT, 16),
            Ui.shape(context, Palette.FOCUS_FILL, 16, Palette.FOCUS_RING, 2),
        )
        button.setOnClickListener { onClick() }
        button.setOnFocusChangeListener { _, _ -> onFocusChanged() }
        moveDownOnDpadDown(button)

        // Round wifi icon
        iconCircle = FrameLayout(context)
        iconCircle.background = Ui.circle(Palette.ICON_CIRCLE)
        wifiIconView = Ui.icon(context, R.drawable.ic_wifi, Palette.ICON_GREEN)
        iconCircle.addView(
            wifiIconView,
            FrameLayout.LayoutParams(context.dp(22), context.dp(22), Gravity.CENTER),
        )
        button.addView(iconCircle, LinearLayout.LayoutParams(context.dp(36), context.dp(36)))

        // Two lines of text: "Internet connected" + dot "All looking good"
        val texts = LinearLayout(context)
        texts.orientation = LinearLayout.VERTICAL
        netTitleView = Ui.text(context, 14f, Palette.TEXT, medium = true)
        binder.bind(netTitleView) { Translator.t(if (online) Keys.NET_CONNECTED else Keys.NET_OFFLINE) }
        texts.addView(netTitleView, LinearLayout.LayoutParams(WRAP, WRAP))

        val subRow = LinearLayout(context)
        subRow.orientation = LinearLayout.HORIZONTAL
        subRow.gravity = Gravity.CENTER_VERTICAL
        val dot = View(context)
        dot.background = statusDot
        subRow.addView(dot, LinearLayout.LayoutParams(context.dp(6), context.dp(6)))
        netSubView = Ui.text(context, 11f, Palette.TEXT_SOFT)
        binder.bind(netSubView) { Translator.t(if (online) Keys.NET_OK else Keys.NET_OFFLINE_HINT) }
        val subParams = LinearLayout.LayoutParams(WRAP, WRAP)
        subParams.leftMargin = context.dp(6)
        subRow.addView(netSubView, subParams)
        val subRowParams = LinearLayout.LayoutParams(WRAP, WRAP)
        subRowParams.topMargin = context.dp(2)
        texts.addView(subRow, subRowParams)

        val textsParams = LinearLayout.LayoutParams(WRAP, WRAP)
        textsParams.leftMargin = context.dp(10)
        button.addView(texts, textsParams)
        return button
    }

    // ---------------------------------------------------------------- centre

    private fun buildClock(): View {
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL

        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_HORIZONTAL

        timeView = Ui.text(context, 52f, Palette.TEXT)
        timeView.typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        timeView.includeFontPadding = false
        binder.bind(timeView) { TimeText.clock() }
        row.addView(timeView, LinearLayout.LayoutParams(WRAP, WRAP))

        periodView = Ui.text(context, 16f, Palette.CLOCK_PERIOD)
        binder.bind(periodView) { TimeText.period() }
        val periodParams = LinearLayout.LayoutParams(WRAP, WRAP)
        periodParams.leftMargin = context.dp(8)
        row.addView(periodView, periodParams)
        box.addView(row, LinearLayout.LayoutParams(WRAP, WRAP))

        dateView = Ui.text(context, 14f, Palette.TEXT_SOFT)
        binder.bind(dateView) { TimeText.date() }
        val dateParams = LinearLayout.LayoutParams(WRAP, WRAP)
        dateParams.topMargin = context.dp(4)
        box.addView(dateView, dateParams)
        return box
    }

    // ----------------------------------------------------------------- right

    private fun buildSettingsButton(onClick: () -> Unit): View {
        val button = LinearLayout(context)
        button.orientation = LinearLayout.HORIZONTAL
        button.gravity = Gravity.CENTER_VERTICAL
        button.setPadding(context.dp(16), 0, context.dp(20), 0)
        button.minimumHeight = context.dp(44)
        Ui.makeFocusable(button)
        button.background = Ui.focusStates(
            Ui.shape(context, Color.TRANSPARENT, 24, Palette.OUTLINE, 1),
            Ui.shape(context, Palette.FOCUS_FILL, 24, Palette.FOCUS_RING, 2),
        )
        button.setOnClickListener { onClick() }
        button.setOnFocusChangeListener { _, _ -> onFocusChanged() }
        moveDownOnDpadDown(button)

        settingsIconView = Ui.icon(context, R.drawable.ic_settings, Palette.TEXT)
        button.addView(
            settingsIconView,
            LinearLayout.LayoutParams(context.dp(20), context.dp(20)),
        )
        settingsLabelView = Ui.text(context, 14f, Palette.TEXT, medium = true)
        binder.bind(settingsLabelView, Keys.SETTINGS)
        val labelParams = LinearLayout.LayoutParams(WRAP, WRAP)
        labelParams.leftMargin = context.dp(8)
        button.addView(settingsLabelView, labelParams)
        return button
    }

    /** Pressing DOWN on a top button sends the remote's focus back to the app tiles. */
    private fun moveDownOnDpadDown(button: View) {
        button.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                onMoveDown()
                true
            } else {
                false
            }
        }
    }
}
