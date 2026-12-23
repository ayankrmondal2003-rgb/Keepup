package com.ayan.keepup.feature.journey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.util.ApplicationScope
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.Journey
import com.ayan.keepup.domain.repository.JourneyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the journey page shows: the journey being set up or changed (T4). */
data class JourneyUi(
    /** True when changing the running journey; false when starting one. */
    val editing: Boolean,
    val name: String,
    val start: LocalDate,
    val exam: LocalDate?,
    val today: LocalDate,
) {
    /** The name as it will be saved. */
    val cleanName: String get() = name.trim().replace(WHITESPACE, " ")

    /** Something to save: a name, and an exam (if any) on or after the start. */
    val valid: Boolean get() = cleanName.isNotEmpty() && (exam == null || exam >= start)

    /** Today in the journey, for the preview: "Day 22" and "of JEE prep · 83 days to go". */
    val todayStamp get() = Journey(name = cleanName.ifEmpty { "your journey" }, startDate = start, examDate = exam).let { j ->
        j.dayNumber(today) to j.daysToExam(today)
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

/**
 * The journey page (T4): starts a journey ("JEE prep", started today, exam optional) or changes
 * the running one, or ends it. Unsaved typing is lost if the app is killed (the page reloads
 * the saved journey).
 */
@HiltViewModel
class JourneyViewModel @Inject constructor(
    private val journeys: JourneyRepository,
    time: TimeSource,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val today: LocalDate = Instant.ofEpochMilli(time.currentTimeMillis()).atZone(ZoneId.systemDefault()).toLocalDate()

    /** The running journey when the page opened (null = none). */
    private var saved: Journey? = null

    private val _state = MutableStateFlow<JourneyUi?>(null)
    val state: StateFlow<JourneyUi?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val current = journeys.observeCurrent().first()
            saved = current
            _state.value = JourneyUi(
                editing = current != null,
                name = current?.name.orEmpty(),
                start = current?.startDate ?: today,
                exam = current?.examDate,
                today = today,
            )
        }
    }

    /** Whether Save would change anything (always true for a new journey with a name). */
    fun hasChanges(ui: JourneyUi): Boolean {
        val before = saved ?: return true
        return ui.cleanName != before.name || ui.start != before.startDate || ui.exam != before.examDate
    }

    fun setName(name: String) = update { it.copy(name = name.take(Journey.MAX_NAME_LENGTH)) }

    /** A new start moves a too-early exam date out of the way (it would end before it starts). */
    fun setStart(start: LocalDate) = update { it.copy(start = start, exam = it.exam?.takeIf { exam -> exam >= start }) }

    fun setExam(exam: LocalDate?) = update { it.copy(exam = exam) }

    fun save(then: () -> Unit) {
        val ui = _state.value?.takeIf { it.valid } ?: return
        val journey = (saved ?: Journey(name = ui.cleanName, startDate = ui.start))
            .copy(name = ui.cleanName, startDate = ui.start, examDate = ui.exam)
        appScope.launch { journeys.save(journey) } // finishes even after the page is gone
        then()
    }

    fun end(then: () -> Unit) {
        val id = saved?.id ?: return
        appScope.launch { journeys.end(id) }
        then()
    }

    private fun update(change: (JourneyUi) -> JourneyUi) {
        _state.value = _state.value?.let(change)
    }
}
