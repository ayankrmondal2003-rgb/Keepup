package com.ayan.keepup.data.repository

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.data.db.TodoDao
import com.ayan.keepup.data.db.TodoEntity
import com.ayan.keepup.data.db.toDomain
import com.ayan.keepup.domain.model.TodoItem
import com.ayan.keepup.domain.repository.TodoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** [TodoRepository] backed by Room. */
class RoomTodoRepository @Inject constructor(
    private val dao: TodoDao,
    private val time: TimeSource,
) : TodoRepository {

    override fun observeTodos(): Flow<List<TodoItem>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun addTodo(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return dao.insert(TodoEntity(text = trimmed, createdAtMillis = time.currentTimeMillis(), completedAtMillis = null))
    }

    override suspend fun setDone(id: Long, done: Boolean) =
        dao.setCompletedAt(id, if (done) time.currentTimeMillis() else null)

    override suspend fun deleteTodo(id: Long) = dao.delete(id)
}
