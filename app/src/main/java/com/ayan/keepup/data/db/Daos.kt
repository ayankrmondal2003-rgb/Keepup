package com.ayan.keepup.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/*
 * DAOs: `suspend` functions run once on a background thread; functions returning
 * Flow re-emit automatically whenever the tables they read change.
 */

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE status IN (:statuses) ORDER BY startTimeMillis")
    suspend fun getWithStatus(statuses: List<String>): List<SessionEntity>

    @Query(
        """
        SELECT * FROM sessions
        WHERE startTimeMillis >= :fromMillis AND startTimeMillis < :toMillis
          AND status IN (:statuses)
        ORDER BY startTimeMillis DESC
        """,
    )
    fun observeStartedBetween(fromMillis: Long, toMillis: Long, statuses: List<String>): Flow<List<SessionEntity>>

    /** Each subject once, most recently used first. */
    @Query("SELECT subject FROM sessions GROUP BY subject ORDER BY MAX(startTimeMillis) DESC LIMIT :limit")
    fun observeRecentSubjects(limit: Int): Flow<List<String>>
}

@Dao
interface SegmentDao {
    @Insert
    suspend fun insert(segment: SegmentEntity): Long

    @Update
    suspend fun update(segment: SegmentEntity)

    @Query("SELECT * FROM segments WHERE sessionId = :sessionId ORDER BY startElapsedMs, id")
    suspend fun forSession(sessionId: Long): List<SegmentEntity>

    @Query("SELECT * FROM segments WHERE sessionId = :sessionId ORDER BY startElapsedMs, id")
    fun observeForSession(sessionId: Long): Flow<List<SegmentEntity>>
}

@Dao
interface SessionEventDao {
    @Insert
    suspend fun insert(event: SessionEventEntity): Long

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestampMillis, id")
    suspend fun forSession(sessionId: Long): List<SessionEventEntity>
}

@Dao
interface TodoDao {
    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Query("SELECT * FROM todo_items ORDER BY createdAtMillis, id")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("UPDATE todo_items SET completedAtMillis = :completedAtMillis WHERE id = :id")
    suspend fun setCompletedAt(id: Long, completedAtMillis: Long?)

    @Query("DELETE FROM todo_items WHERE id = :id")
    suspend fun delete(id: Long)
}
