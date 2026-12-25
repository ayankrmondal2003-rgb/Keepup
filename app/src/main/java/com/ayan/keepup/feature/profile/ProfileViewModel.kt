package com.ayan.keepup.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.repository.JourneyRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.repository.StreakFreezeRepository
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.usecase.DailyCredit
import com.ayan.keepup.domain.usecase.StreakStatusCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import com.ayan.keepup.domain.usecase.RecapCalculator
import com.ayan.keepup.domain.usecase.Trophies
import com.ayan.keepup.domain.usecase.RecapPeriod
import com.ayan.keepup.domain.usecase.WeeklyWrap
import com.ayan.keepup.domain.usecase.TrophyCase
import com.ayan.keepup.core.util.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOn
import com.ayan.keepup.feature.studio.StudioClip
import com.ayan.keepup.feature.studio.studioClip
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.usecase.StudyGroups
import com.ayan.keepup.feature.ranks.groupsCardLine
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Profile's study group lines: "Night Owls · 6 members" and "Shown in your study groups". */
data class ProfileGroupsUi(val line: String, val nameNote: String)

/** What Profile draws (Figma "06 · Profile"). */
data class ProfileUi(
    /** The name the user set, or "Your profile". */
    val name: String,
    val nameIsSet: Boolean,
    /** "108h 25m" / "Focused", "42" / "Sessions", "24" / "Active days" (all time). */
    val metrics: List<Pair<String, String>>,
    val streakTitle: String,
    val streakSubtitle: String,
    /** Days of the streak's current 7-day stretch (the seven small tubes): 0…7. */
    val streakDays: Int,
    /** The 3 newest sessions. */
    val recent: List<StudioClip>,
    /** The journey box (T4): "Day 47 of JEE prep" / "32 days to go"; null = no journey ("Start a journey"). */
    val journey: JourneyBoxUi? = null,
    /** The trophy case card (T6): badges and records. */
    val trophies: Trophies? = null,
    /** The recap box (T9): "2026" / "Year in Focus" / "Your recap is ready"; null = no recap yet (no box). */
    val recapBox: RecapBoxUi? = null,
    /** The weekly streak row (T7): "4-week streak" / "1 more focus day this week to keep it" / "2 / 3". */
    val weeklyTitle: String = weeklyStreakTitle(0),
    val weeklySubtitle: String = "",
    val weeklyPill: String = weeklyStreakPill(0, UserSettings.DEFAULT_WEEKLY_STREAK_TARGET),
    /** The weekly streak's bar: focus days this week of the target. */
    val weeklyDone: Int = 0,
    val weeklyTarget: Int = UserSettings.DEFAULT_WEEKLY_STREAK_TARGET,
    /** Shown instead of the daily streak row while yesterday can still be saved with a freeze (T7). */
    val freezeOffer: FreezeOfferUi? = null,
    /** The card's last row about this month's streak freeze: "1 streak freeze left in December" / "It can save a missed day". */
    val freezeStatus: Pair<String, String> = "" to "",
)

/** "Save your 5-day streak" + why, for [day] (yesterday). */
data class FreezeOfferUi(val day: LocalDate, val title: String, val body: String)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    sessions: SessionRepository,
    private val settings: SettingsRepository,
    journeys: JourneyRepository,
    private val freezes: StreakFreezeRepository,
    time: TimeSource,
    calculator: ProductivityCalculator,
    trophyCase: TrophyCase,
    streakStatus: StreakStatusCalculator,
    recaps: RecapCalculator,
    accounts: AccountRepository,
    studyGroups: StudyGroups,
    following: com.ayan.keepup.domain.usecase.Following,
    @IoDispatcher io: CoroutineDispatcher,
) : ViewModel() {

    /** Followers and following (Tier 2 S1): "3 followers · 2 following" and the requests; null while signed out. */
    val people: StateFlow<ProfilePeopleUi?> = following.people.onStart { emit(null) }.map { live ->
        if (live == null) return@map null
        val people = (live as? Live.Ready)?.value
        ProfilePeopleUi(
            com.ayan.keepup.feature.people.peopleLine(people?.followers?.size ?: 0, people?.following?.size ?: 0),
            people?.requests?.size ?: 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The "Study groups" card's line and the note under the name (Part C step 15a). */
    val groups: StateFlow<ProfileGroupsUi> = combine(accounts.account, studyGroups.mine.onStart { emit(null) }) { account, live ->
        val list = (live as? Live.Ready)?.value
        ProfileGroupsUi(groupsCardLine(account != null, list), profileNameNote(inGroups = !list.isNullOrEmpty(), signedIn = account != null))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProfileGroupsUi(groupsCardLine(accounts.account.value != null, null), profileNameNote(inGroups = false, signedIn = accounts.account.value != null)),
    )

    private val zone = ZoneId.systemDefault()

    /** The time, checked once a minute; it counts as changed at midnight and at 6 pm (the weekly wrap opens, step 19). */
    private val today = flow {
        while (true) {
            emit(Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDateTime())
            delay(60_000)
        }
    }.distinctUntilChanged { a, b -> a.toLocalDate() == b.toLocalDate() && (a.hour >= WeeklyWrap.OPEN_HOUR) == (b.hour >= WeeklyWrap.OPEN_HOUR) }

    val state: StateFlow<ProfileUi?> = combine(
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        settings.settings.map { it.displayName to it.weeklyStreakTarget }.distinctUntilChanged(),
        today,
        journeys.observeCurrent(),
        freezes.observeFrozenDays(),
    ) { list, (name, weeklyTarget), now, journey, frozen ->
        val day = now.toLocalDate()
        val all = calculator.summarize(list, ProductivityRange.ALL_TIME, day, zone, frozen)
        val freshWrap = WeeklyWrap.freshWeek(now)?.let { recaps.totals(list, RecapPeriod.Week(it), day, zone) } != null
        val studiedToday = all.todaySeconds >= StreakCalculator.MIN_SECONDS_FOR_A_DAY
        val streak = streakStatus.of(DailyCredit.byDay(list, zone), day, frozen, weeklyTarget)
        ProfileUi(
            name = name ?: DEFAULT_NAME,
            nameIsSet = name != null,
            metrics = listOf(
                formatStudyTime(all.totalSeconds) to "Focused",
                all.sessions.toString() to "Sessions",
                all.activeDays.toString() to "Active days",
            ),
            streakTitle = streakTitle(all.currentStreak),
            streakSubtitle = streakSubtitle(all.currentStreak, studiedToday),
            streakDays = weekProgress(all.currentStreak),
            recent = list.sortedByDescending { it.startTimeMillis }.take(RECENT).map { studioClip(it, null, zone) },
            trophies = trophyCase.of(list, day, zone, frozen),
            recapBox = profileRecapBox(recaps.available(list, day, zone), day, freshWrap),
            weeklyTitle = weeklyStreakTitle(streak.weeks),
            weeklySubtitle = weeklyStreakSubtitle(streak.weeks, streak.daysThisWeek, streak.weeklyTarget, streak.daysStillPossible),
            weeklyPill = weeklyStreakPill(streak.daysThisWeek, streak.weeklyTarget),
            weeklyDone = minOf(streak.daysThisWeek, streak.weeklyTarget),
            weeklyTarget = streak.weeklyTarget,
            freezeOffer = streak.freezeOffer?.let { FreezeOfferUi(it.day, freezeOfferTitle(it.streak), freezeOfferBody(it.day)) },
            freezeStatus = freezeStatusLines(streak.freezeUsedThisMonth, day),
        ).withJourney(journey, day)
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The journey box: today's day, the name and the countdown (or the start date). */
    private fun ProfileUi.withJourney(journey: Journey?, today: LocalDate): ProfileUi {
        if (journey == null) return this
        val stamp = journey.stampOn(today)
        return copy(
            journey = JourneyBoxUi(
                day = stamp?.day,
                name = journey.name,
                line = when {
                    stamp == null -> "The exam date has passed"
                    stamp.countdown != null -> stamp.countdown!!
                    else -> "Started ${STARTED.format(journey.startDate)}"
                },
            ),
        )
    }

    fun setName(name: String) {
        viewModelScope.launch { settings.setDisplayName(name) }
    }

    /** Uses the month's streak freeze on the missed day the card offers it for (T7). */
    fun useFreeze() {
        val day = state.value?.freezeOffer?.day ?: return
        viewModelScope.launch { freezes.freeze(day) }
    }

    companion object {
        const val DEFAULT_NAME = "Your profile"
        private const val RECENT = 3
        private val STARTED: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
    }
}
