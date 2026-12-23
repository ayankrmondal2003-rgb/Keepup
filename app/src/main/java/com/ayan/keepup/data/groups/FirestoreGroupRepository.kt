package com.ayan.keepup.data.groups

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.data.account.awaitResult
import com.ayan.keepup.data.sync.FirestoreProvider
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.usecase.InviteCodes
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Transaction
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Study groups in Cloud Firestore (Part C step 15a); see `firestore.rules` for the layout and
 * what each write must do. Making, joining and leaving write several documents in one batch or
 * transaction, as the rules expect. Lists are snapshot listeners, closed when nobody collects them.
 */
@Singleton
class FirestoreGroupRepository @Inject constructor(
    private val provider: FirestoreProvider,
    private val log: AppLogger,
) : GroupRepository {

    override val available: Boolean = provider.available

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun myGroups(uid: String): Flow<Live<List<Group>>> {
        val db = provider.firestore ?: return flowOf(Live.Failed(GroupProblem.FAILED))
        val mine = db.collection("users").document(uid).collection("groups")
        // Only groups the server has confirmed: a group read before the joining write arrives would
        // be refused (not a member yet), and a refused listener never recovers.
        return liveQuery(mine, MetadataChanges.INCLUDE) { snapshot ->
            snapshot.documents
                .filter { !it.metadata.hasPendingWrites() }
                .sortedBy { it.getTimestamp("joinedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .map { it.id }
        }.distinctUntilChanged().flatMapLatest { ids ->
            when (ids) {
                is Live.Ready -> if (ids.value.isEmpty()) {
                    flowOf(Live.Ready(emptyList()))
                } else {
                    // One listener per group (at most 10), so a new member shows in its count at once.
                    combine(ids.value.map { groupDocument(db.collection("groups").document(it)) }) { groups ->
                        val failed = groups.filterIsInstance<Live.Failed>().firstOrNull()
                        val list: Live<List<Group>> = failed ?: Live.Ready(groups.mapNotNull { (it as? Live.Ready)?.value })
                        list
                    }
                }
                is Live.Failed -> flowOf(ids)
                Live.Loading -> flowOf(Live.Loading)
            }
        }
    }

    /** One group, or null in the list when it is gone or no longer readable (just left it). */
    private fun groupDocument(ref: DocumentReference): Flow<Live<Group?>> = callbackFlow {
        val registration = ref.addSnapshotListener { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(Live.Ready(null))
                error != null -> {
                    log.warn(TAG, "group read failed: ${error.code}")
                    trySend(Live.Failed(problemOf(error)))
                }
                snapshot != null -> trySend(Live.Ready(snapshot.toGroup()))
            }
        }
        awaitClose { registration.remove() }
    }

    override fun members(groupId: String): Flow<Live<List<GroupMember>>> {
        val db = provider.firestore ?: return flowOf(Live.Failed(GroupProblem.FAILED))
        return liveQuery(db.collection("groups").document(groupId).collection("members")) { snapshot ->
            snapshot.documents.mapNotNull { it.toMember() }
        }
    }

    override suspend fun findByCode(code: String): GroupResult<JoinPreview> = call("find") { db ->
        val snapshot = db.collection("inviteCodes").document(code).get().awaitResult()
        val groupId = snapshot.getString("groupId")
        if (!snapshot.exists() || groupId == null) {
            GroupResult.Problem(GroupProblem.NO_SUCH_CODE)
        } else {
            GroupResult.Ok(JoinPreview(groupId, snapshot.getString("name").orEmpty(), code))
        }
    }

    override suspend fun create(uid: String, name: String, me: MemberStats): GroupResult<Group> = call("create") { db ->
        // A new code is almost never taken (32^6 ≈ 1 billion codes); if it is, the rules refuse
        // writing over it, so look first and pick another.
        var code = InviteCodes.generate()
        var attempts = 1
        while (db.collection("inviteCodes").document(code).get().awaitResult().exists()) {
            if (attempts++ >= CODE_ATTEMPTS) return@call GroupResult.Problem(GroupProblem.FAILED)
            code = InviteCodes.generate()
        }
        val group = db.collection("groups").document()
        db.batch()
            .set(
                group,
                mapOf(
                    "name" to name,
                    "code" to code,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "memberCount" to 1L,
                ),
            )
            .set(db.collection("inviteCodes").document(code), mapOf("groupId" to group.id, "name" to name))
            .set(group.collection("members").document(uid), newMember(me, code))
            .set(myGroup(db, uid, group.id), mapOf("joinedAt" to FieldValue.serverTimestamp()))
            .commit()
            .awaitResult()
        GroupResult.Ok(Group(group.id, name, code, memberCount = 1))
    }

    override suspend fun join(uid: String, group: JoinPreview, me: MemberStats): GroupResult<Unit> = call("join") { db ->
        val ref = db.collection("groups").document(group.groupId)
        db.batch()
            .update(ref, "memberCount", FieldValue.increment(1))
            .set(ref.collection("members").document(uid), newMember(me, group.code))
            .set(myGroup(db, uid, group.groupId), mapOf("joinedAt" to FieldValue.serverTimestamp()))
            .commit()
            .awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun leave(uid: String, groupId: String): GroupResult<Unit> = call("leave") { db ->
        val ref = db.collection("groups").document(groupId)
        // Cheers and nudges go first, while the rules still see a member: the last member takes all
        // of the group's with it (Firestore doesn't delete a document's subcollections with it),
        // anyone else the ones they sent and got.
        val notes = ref.collection("notes")
        val old = if ((ref.get().awaitResult().getLong("memberCount") ?: 1L) <= 1L) {
            notes.get().awaitResult().documents
        } else {
            notes.whereEqualTo("to", uid).get().awaitResult().documents + notes.whereEqualTo("from", uid).get().awaitResult().documents
        }
        old.distinctBy { it.id }.chunked(BATCH_LIMIT).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitResult()
        }
        // A transaction, so two people leaving at once can't both think someone else stays.
        db.runTransaction(
            Transaction.Function { tx ->
                val snapshot = tx.get(ref)
                val count = snapshot.getLong("memberCount") ?: 1L
                if (count <= 1L) {
                    tx.delete(ref)
                    snapshot.getString("code")?.let { tx.delete(db.collection("inviteCodes").document(it)) }
                } else {
                    tx.update(ref, "memberCount", FieldValue.increment(-1))
                }
                tx.delete(ref.collection("members").document(uid))
                tx.delete(myGroup(db, uid, groupId))
                null
            },
        ).awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun publish(uid: String, groupId: String, me: MemberStats): GroupResult<Unit> = call("publish") { db ->
        val line = mutableMapOf<String, Any?>(
            "name" to me.name,
            "weekStart" to me.weekStart.toLong(),
            "weekSeconds" to me.weekSeconds,
            "todayDate" to me.todayDate.toLong(),
            "todaySeconds" to me.todaySeconds,
            "focusingSince" to me.focusingSince?.let { Timestamp(Date(it)) },
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        // The heartbeat: only while focusing, so it never tells the group when the app was last open.
        if (me.focusingSince != null) line["beatAt"] = FieldValue.serverTimestamp()
        db.collection("groups").document(groupId).collection("members").document(uid).update(line).awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun setGoal(groupId: String, hours: Int, byUid: String): GroupResult<Unit> = call("goal") { db ->
        db.collection("groups").document(groupId)
            .update(mapOf("weeklyGoalHours" to hours.toLong(), "goalSetBy" to byUid))
            .awaitResult()
        GroupResult.Ok(Unit)
    }

    override fun notesTo(uid: String, groupId: String): Flow<Live<List<GroupNote>>> {
        val db = provider.firestore ?: return flowOf(Live.Failed(GroupProblem.FAILED))
        return liveQuery(notes(db, groupId).whereEqualTo("to", uid)) { snapshot ->
            snapshot.documents.mapNotNull { it.toNote(groupId) }
        }
    }

    override fun notesSent(uid: String, groupId: String, day: Int): Flow<Live<List<GroupNote>>> {
        val db = provider.firestore ?: return flowOf(Live.Failed(GroupProblem.FAILED))
        return liveQuery(notes(db, groupId).whereEqualTo("from", uid).whereEqualTo("day", day.toLong())) { snapshot ->
            snapshot.documents.mapNotNull { it.toNote(groupId) }
        }
    }

    override suspend fun send(note: GroupNote): GroupResult<Unit> = call("send") { db ->
        notes(db, note.groupId).document(note.id)
            .set(
                mapOf(
                    "type" to note.type.key,
                    "from" to note.from,
                    "fromName" to note.fromName,
                    "to" to note.to,
                    "day" to note.day.toLong(),
                    "at" to FieldValue.serverTimestamp(),
                ),
            )
            .awaitResult()
        GroupResult.Ok(Unit)
    }

    override suspend fun deleteNotes(groupId: String, ids: List<String>): GroupResult<Unit> = call("dismiss") { db ->
        ids.chunked(BATCH_LIMIT).forEach { chunk ->
            db.batch().apply { chunk.forEach { delete(notes(db, groupId).document(it)) } }.commit().awaitResult()
        }
        GroupResult.Ok(Unit)
    }

    private fun notes(db: FirebaseFirestore, groupId: String) = db.collection("groups").document(groupId).collection("notes")

    override suspend fun myGroupIds(uid: String): GroupResult<List<String>> = call("list") { db ->
        val snapshot = db.collection("users").document(uid).collection("groups").get().awaitResult()
        GroupResult.Ok(snapshot.documents.map { it.id })
    }

    private fun newMember(me: MemberStats, code: String) = mapOf(
        "name" to me.name,
        "code" to code,
        "joinedAt" to FieldValue.serverTimestamp(),
        "weekStart" to me.weekStart.toLong(),
        "weekSeconds" to me.weekSeconds,
        "todayDate" to me.todayDate.toLong(),
        "todaySeconds" to me.todaySeconds,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun myGroup(db: FirebaseFirestore, uid: String, groupId: String) =
        db.collection("users").document(uid).collection("groups").document(groupId)

    private fun <T> liveQuery(
        query: Query,
        changes: MetadataChanges = MetadataChanges.EXCLUDE,
        read: (QuerySnapshot) -> T,
    ): Flow<Live<T>> = callbackFlow {
        trySend(Live.Loading)
        val registration = query.addSnapshotListener(changes) { snapshot, error ->
            when {
                error != null -> {
                    log.warn(TAG, "list read failed: ${error.code}")
                    trySend(Live.Failed(problemOf(error)))
                }
                snapshot != null -> trySend(Live.Ready(read(snapshot)))
            }
        }
        awaitClose { registration.remove() }
    }

    private suspend fun <T> call(what: String, block: suspend (FirebaseFirestore) -> GroupResult<T>): GroupResult<T> {
        val db = provider.firestore ?: return GroupResult.Problem(GroupProblem.FAILED)
        return try {
            block(db)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val problem = problemOf(e)
            log.warn(TAG, "$what failed: ${e.code}", if (problem == GroupProblem.OFFLINE) null else e)
            GroupResult.Problem(problem)
        } catch (e: Exception) {
            log.warn(TAG, "$what failed: ${e.javaClass.simpleName}", e)
            GroupResult.Problem(GroupProblem.FAILED)
        }
    }

    private fun problemOf(e: FirebaseFirestoreException) = when {
        FirestoreProvider.isOffline(e) -> GroupProblem.OFFLINE
        e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> GroupProblem.NOT_ALLOWED
        // Joining a group that was deleted a moment ago.
        e.code == FirebaseFirestoreException.Code.NOT_FOUND -> GroupProblem.NO_SUCH_CODE
        else -> GroupProblem.FAILED
    }

    private fun DocumentSnapshot.toGroup(): Group? {
        if (!exists()) return null
        return Group(
            id = id,
            name = getString("name").orEmpty(),
            code = getString("code").orEmpty(),
            memberCount = (getLong("memberCount") ?: 0L).toInt(),
            weeklyGoalHours = (getLong("weeklyGoalHours") ?: 0L).toInt(),
            goalSetBy = getString("goalSetBy"),
        )
    }

    private fun DocumentSnapshot.toMember(): GroupMember? {
        val name = getString("name") ?: return null
        return GroupMember(
            uid = id,
            name = name,
            weekStart = (getLong("weekStart") ?: 0L).toInt(),
            weekSeconds = getLong("weekSeconds") ?: 0L,
            todayDate = (getLong("todayDate") ?: 0L).toInt(),
            todaySeconds = getLong("todaySeconds") ?: 0L,
            focusingSince = getTimestamp("focusingSince")?.toDate()?.time,
            beatAt = getTimestamp("beatAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time,
        )
    }

    private fun DocumentSnapshot.toNote(groupId: String): GroupNote? {
        val type = NoteType.entries.firstOrNull { it.key == getString("type") } ?: return null
        return GroupNote(
            id = id,
            groupId = groupId,
            type = type,
            from = getString("from") ?: return null,
            fromName = getString("fromName").orEmpty(),
            to = getString("to") ?: return null,
            day = (getLong("day") ?: 0L).toInt(),
            atMillis = getTimestamp("at", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time,
        )
    }

    private companion object {
        const val TAG = "KeepupGroups"
        const val CODE_ATTEMPTS = 5
        const val BATCH_LIMIT = 400
    }
}
