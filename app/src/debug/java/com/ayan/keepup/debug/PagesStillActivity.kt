package com.ayan.keepup.debug

import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.StoicConfirmDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicDatePickerDialog
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.component.stoic.rememberTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.timePickerTheme
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Appearance
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.StorageUsage
import com.ayan.keepup.domain.model.SyncPhase
import com.ayan.keepup.domain.model.SyncStatus
import com.ayan.keepup.domain.usecase.Badge
import com.ayan.keepup.domain.usecase.Milestone
import com.ayan.keepup.domain.usecase.RecordKind
import com.ayan.keepup.domain.usecase.RecordRow
import com.ayan.keepup.domain.usecase.Trophies
import com.ayan.keepup.feature.about.AboutContent
import com.ayan.keepup.feature.goals.GoalContent
import com.ayan.keepup.feature.goals.GoalForm
import com.ayan.keepup.feature.goals.GoalUi
import com.ayan.keepup.feature.journey.JourneyContent
import com.ayan.keepup.feature.journey.JourneyUi
import com.ayan.keepup.feature.profile.FreezeOfferUi
import com.ayan.keepup.feature.profile.JourneyBoxUi
import com.ayan.keepup.feature.profile.ProfileActions
import com.ayan.keepup.feature.profile.ProfileContent
import com.ayan.keepup.feature.profile.ProfileGroupsUi
import com.ayan.keepup.feature.profile.ProfilePeopleUi
import com.ayan.keepup.feature.profile.ProfileUi
import com.ayan.keepup.feature.profile.RecapBoxUi
import com.ayan.keepup.feature.ranks.GoalDialog
import com.ayan.keepup.feature.recap.RecapEntryUi
import com.ayan.keepup.feature.recap.RecapsContent
import com.ayan.keepup.feature.recap.RecapsUi
import com.ayan.keepup.feature.settings.OpenWarning
import com.ayan.keepup.feature.settings.PrivacyActions
import com.ayan.keepup.feature.settings.ShareOpenDialog
import com.ayan.keepup.feature.settings.SettingsContent
import com.ayan.keepup.feature.settings.SettingsUiState
import com.ayan.keepup.feature.studio.ClipState
import com.ayan.keepup.feature.studio.StudioClip
import com.ayan.keepup.feature.trophies.TrophiesContent
import java.time.LocalDate

/**
 * Debug builds only (Momentum M6): Profile, Settings, the pushed pages and the dialogs drawn from
 * made-up data, for stills of the states the drawings don't show. The sample person (Kim) and the
 * numbers exist only on this screen, never in the app.
 *   adb shell am start -S -n com.ayan.keepup/.debug.PagesStillActivity --es show <state>
 * States: profile, profileempty, profilefreeze, profileover, settings, settingsout, about, goal,
 * goaledit, journey, journeynew, trophies, recaps, name, confirm, date, groupgoal, timepicker.
 */
class PagesStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow()
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "profile"
        setContent {
            StoicTheme(uiScale = stillUiScale(), light = stillLight()) {
                when (show) {
                    "profile" -> Tab {
                        // --ez people true adds Tier 2 S1's followers row.
                        val people = if (intent.getBooleanExtra("people", false)) ProfilePeopleUi("3 followers · 2 following", requests = 2) else null
                        ProfileContent(sampleProfile(), ProfileGroupsUi("Desk Crew · 4 members", "Shown in your study groups"), ProfileActions(), people)
                    }
                    "profileempty" -> Tab { ProfileContent(emptyProfile(), ProfileGroupsUi("Sign in to join one", "Only on this phone"), ProfileActions()) }
                    "profilefreeze" -> Tab {
                        ProfileContent(
                            sampleProfile().copy(
                                streakTitle = "No streak yet",
                                streakSubtitle = "Focus for a minute today to start one",
                                streakDays = 0,
                                freezeOffer = FreezeOfferUi(LocalDate.now().minusDays(1), "Save your 5-day streak", "You missed yesterday. Use December's streak freeze to keep it going."),
                            ),
                            ProfileGroupsUi("Make one or join with an invite code", "Only on this phone"),
                            ProfileActions(),
                        )
                    }
                    "profileover" -> Tab {
                        ProfileContent(
                            sampleProfile().copy(journey = JourneyBoxUi(null, "Spring exams", "The exam date has passed"), recapBox = RecapBoxUi("Dec", "December so far", "As story cards to share")),
                            ProfileGroupsUi("Desk Crew and 1 more group", "Shown in your study groups"),
                            ProfileActions(),
                        )
                    }
                    "settings" -> {
                        // --es appearance DARK|LIGHT|PHONE picks the Appearance pill (a tap moves it too).
                        var appearance by remember {
                            mutableStateOf(Appearance.entries.firstOrNull { it.name == intent.getStringExtra("appearance") } ?: Appearance.DEFAULT)
                        }
                        // Tier 2 S2: --es share off|on shows the sharing switch (with S1's rows), --ez approve false
                        // turns approval off, --es dialog on|off opens "Anyone can see your sessions".
                        val shareExtra = intent.getStringExtra("share")
                        var approve by remember { mutableStateOf(intent.getBooleanExtra("approve", true)) }
                        var share by remember { mutableStateOf(shareExtra == "on") }
                        val people = intent.getBooleanExtra("people", false) || shareExtra != null
                        SettingsContent(
                            signedIn().copy(
                                appearance = appearance,
                                approveFollowers = if (people) approve else null,
                                shareSessions = if (shareExtra != null) share else null,
                            ),
                            {}, {}, {}, {}, {}, {}, {}, {}, {},
                            onPickAppearance = { appearance = it },
                            privacy = PrivacyActions(onApproveFollowers = { approve = it }, onShareSessions = { share = it }),
                        )
                        when (intent.getStringExtra("dialog")) {
                            "on" -> ShareOpenDialog(OpenWarning.SHARING_ON, {}, {})
                            "off" -> ShareOpenDialog(OpenWarning.APPROVAL_OFF, {}, {})
                        }
                    }
                    "settingsout" -> SettingsContent(
                        SettingsUiState(keep = KeepFullRecordings.THREE_DAYS, usage = USAGE, notificationAccess = NotificationAccess.NOT_ASKED, crashReportsAvailable = false),
                        {}, {}, {}, {}, {}, {}, {}, {}, {},
                    )
                    "about" -> AboutContent({}, {})
                    "goal" -> StoicPushedPage("New goal", {}) { GoalContent(goalUi(editing = false), {}, {}, {}, {}, {}) }
                    "goaledit" -> StoicPushedPage("Your goal", {}) {
                        GoalContent(goalUi(editing = true).copy(form = GoalForm(GoalPeriod.MONTH, "Reading", 40), daysInPeriod = 31, soFarSeconds = 41 * 3600L), {}, {}, {}, {}, {})
                    }
                    "journey" -> StoicPushedPage("Your journey", {}) {
                        val today = LocalDate.now()
                        JourneyContent(JourneyUi(true, "Physics finals", today.minusDays(46), today.plusDays(36), today), false, {}, {}, {}, {}, {})
                    }
                    "journeynew" -> StoicPushedPage("Your journey", {}) {
                        val today = LocalDate.now()
                        JourneyContent(JourneyUi(false, "", today, null, today), false, {}, {}, {}, {}, {})
                    }
                    "trophies" -> StoicPushedPage("Trophy case", {}) { TrophiesContent(sampleTrophies(), {}) }
                    "recaps" -> RecapsContent(sampleRecaps(), {}, { _, _, _ -> })
                    "name" -> Backdrop {
                        StoicTextInputDialog("Your name", "Name", "e.g. Kim", "Save", 30, {}, {}, initial = "Kim", allowBlank = true)
                    }
                    "confirm" -> Backdrop {
                        StoicConfirmDialog(
                            "Delete your account?",
                            "Stoic leaves your 2 study groups, deletes your synced sessions and your account. Your videos and sessions stay on this phone.",
                            "Delete account", "Keep it", {}, {},
                        )
                    }
                    "date" -> Backdrop {
                        val today = LocalDate.now()
                        StoicDatePickerDialog("Exam or deadline", today.plusDays(36), today..today.plusYears(5), today, {}, {})
                    }
                    "groupgoal" -> Backdrop { GoalDialog(Group("g1", "Desk Crew", "K7P2QM", 4, weeklyGoalHours = 40), {}, {}) }
                    "timepicker" -> Backdrop {
                        LaunchedEffect(Unit) {
                            TimePickerDialog(this@PagesStillActivity, timePickerTheme(stillLight()), { _, _, _ -> }, 22, 0, false).show()
                        }
                    }
                }
            }
        }
    }

    /** A tab page with the floating bar (Profile = the fifth tab). */
    @Composable
    private fun Tab(content: @Composable () -> Unit) {
        val space = rememberTabBarSpace()
        Box(Modifier.fillMaxSize().stoicPage()) {
            CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) { content() }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(space.fadeHeight)
                    .background(Brush.verticalGradient(*StoicSurfaces.NavFade.toTypedArray())),
            )
            StoicNavBar(StoicTabs, 4, {}, Modifier.align(Alignment.BottomCenter), bottom = space.bottom)
        }
    }

    /** A dialog over the Settings page, as it opens in the app. */
    @Composable
    private fun Backdrop(dialog: @Composable () -> Unit) {
        SettingsContent(signedIn(), {}, {}, {}, {}, {}, {}, {}, {}, {})
        dialog()
    }

    private fun signedIn() = SettingsUiState(
        keep = KeepFullRecordings.THREE_DAYS,
        usage = USAGE,
        account = Account("me", "Kim", "kim@example.com"),
        sync = SyncStatus(SyncPhase.UP_TO_DATE, synced = 42),
        groups = Live.Ready(listOf(Group("g1", "Desk Crew", "K7P2QM", 4), Group("g2", "Lab Partners", "M3D7RT", 2))),
        crashReportsAvailable = false,
    )

    private fun sampleProfile() = ProfileUi(
        name = "Kim",
        nameIsSet = true,
        metrics = listOf("84h 10m" to "Focused", "57" to "Sessions", "31" to "Active days"),
        streakTitle = "5-day streak",
        streakSubtitle = "2 focus days from a full week",
        streakDays = 5,
        recent = listOf(
            StudioClip(1, "Evening Reading", "Dec 24 · Reading", "1h 40m", null, ClipState.Ready("25s clip")),
            StudioClip(2, "Morning Study", "Dec 24 · Study", "2h 05m", null, ClipState.Ready("30s clip")),
            StudioClip(3, "Night Deep Work", "Dec 23 · Deep work", "55m", null, ClipState.Ready("15s clip")),
        ),
        journey = JourneyBoxUi(47, "Physics finals", "36 days to go"),
        trophies = sampleTrophies(),
        recapBox = RecapBoxUi("2026", "Year in Focus", "Your recap is ready"),
        weeklyTitle = "3-week streak",
        weeklySubtitle = "Done for this week · rest days won't break it",
        weeklyPill = "3 / 3",
        weeklyDone = 3,
        weeklyTarget = 3,
        freezeStatus = "1 streak freeze left in December" to "It can save a missed day",
    )

    private fun emptyProfile() = ProfileUi(
        name = "Your profile",
        nameIsSet = false,
        metrics = listOf("0m" to "Focused", "0" to "Sessions", "0" to "Active days"),
        streakTitle = "No streak yet",
        streakSubtitle = "Focus for a minute today to start one",
        streakDays = 0,
        recent = emptyList(),
        trophies = Trophies(sampleTrophies().badges.map { it.copy(earnedAtMillis = null, sessionId = null, note = "Record a minute") }, sampleTrophies().records.map { it.copy(value = null, detail = "Not set yet") }),
        weeklySubtitle = "3 more focus days this week to start one",
        freezeStatus = "1 streak freeze left in December" to "It can save a missed day",
    )

    private fun sampleTrophies() = Trophies(
        listOf(
            Badge(Milestone.FIRST_SESSION, "1st", "First session", 1L, 1, "Nov 2"),
            Badge(Milestone.FIRST_TWO_HOUR_SESSION, "2h", "2-hour session", 2L, 2, "Nov 9"),
            Badge(Milestone.HOURS_10, "10h", "10 hours", 3L, 3, "Nov 14"),
            Badge(Milestone.HOURS_100, "100h", "100 hours", null, null, "84h 10m so far"),
            Badge(Milestone.HOURS_500, "500h", "500 hours", null, null, "84h 10m so far"),
            Badge(Milestone.STREAK_7, "7", "7-day streak", 4L, 4, "Dec 3"),
            Badge(Milestone.STREAK_30, "30", "30-day streak", null, null, "Best 9 days"),
            Badge(Milestone.STREAK_100, "100", "100-day streak", null, null, "Best 9 days"),
        ),
        listOf(
            RecordRow(RecordKind.LONGEST_SESSION, "Longest session", "2h 50m", "Dec 18", 1),
            RecordRow(RecordKind.BEST_DAY, "Best day", "5h 15m", "Dec 18", null),
            RecordRow(RecordKind.BEST_WEEK, "Best week", "18h 30m", "Week of Dec 14", null),
            RecordRow(RecordKind.LONGEST_STREAK, "Longest streak", "9 days", "Days of focus in a row", null),
            RecordRow(RecordKind.EARLIEST_START, "Earliest start", "6:10 am", "Dec 11", 2),
            RecordRow(RecordKind.MOST_SESSIONS_IN_WEEK, "Most sessions in a week", "11", "Week of Dec 14", null),
        ),
    )

    private fun goalUi(editing: Boolean) = GoalUi(
        editing = editing,
        form = GoalForm(GoalPeriod.WEEK, null, 15),
        categories = listOf("Study", "Deep work", "Reading", "Other"),
        daysInPeriod = 7,
        soFarSeconds = 6 * 3600L + 20 * 60,
        canDown = true,
        canUp = true,
        canSave = true,
    )

    private fun sampleRecaps() = RecapsUi(
        year = RecapEntryUi(2026, 0, "Year in Focus 2026", "57 sessions · so far", "84h 10m"),
        months = listOf(
            RecapEntryUi(2026, 12, "December 2026", "24 sessions · so far", "38h 20m"),
            RecapEntryUi(2026, 11, "November 2026", "33 sessions", "45h 50m"),
        ),
        earlierYears = emptyList(),
        freshWeek = null,
        weeks = listOf(
            RecapEntryUi(2026, 0, "Week of Dec 14", "11 sessions", "18h 30m", week = 51),
            RecapEntryUi(2026, 0, "Week of Dec 7", "8 sessions", "12h 05m", week = 50),
        ),
    )

    private companion object {
        val USAGE = StorageUsage(2_100_000_000, 1_300_000_000, 4_000_000, 41_000_000_000)
    }
}
