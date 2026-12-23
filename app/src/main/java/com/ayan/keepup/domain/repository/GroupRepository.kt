package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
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

    /** Updates [uid]'s name and week total in one group. */
    suspend fun publish(uid: String, groupId: String, me: MemberStats): GroupResult<Unit>
}
