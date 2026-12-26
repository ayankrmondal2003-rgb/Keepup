package com.ayan.keepup.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.rememberTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.usecase.GroupGoals
import com.ayan.keepup.domain.usecase.GroupLeaderboard
import com.ayan.keepup.domain.usecase.GroupPresence
import com.ayan.keepup.domain.usecase.GroupWeeks
import com.ayan.keepup.domain.usecase.Nudges
import com.ayan.keepup.feature.feed.FeedCardUi
import com.ayan.keepup.feature.feed.FriendsUi
import com.ayan.keepup.feature.feed.feedOfflineText
import com.ayan.keepup.feature.feed.feedWhenLine
import com.ayan.keepup.feature.people.FollowState
import com.ayan.keepup.feature.ranks.FocusingFace
import com.ayan.keepup.feature.ranks.GoalDialog
import com.ayan.keepup.feature.ranks.GroupLive
import com.ayan.keepup.feature.ranks.GroupsDialog
import com.ayan.keepup.feature.ranks.MemberDialog
import com.ayan.keepup.feature.ranks.RanksActions
import com.ayan.keepup.feature.ranks.RanksActivity
import com.ayan.keepup.feature.ranks.RanksContent
import com.ayan.keepup.feature.ranks.RanksTab
import com.ayan.keepup.feature.ranks.RanksUiState
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Debug builds only: Ranks with made-up members, for the stills one phone with one account can't
 * show (M3: 1, 2, 3 and 6 members; others focusing, cheers, nudges, the member card). The people
 * exist only on this debug screen, never in the app, and none come from the designs.
 *   adb shell am start -n com.ayan.keepup/.debug.RanksStillActivity [--ei members 1|2|3|6]
 *     [--es show board|member|goal|groups|nogoal|reached|quiet|signedout|invite|nogroups|global|loading|failed|message
 *      |friends|friendsempty|friendsnothing|friendsoffline]
 */
class RanksStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        applyStillWindow()
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "board"
        val count = intent.getIntExtra("members", 6).coerceIn(1, PEOPLE.size)
        val goalTimes = when (show) { "nogoal" -> 0; "reached" -> 1; else -> 3 }
        val sample = sampleState(count, goalTimes, quiet = show == "quiet")
        val state = when (show) {
            "signedout" -> RanksUiState()
            "invite" -> RanksUiState(invitePending = true)
            "nogroups" -> sample.copy(groups = Live.Ready(emptyList()), selected = null, live = null, inbox = emptyList())
            "global" -> sample.copy(tab = RanksTab.GLOBAL, inbox = emptyList())
            "loading" -> sample.copy(groups = Live.Loading, selected = null, live = null, inbox = emptyList())
            "failed" -> sample.copy(groups = Live.Failed(GroupProblem.OFFLINE), selected = null, live = null, inbox = emptyList())
            "message" -> sample.copy(activity = RanksActivity(message = "You cheered Ana on."), inbox = emptyList())
            // Tier 2 S2: the Friends chip with made-up shared sessions.
            "friends" -> sample.copy(tab = RanksTab.FRIENDS, inbox = emptyList(), friends = FriendsUi(sampleFeed(), followingCount = 4))
            "friendsempty" -> sample.copy(tab = RanksTab.FRIENDS, inbox = emptyList(), friends = FriendsUi(followingCount = 0, sharingOff = true))
            "friendsnothing" -> sample.copy(tab = RanksTab.FRIENDS, inbox = emptyList(), friends = FriendsUi(followingCount = 3))
            "friendsoffline" -> sample.copy(
                tab = RanksTab.FRIENDS,
                inbox = emptyList(),
                friends = FriendsUi(sampleFeed().take(2), followingCount = 4, offlineLine = feedOfflineText(12)),
            )
            else -> sample
        }
        val actions = RanksActions({}, {}, {}, {}, {}, {}, {})
        setContent {
            StoicTheme(uiScale = stillUiScale(), light = stillLight()) {
                val space = rememberTabBarSpace()
                Box(Modifier.fillMaxSize().stoicPage()) {
                    CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) {
                        RanksContent(state, actions)
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(space.fadeHeight)
                            .background(Brush.verticalGradient(*StoicSurfaces.NavFade.toTypedArray())),
                    )
                    StoicNavBar(StoicTabs, 1, {}, Modifier.align(Alignment.BottomCenter), bottom = space.bottom)
                }
                when (show) {
                    "member" -> state.live?.members?.get("p1")?.let {
                        // --es follow NOT_FOLLOWING|REQUESTED|FOLLOWING adds Tier 2 S1's follow button.
                        val follow = FollowState.entries.firstOrNull { f -> f.name == intent.getStringExtra("follow") }
                        MemberDialog(it, state, {}, {}, {}, follow = follow)
                    }
                    "goal" -> GoalDialog(state.selected!!, {}, {})
                    "groups" -> GroupsDialog(
                        groups = listOf(state.selected!!, Group("g2", "Late Labs", "M4Q8TR", memberCount = 2)),
                        selected = state.selected,
                        onPick = {}, onCreate = {}, onJoin = {}, onLeave = {}, onDismiss = {},
                    )
                }
            }
        }
    }

    /** Made-up people: (name, week minutes, today minutes, focusing now). The user is "me". */
    private data class Person(val uid: String, val name: String, val weekMinutes: Long, val todayMinutes: Long, val focusing: Boolean)

    private companion object {
        const val ME = "me"
        // For 1, 2, 3 and 6 members the first N are taken: the user always, then the others.
        val PEOPLE = listOf(
            Person(ME, "Kim", 1_310, 95, false),
            Person("p1", "Ana", 1_745, 140, true),
            Person("p2", "Ben", 1_190, 0, false),
            Person("p3", "Cleo", 2_020, 210, true),
            Person("p4", "Dev", 860, 45, false),
            Person("p5", "Eli", 0, 0, false),
        )
    }

    /** Made-up shared sessions (Ana, Ben, Cleo, Dev), newest first; no clock times. */
    private fun sampleFeed(): List<FeedCardUi> {
        val today = LocalDate.now()
        // S3: made-up kudos (Ana 3, Cleo given with one other, Ben none, Dev given alone).
        val kudos = mapOf("c1" to (3 to false), "c2" to (2 to true), "c3" to (0 to false), "c4" to (1 to true))
        fun card(id: String, uid: String, name: String, daysAgo: Long, part: String, title: String, category: String, focus: String, pauses: Int, breaks: Int, blocks: List<Float>) =
            FeedCardUi(id, uid, name, feedWhenLine(today.minusDays(daysAgo), part, today), title, category, focus, pauses, breaks, blocks,
                kudosCount = kudos.getValue(id).first, kudosGiven = kudos.getValue(id).second)
        return listOf(
            card("c1", "p1", "Ana", 0, "Afternoon", "Chapter 7 revision", "Study", "2h 05m", 1, 10,
                listOf(1f, 1f, 1f, 0.9f, 1f, 0f, 0.4f, 1f, 1f, 1f, 0.85f, 1f)),
            card("c2", "p3", "Cleo", 0, "Morning", "Morning Deep Work", "Deep work", "1h 20m", 0, 0,
                listOf(1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f)),
            card("c3", "p2", "Ben", 1, "Late Night", "Late Night Reading", "Reading", "45m", 2, 0,
                listOf(1f, 0.7f, 1f, 1f, 0.5f, 1f, 1f, 1f, 0.6f, 1f, 1f, 1f)),
            card("c4", "p4", "Dev", 3, "Evening", "Evening Study", "Study", "3h 10m", 1, 25,
                listOf(1f, 1f, 1f, 1f, 0.2f, 0f, 0f, 0.6f, 1f, 1f, 1f, 0.9f)),
        )
    }

    /** A group of [count] members built with the app's own board, goal, faces and nudge rules. */
    /** [goalTimes]: the goal is that many times the suggested one (0 = none, 1 = reached). */
    private fun sampleState(count: Int, goalTimes: Int, quiet: Boolean): RanksUiState {
        val now = System.currentTimeMillis()
        val day = LocalDate.now()
        val monday = GroupWeeks.monday(day)
        val week = GroupWeeks.number(monday)
        val today = GroupWeeks.number(day)
        val people = PEOPLE.take(count)
        val members = people.map { p ->
            val focusing = p.focusing && !quiet
            GroupMember(
                p.uid, p.name, week, p.weekMinutes * 60, today, p.todayMinutes * 60,
                focusingSince = if (focusing) now - 25 * 60_000 else null,
                beatAt = if (focusing) now - 60_000 else null,
            )
        }
        val withGoal = goalTimes > 0
        val goalHours = GroupGoals.suggested(count) * goalTimes
        val group = Group("g1", "Test Group", "R7T3KW", memberCount = count, weeklyGoalHours = goalHours, goalSetBy = if (withGoal) "p1".takeIf { count > 1 } ?: ME else null)
        val faces = GroupPresence.focusing(members, now).map {
            FocusingFace(it.uid, it.name, GroupPresence.todaySecondsNow(it, today, now), it.uid == ME)
        }
        val inbox = if (quiet || count < 2) {
            emptyList()
        } else {
            listOf(InboxNote(GroupNote("n1", "g1", NoteType.CHEER, "p1", "Ana", ME, today, now), "Test Group"))
        }
        return RanksUiState(
            account = Account(ME, "Kim", null),
            groups = Live.Ready(listOf(group)),
            selected = group,
            live = GroupLive(
                board = Live.Ready(GroupLeaderboard.rows(members, ME, monday)),
                focusing = faces,
                goal = GroupGoals.progress(group, members, ME, monday),
                nudge = Nudges.candidate(members, ME, today, now, emptySet()),
                members = members.associateBy { it.uid },
                today = today,
                daysLeft = ChronoUnit.DAYS.between(day, monday.plusDays(6)).toInt() + 1,
                nowMillis = now,
            ),
            week = GroupWeeks.rangeLabel(monday),
            myName = "Kim",
            inbox = inbox,
        )
    }
}
