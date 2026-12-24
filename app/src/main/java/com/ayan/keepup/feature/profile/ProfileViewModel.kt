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
import com.ayan.keepup.feature.recap.recapsLinkSubtitle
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
    val streakPill: String,
    /** The 3 newest sessions. */
    val recent: List<StudioClip>,
    /** The journey card (T4): "Day 47 of JEE prep" / "32 days to go", or "Start a journey". */
    val journeyTitle: String = "Start a journey",
    val journeySubtitle: String = "Count the days to an exam or goal",
    /** The trophy case card (T6): badges and records. */
    val trophies: Trophies? = null,
    /** The recaps card's line (T9): "Your Year in Focus 2026 is ready"; null = no recap yet (no card). */
    val recapsSubtitle: String? = null,
    /** The weekly streak row (T7): "4-week streak" / "1 more focus day this week to keep it" / "2 / 3". */
    val weeklyTitle: String = weeklyStreakTitle(0),
    val weeklySubtitle: String = "",
    val weeklyPill: String = weeklyStreakPill(0, UserSettings.DEFAULT_WEEKLY_STREAK_TARGET),
    /** Shown instead of the daily streak row while yesterday can still be saved with a freeze (T7). */
    val freezeOffer: FreezeOfferUi? = null,
    /** The card's last line about this month's streak freeze. */
    val freezeStatus: String = "",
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
    @IoDispatcher io: CoroutineDispatcher,
) : ViewModel() {

    /** The "Study groups" card's line and the note under the name (Part C step 15a). */
    val groups: StateFlow<ProfileGroupsUi> = combine(accounts.account, studyGroups.mine.onStart { emit(null) }) { account, live ->
        val list = (live as? Live.Ready)?.value
        ProfileGroupsUi(groupsCardLine(account != null, list), profileNameNote(inGroups = !list.isNullOrEmpty()))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProfileGroupsUi(groupsCardLine(accounts.account.value != null, null), profileNameNote(inGroups = false)),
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
            streakPill = streakPill(all.currentStreak),
            recent = list.sortedByDescending { it.startTimeMillis }.take(RECENT).map { studioClip(it, null, zone) },
            trophies = trophyCase.of(list, day, zone, frozen),
            recapsSubtitle = recaps.available(list, day, zone).takeIf { it.isNotEmpty() || freshWrap }?.let { recapsLinkSubtitle(it, day, freshWrap) },
            weeklyTitle = weeklyStreakTitle(streak.weeks),
            weeklySubtitle = weeklyStreakSubtitle(streak.weeks, streak.daysThisWeek, streak.weeklyTarget, streak.daysStillPossible),
            weeklyPill = weeklyStreakPill(streak.daysThisWeek, streak.weeklyTarget),
            freezeOffer = streak.freezeOffer?.let { FreezeOfferUi(it.day, freezeOfferTitle(it.streak), freezeOfferBody(it.day)) },
            freezeStatus = freezeStatus(streak.freezeUsedThisMonth, day),
        ).withJourney(journey, day)
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The journey card's two lines: today's day and the countdown (or the start date). */
    private fun ProfileUi.withJourney(journey: Journey?, today: LocalDate): ProfileUi {
        if (journey == null) return this
        val stamp = journey.stampOn(today)
        return copy(
            journeyTitle = stamp?.dayLine ?: journey.name,
            journeySubtitle = when {
                stamp == null -> "The exam date has passed"
                stamp.countdown != null -> stamp.countdown!!
                else -> "Started ${STARTED.format(journey.startDate)}"
            },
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
