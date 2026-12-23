package com.ayan.keepup.feature.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.repository.GoalRepository
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.GoalTargets
import com.ayan.keepup.domain.usecase.PeriodTotals
import com.ayan.keepup.domain.usecase.SaveGoal
import com.ayan.keepup.feature.studio.categoryChoices
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The goal being made or changed on the goal page (T7). */
data class GoalForm(val period: GoalPeriod, val category: String?, val hours: Int)

/** What the goal page shows. */
data class GoalUi(
    /** True when changing a saved goal; false when making one. */
    val editing: Boolean,
    val form: GoalForm,
    /** Category chips after "All focus": the defaults, the goal's own, then recent ones. */
    val categories: List<String>,
    /** Days in the current period, for "about 2h 51m a day". */
    val daysInPeriod: Int,
    /** This period's time so far for the chosen category. */
    val soFarSeconds: Long,
    val canDown: Boolean,
    val canUp: Boolean,
    /** Save does something: always for a new goal, for a saved one once it changed. */
    val canSave: Boolean,
)

/**
 * The goal page (Phase 4 T7; not in Figma, shown to the owner as a phone still): "every week /
 * month / year", "for all focus or one category", and the hours (− / + in steps). Opened from
 * Productivity's "+ Add goal" (goalId 0) or a goal card.
 */
@HiltViewModel
class GoalViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val goals: GoalRepository,
    private val saveGoal: SaveGoal,
    sessions: SessionRepository,
    time: TimeSource,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    /** From the route `GoalRoute(goalId)`; 0 = a new goal. */
    private val goalId: Long = savedState.get<Long>("goalId") ?: 0L

    private val zone: ZoneId = ZoneId.systemDefault()
    private val today: LocalDate = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(zone).toLocalDate()

    /** The goal as saved when the page opened (null = a new one). */
    private var saved: Goal? = null

    private val form = MutableStateFlow<GoalForm?>(null)

    init {
        viewModelScope.launch {
            val goal = goals.observeGoals().first().firstOrNull { it.id == goalId }?.takeIf { goalId != 0L }
            saved = goal
            form.value = goal?.let { GoalForm(it.period, it.category, it.targetMinutes / 60) }
                ?: GoalForm(GoalPeriod.WEEK, null, GoalTargets.of(GoalPeriod.WEEK).defaultHours)
        }
    }

    val state: StateFlow<GoalUi?> = combine(
        form.filterNotNull(),
        sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses),
        sessions.observeRecentSubjects(RECENT_CATEGORIES),
    ) { f, history, recent ->
        val range = PeriodTotals.range(f.period, today)
        val limits = GoalTargets.of(f.period)
        val before = saved
        GoalUi(
            editing = before != null,
            form = f,
            categories = categoryChoices(f.category.orEmpty(), recent),
            daysInPeriod = ChronoUnit.DAYS.between(range.start, range.endInclusive).toInt() + 1,
            soFarSeconds = PeriodTotals.total(history, range, zone, f.category),
            canDown = f.hours > limits.minHours,
            canUp = f.hours < limits.maxHours,
            canSave = before == null || before.toForm() != f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** A new period keeps about the same amount of focus (20h a week → 85h a month). */
    fun setPeriod(period: GoalPeriod) = update { it.copy(period = period, hours = GoalTargets.convert(it.hours, it.period, period)) }

    /** Null = all focus. */
    fun setCategory(category: String?) = update { it.copy(category = category) }

    fun step(up: Boolean) = update { it.copy(hours = GoalTargets.step(it.period, it.hours, up)) }

    fun save(then: () -> Unit) {
        val f = form.value ?: return
        val goal = Goal(id = saved?.id ?: 0L, period = f.period, category = f.category, targetMinutes = f.hours * 60)
        appScope.launch { saveGoal(goal) } // finishes even after the page is gone
        then()
    }

    fun delete(then: () -> Unit) {
        val id = saved?.id ?: return
        appScope.launch { goals.delete(id) }
        then()
    }

    private fun Goal.toForm() = GoalForm(period, category, targetMinutes / 60)

    private fun update(change: (GoalForm) -> GoalForm) {
        form.value = form.value?.let(change)
    }

    private companion object {
        const val RECENT_CATEGORIES = 8
    }
}
