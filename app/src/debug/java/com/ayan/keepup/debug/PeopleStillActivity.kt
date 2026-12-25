package com.ayan.keepup.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.feature.people.FollowLinkDialog
import com.ayan.keepup.feature.people.FollowState
import com.ayan.keepup.feature.people.PeopleActions
import com.ayan.keepup.feature.people.PeopleContent
import com.ayan.keepup.feature.people.PeopleUi
import com.ayan.keepup.feature.people.PersonActions
import com.ayan.keepup.feature.people.PersonContent
import com.ayan.keepup.feature.people.PersonPageUi
import com.ayan.keepup.feature.people.PersonUi

/**
 * Debug builds only (Tier 2 S1): the following screens drawn from made-up people (Ana, Ben, Cleo,
 * Dev, Eli, Fay), for the owner's stills. None of them exist in the app.
 *   adb shell am start -S -n com.ayan.keepup/.debug.PeopleStillActivity --es show <state> [--ez light true]
 * States: people, peoplefollowing, peopleempty, peopleopen (no approval), person, personlocked,
 * personrequested, personfollowsyou, followlink, followlinkopen.
 * Profile's row: PagesStillActivity --es show profile --ez people true; Settings' switch: --es show
 * settings --ez people true; Ranks' button: RanksStillActivity --es show member --es follow NOT_FOLLOWING.
 */
class PeopleStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow()
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "people"
        setContent {
            StoicTheme(uiScale = stillUiScale(), light = stillLight()) {
                when (show) {
                    "people", "peoplefollowing", "peopleopen" -> {
                        var following by remember { mutableStateOf(show == "peoplefollowing") }
                        PeopleContent(
                            PeopleUi(FOLLOWERS, FOLLOWING, if (show == "peopleopen") emptyList() else REQUESTS, approveFollowers = show != "peopleopen", showFollowing = following),
                            PeopleActions(onTab = { following = it }),
                        )
                    }
                    "peopleempty" -> PeopleContent(PeopleUi(emptyList(), emptyList(), emptyList(), approveFollowers = true), PeopleActions())
                    "peopleout" -> PeopleContent(PeopleUi(emptyList(), emptyList(), emptyList(), approveFollowers = true, signedOut = true), PeopleActions())
                    "peoplemessage" -> PeopleContent(
                        PeopleUi(FOLLOWERS, FOLLOWING, REQUESTS, approveFollowers = true, message = "Ana follows you now.", busy = true),
                        PeopleActions(),
                    )
                    "personmessage" -> PersonContent(
                        person(FollowState.NOT_FOLLOWING, followsYou = false).copy(stats = null, approvesFollowers = false, message = "You're offline. Try again when you're connected."),
                        PersonActions(),
                    )
                    "person" -> PersonContent(person(FollowState.FOLLOWING, followsYou = false), PersonActions())
                    "personlocked" -> PersonContent(person(FollowState.NOT_FOLLOWING, followsYou = false).copy(stats = null), PersonActions())
                    "personrequested" -> PersonContent(person(FollowState.REQUESTED, followsYou = false).copy(stats = null), PersonActions())
                    "personfollowsyou" -> PersonContent(person(FollowState.NOT_FOLLOWING, followsYou = true).copy(approvesFollowers = false), PersonActions())
                    "followlink", "followlinkopen" -> {
                        PeopleContent(PeopleUi(FOLLOWERS, FOLLOWING, emptyList(), approveFollowers = true), PeopleActions())
                        FollowLinkDialog("p2", "Ben", approves = show == "followlink", onFollow = {}, onDismiss = {})
                    }
                }
            }
        }
    }

    private fun person(follow: FollowState, followsYou: Boolean) = PersonPageUi(
        uid = "p1",
        name = "Ana",
        follow = follow,
        followsYou = followsYou,
        stats = listOf("6h 20m" to "This week", "5 days" to "Streak", "84h" to "Total"),
        approvesFollowers = true,
    )

    private companion object {
        val REQUESTS = listOf(PersonUi("p5", "Eli", null), PersonUi("p6", "Fay", null))
        val FOLLOWERS = listOf(
            PersonUi("p1", "Ana", "6h 20m this week · 5-day streak"),
            PersonUi("p2", "Ben", "2h 05m this week"),
            PersonUi("p3", "Cleo", "11h 40m this week · 12-day streak"),
        )
        val FOLLOWING = listOf(
            PersonUi("p1", "Ana", "6h 20m this week · 5-day streak"),
            PersonUi("p4", "Dev", "Nothing yet this week"),
        )
    }
}
