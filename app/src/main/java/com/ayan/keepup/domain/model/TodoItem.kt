package com.ayan.keepup.domain.model

/**
 * One line on the Home screen's "to-do today" sticky note.
 *
 * @property createdAtMillis wall-clock time it was added; the list is shown oldest first.
 * @property completedAtMillis wall-clock time it was ticked, or null if not done yet.
 *   Storing *when* (rather than just true/false) lets Home show what was finished
 *   today and quietly drop items that were finished on earlier days.
 */
data class TodoItem(
    val id: Long = 0,
    val text: String,
    val createdAtMillis: Long,
    val completedAtMillis: Long? = null,
) {
    val isDone: Boolean get() = completedAtMillis != null
}
