package com.ayan.keepup.debug

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.usecase.GoalShare
import com.ayan.keepup.domain.usecase.GroupGoalProgress
import com.ayan.keepup.domain.usecase.LeaderRow
import com.ayan.keepup.feature.ranks.FocusingFace
import com.ayan.keepup.feature.ranks.GoalDialog
import com.ayan.keepup.feature.ranks.GroupLive
import com.ayan.keepup.feature.ranks.MemberDialog
import com.ayan.keepup.feature.ranks.RanksActions
import com.ayan.keepup.feature.ranks.RanksContent
import com.ayan.keepup.feature.ranks.RanksUiState

/**
 * Debug builds only: Ranks with sample members (Part C step 15b), for the stills of the parts one
 * phone with one account can't show (other members focusing, cheers, nudges, the member card).
 * Sample people exist only on this debug screen, never in the app.
 *   adb shell am start -n com.ayan.keepup/.debug.RanksStillActivity --es show board|member|goal
 */
class RanksStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "board"
        val state = sampleState()
        val actions = RanksActions({}, {}, {}, {}, {}, {}, {})
        setContent {
            StoicTheme {
                RanksContent(state, actions)
                when (show) {
                    "member" -> MemberDialog(state.live!!.members.getValue("u1"), state, {}, {}, {})
                    "goal" -> GoalDialog(state.selected!!, {}, {})
                }
            }
        }
    }

    private fun sampleState(): RanksUiState {
        val today = 20261224
        val now = System.currentTimeMillis()
        val group = Group("g1", "Night Owls", "K7P2QM", memberCount = 6, weeklyGoalHours = 60, goalSetBy = "u1")
        val week = listOf(
            "Leo" to 41_400L, "Maya" to 37_800L, "Priya" to 30_600L, "Noah" to 25_200L, "Jamie" to 21_600L, "Sam" to 0L,
        )
        val rows = week.mapIndexed { i, (name, seconds) -> LeaderRow(i + 1, "u$i", name, seconds, isMe = name == "Jamie") }
        val members = mapOf(
            "u0" to GroupMember("u0", "Leo", 20261221, 41_400, today, 5_400, now - 2_700_000, now - 60_000),
            "u1" to GroupMember("u1", "Maya", 20261221, 37_800, today, 4_200, now - 1_500_000, now - 120_000),
            "u5" to GroupMember("u5", "Sam", 20261221, 0, today, 0),
        )
        val shares = listOf(
            GoalShare("u0", "Leo", 41_400, false), GoalShare("u1", "Maya", 37_800, false),
            GoalShare("u2", "Priya", 30_600, false), GoalShare("u3", "Noah", 25_200, false),
            GoalShare(null, "1 other", 21_600, false),
        )
        return RanksUiState(
            account = Account("u4", "Jamie", null),
            groups = Live.Ready(listOf(group)),
            selected = group,
            live = GroupLive(
                board = Live.Ready(rows),
                focusing = listOf(FocusingFace("u0", "Leo", 8_100, false), FocusingFace("u1", "Maya", 5_700, false)),
                goal = GroupGoalProgress(60 * 3600L, shares.sumOf { it.seconds }, shares, "u1", "Maya"),
                nudge = members.getValue("u5"),
                members = members,
                today = today,
                daysLeft = 4,
                nowMillis = now,
            ),
            week = "Dec 21–27",
            myName = "Jamie",
            inbox = listOf(
                InboxNote(GroupNote("n1", "g1", NoteType.CHEER, "u1", "Maya", "u4", today, now), "Night Owls"),
                InboxNote(GroupNote("n2", "g1", NoteType.CHEER, "u0", "Leo", "u4", today, now), "Night Owls"),
            ),
        )
    }
}
