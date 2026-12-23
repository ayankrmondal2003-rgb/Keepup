package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.MemberStats
import kotlinx.coroutines.flow.Flow

/**
 * Study groups in Cloud Firestore (Part C step 15a). Every call needs a connection; the flows
 * follow the server live while collected.
 */
interface GroupRepository {
    /** False when this build has no Firebase project. */
    val available: Boolean

    /** The groups [uid] is in, oldest joined first. */
    fun myGroups(uid: String): Flow<Live<List<Group>>>

    /** A group's members with their names and week totals (only members can read them). */
    fun members(groupId: String): Flow<Live<List<GroupMember>>>

    suspend fun findByCode(code: String): GroupResult<JoinPreview>

    /** Makes a group with a fresh invite code, [uid] its first member. */
    suspend fun create(uid: String, name: String, me: MemberStats): GroupResult<Group>

    suspend fun join(uid: String, group: JoinPreview, me: MemberStats): GroupResult<Unit>

    /** Leaves; the last member leaving deletes the group and its invite code. */
    suspend fun leave(uid: String, groupId: String): GroupResult<Unit>

    /** The ids of the groups [uid] is in, read once (for publishing their week total). */
    suspend fun myGroupIds(uid: String): GroupResult<List<String>>

    /**
     * Updates [uid]'s line in one group: name, week and today's totals, and whether they're
     * focusing now (a heartbeat while [MemberStats.focusingSince] is set).
     */
    suspend fun publish(uid: String, groupId: String, me: MemberStats): GroupResult<Unit>

    /** Sets the group's weekly goal (0 removes it), signed with the member's user ID. */
    suspend fun setGoal(groupId: String, hours: Int, byUid: String): GroupResult<Unit>

    /** Cheers and nudges sent to [uid] in one group. */
    fun notesTo(uid: String, groupId: String): Flow<Live<List<GroupNote>>>

    /** What [uid] sent in one group on [day] (to show "Cheered today"). */
    fun notesSent(uid: String, groupId: String, day: Int): Flow<Live<List<GroupNote>>>

    /** Sends a cheer or nudge; one of each kind per person per day (a second is NOT_ALLOWED). */
    suspend fun send(note: GroupNote): GroupResult<Unit>

    /** Deletes notes sent to the user (dismissed). */
    suspend fun deleteNotes(groupId: String, ids: List<String>): GroupResult<Unit>
}
