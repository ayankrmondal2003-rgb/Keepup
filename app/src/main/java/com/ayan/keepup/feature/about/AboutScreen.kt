package com.ayan.keepup.feature.about

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.BuildConfig
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AmbientSound

/**
 * About Stoic (from Settings; decision 10, no Figma frame): version, what stays on the phone with
 * links to the hosted privacy policy and the contact address (Part B step 9), the credits of
 * the background sounds (Phase 3 A2) and of the fonts (Momentum M1). Links open in the browser / email app; with none installed
 * nothing happens.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val uri = LocalUriHandler.current
    AboutContent(onBack, onOpenLink = { runCatching { uri.openUri(it) } })
}

@Composable
private fun AboutContent(onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    StoicPushedPage("About", onBack) {
        SectionCard(spacing = 12.dp) {
            StoicLogo()
            Text(
                "Focus sessions, recorded on camera. Only the time the camera saw counts.",
                style = StoicType.BodySmall, color = StoicColors.Muted,
            )
            Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = StoicType.LabelMedium, color = StoicColors.Accent)
        }

        SectionCard(spacing = 0.dp) {
            Text("Your privacy", style = StoicType.RowTitle, color = StoicColors.Ink)
            Text(
                // B12: worded to match the privacy policy now that crash reports exist.
                "Your recordings, time-lapses and stats stay on this phone, and you don't need an account. " +
                    "A video or photo only leaves Stoic when you save or share it. If Stoic crashes, it sends a crash report " +
                    "with technical details only. You can turn that off in Settings.",
                style = StoicType.BodySmall, color = StoicColors.Muted,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            LinkRow("Privacy policy", "Read the full policy on the web", "Open the privacy policy") {
                onOpenLink(PRIVACY_POLICY_URL)
            }
            StoicDivider()
            LinkRow("Contact", CONTACT_EMAIL, "Write an email") { onOpenLink("mailto:$CONTACT_EMAIL") }
        }

        SectionCard(spacing = 0.dp) {
            Text("Sound credits", style = StoicType.RowTitle, color = StoicColors.Ink)
            val credits = AmbientSound.entries.mapNotNull { sound -> sound.credit?.let { sound.label to it } }
            credits.forEachIndexed { i, (label, credit) ->
                if (i > 0) StoicDivider()
                LinkRow(label, "“${credit.title}” by ${credit.author} · ${credit.licence}", "Open the sound's page") {
                    onOpenLink(credit.url)
                }
            }
        }

        SectionCard(spacing = 0.dp) {
            Text("Font credits", style = StoicType.RowTitle, color = StoicColors.Ink)
            FontCredits.forEachIndexed { i, font ->
                if (i > 0) StoicDivider()
                LinkRow(font.name, "By ${font.author} · SIL Open Font License 1.1", "Open the font's page") {
                    onOpenLink(font.url)
                }
            }
        }
    }
}

/** A font Stoic ships, for the credits (licence texts in the repository's licenses/fonts). */
private data class FontCredit(val name: String, val author: String, val url: String)

/** Figtree for the app's own text, Inter for the logo and what people save or share. */
private val FontCredits = listOf(
    FontCredit("Figtree", "Erik Kennedy", "https://fonts.google.com/specimen/Figtree"),
    FontCredit("Inter", "Rasmus Andersson", "https://fonts.google.com/specimen/Inter"),
)

/** A tappable row with a title and a detail line ("Rain" / "“Soft Rain Loop” by _lynks · CC0"). */
@Composable
private fun LinkRow(title: String, detail: String, onClickLabel: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = StoicSpacing.MinTouchTarget)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
            Text(detail, style = StoicType.Label, color = StoicColors.Muted)
        }
        Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Muted)
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun AboutPreview() = StoicTheme { AboutContent({}, {}) }
