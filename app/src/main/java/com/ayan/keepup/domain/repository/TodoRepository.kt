package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.TodoItem
import kotlinx.coroutines.flow.Flow

/** Storage for the Home screen's to-do list. */
interface TodoRepository {
    /** All items, oldest first. Re-emits whenever the list changes. */
    fun observeTodos(): Flow<List<TodoItem>>

    /** Adds an item (blank text is ignored) and returns its id, or null if nothing was added. */
    suspend fun addTodo(text: String): Long?

    /** Ticks or unticks an item; ticking records the current time. */
    suspend fun setDone(id: Long, done: Boolean)

    suspend fun deleteTodo(id: Long)
}
