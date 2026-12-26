package com.ayan.keepup.debug

import android.app.Notification
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.NotificationColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.usecase.AlertTexts
import com.ayan.keepup.feature.alerts.AlertBanner
import com.ayan.keepup.feature.alerts.NotificationsSheet
import com.ayan.keepup.feature.alerts.SheetDialog

/**
 * Debug builds only (Tier 2 S3): the kudos news drawn from made-up people (Ana, Ben), for the
 * owner's stills. Nothing is posted or sent.
 *   adb shell am start -S -n com.ayan.keepup/.debug.KudosStillActivity --es show banner|sheet|notification [--ez light true] [--ez night true|false]
 * banner = the in-app banner on a page; sheet = the notifications sheet offered when sharing is
 * turned on, in the same SheetDialog window Settings opens it in (its own window sets the bar icons);
 * notification = Android's own templates with Stoic's texts, one and two names, collapsed and
 * expanded, built as the notification shade builds them: in the phone's dark or light mode
 * (--ez night picks one) and the phone's own theme, not Stoic's.
 */
class KudosStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow()
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "banner"
        if (show == "notification") {
            showNotifications()
            return
        }
        setContent {
            StoicTheme(uiScale = stillUiScale(), light = stillLight()) {
                Box(Modifier.fillMaxSize().stoicPage()) {
                    when (show) {
                        "sheet" -> SheetDialog(onDismiss = {}) { NotificationsSheet(onAllow = {}, onNotNow = {}, kudos = true) }
                        else -> AlertBanner(
                            SAMPLES[1],
                            onClick = {},
                            modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }

    /** As AlertsProbeActivity's still: each notification's collapsed and expanded view, built, never posted. */
    private fun showNotifications() {
        val phoneNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val night = if (intent.hasExtra("night")) intent.getBooleanExtra("night", phoneNight) else phoneNight
        // The shade's own context: the phone's dark or light mode and its default theme, so the template
        // picks its colours (the icon's circle, the glyph) as it does there.
        val config = Configuration(resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        }
        val shade = ContextThemeWrapper(createConfigurationContext(config), android.R.style.Theme_DeviceDefault_DayNight)
        val density = resources.displayMetrics.density
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (night) Color.rgb(0x10, 0x10, 0x10) else Color.rgb(0xE4, 0xE6, 0xE1))
            val pad = (16 * density).toInt()
            setPadding(pad, pad * 3, pad, pad)
        }
        SAMPLES.forEach { alert ->
            // The same look SystemAlertNotifier gives it (its channel only matters once posted).
            val builder = Notification.Builder(shade, "kudos")
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(NotificationColors.Accent.toArgb())
                .setContentTitle(AlertTexts.title(alert))
                .setContentText(AlertTexts.body(alert))
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
            listOfNotNull(builder.createContentView(), builder.createBigContentView()).forEach { views ->
                val card = FrameLayout(this).apply {
                    setBackgroundColor(if (night) Color.rgb(0x26, 0x26, 0x26) else Color.WHITE)
                    addView(views.apply(shade, this))
                }
                page.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (8 * density).toInt() })
            }
        }
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private companion object {
        val SAMPLES = listOf(
            GroupAlert(AlertKind.KUDOS, "c1", "Evening Physics", listOf("Ana")),
            GroupAlert(AlertKind.KUDOS, "c1", "Evening Physics", listOf("Ben", "Ana")),
        )
    }
}
