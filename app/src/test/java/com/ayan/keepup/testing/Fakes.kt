package com.ayan.keepup.testing

import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.RecordingSegment
import com.ayan.keepup.domain.model.SessionEvent
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.repository.SegmentFileState
import com.ayan.keepup.domain.repository.SegmentFileStore
import com.ayan.keepup.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/*
 * Simple in-memory stand-ins for the real (Room / file system / clock) implementations,
 * so domain logic can be tested on the plain JVM in milliseconds.
 */

class FakeTimeSource(var elapsedMs: Long = 0, var wallClockMs: Long = 0) : TimeSource {
    override fun elapsedRealtimeMs() = elapsedMs
    override fun currentTimeMillis() = wallClockMs
}

/** Files are described by a map from path to state; anything not in the map is Missing. */
class FakeSegmentFileStore(files: Map<String, SegmentFileState> = emptyMap()) : SegmentFileStore {
    val files = files.toMutableMap()
    val deleted = mutableListOf<String>()

    override fun inspect(filePath: String): SegmentFileState = files[filePath] ?: SegmentFileState.Missing

    override fun delete(filePath: String): Boolean {
        deleted += filePath
        files.remove(filePath)
        return true
    }
}

class FakeSessionRepository : SessionRepository {
    private val sessions = MutableStateFlow<Map<Long, ProductivitySession>>(emptyMap())
    private val segments = MutableStateFlow<Map<Long, RecordingSegment>>(emptyMap())
    val events = mutableListOf<SessionEvent>()
    private var nextId = 1L

    override suspend fun createSession(session: ProductivitySession): Long {
        val id = nextId++
        sessions.value += id to session.copy(id = id)
        return id
    }

    override suspend fun getSession(id: Long) = sessions.value[id]
    override fun observeSession(id: Long): Flow<ProductivitySession?> = sessions.map { it[id] }
    // Like Room: updating the session keeps its stored media, and updating the media keeps the rest.
    override suspend fun updateSession(session: ProductivitySession) {
        val stored = sessions.value[session.id] ?: return
        sessions.value += session.id to session.copy(media = stored.media)
    }

    override suspend fun updateMedia(sessionId: Long, media: com.ayan.keepup.domain.model.SessionMedia) {
        val stored = sessions.value[sessionId] ?: return
        sessions.value += sessionId to stored.copy(media = media)
    }

    private val counted get() = sessions.value.values.filter { it.status in com.ayan.keepup.domain.model.CountedSessionStatuses }

    override suspend fun getSessionsWithTimelapseStatus(statuses: Set<com.ayan.keepup.domain.model.TimelapseStatus>) =
        counted.filter { it.media.timelapseStatus in statuses }.sortedBy { it.startTimeMillis }

    override suspend fun getSessionsMissingThumbnail() =
        counted.filter { it.media.thumbnailPath == null && it.media.hasFullVideo }.sortedBy { it.startTimeMillis }

    override suspend fun getSessionsWithFullVideoEndedBefore(cutoffMillis: Long) =
        counted.filter { s -> s.media.hasFullVideo && s.endTimeMillis.let { it != null && it < cutoffMillis } }
            .sortedBy { it.startTimeMillis }

    override suspend fun deleteSession(id: Long) {
        sessions.value -= id
        segments.value = segments.value.filterValues { it.sessionId != id }
        events.removeAll { it.sessionId == id }
    }

    override suspend fun getSessionsWithStatus(statuses: Set<SessionStatus>) =
        sessions.value.values.filter { it.status in statuses }.sortedBy { it.startTimeMillis }

    override fun observeSessionsStartedBetween(fromMillis: Long, toMillis: Long, statuses: Set<SessionStatus>) =
        sessions.map { all ->
            all.values.filter { it.startTimeMillis in fromMillis until toMillis && it.status in statuses }
                .sortedByDescending { it.startTimeMillis }
        }

    override fun observeRecentSubjects(limit: Int) = sessions.map { all ->
        all.values.sortedByDescending { it.startTimeMillis }.map { it.subject }.distinct().take(limit)
    }

    override suspend fun addSegment(segment: RecordingSegment): Long {
        val id = nextId++
        segments.value += id to segment.copy(id = id)
        return id
    }

    override suspend fun updateSegment(segment: RecordingSegment) {
        segments.value += segment.id to segment
    }

    override suspend fun getSegments(sessionId: Long) =
        segments.value.values.filter { it.sessionId == sessionId }.sortedWith(compareBy({ it.startElapsedMs }, { it.id }))

    override fun observeSegments(sessionId: Long) =
        segments.map { all -> all.values.filter { it.sessionId == sessionId }.sortedBy { it.startElapsedMs } }

    override suspend fun logEvent(event: SessionEvent) {
        events += event.copy(id = nextId++)
    }

    override suspend fun getEvents(sessionId: Long) = events.filter { it.sessionId == sessionId }
}

/** Plays the camera: records "segments" only when the test says so. */
class FakeSegmentRecorder : com.ayan.keepup.domain.recording.SegmentRecorder {
    /** Returned by the next [startSegment] call instead of starting. */
    var nextProblem: com.ayan.keepup.domain.recording.RecorderProblem? = null

    /** Send Started straight away, like a camera that is already open. */
    var startImmediately = true
    val startedPaths = mutableListOf<String>()
    var stopRequests = 0
    private var onEvent: ((com.ayan.keepup.domain.recording.SegmentEvent) -> Unit)? = null

    val isRecording: Boolean get() = onEvent != null

    override fun startSegment(
        filePath: String,
        maxDurationMs: Long,
        onEvent: (com.ayan.keepup.domain.recording.SegmentEvent) -> Unit,
    ): com.ayan.keepup.domain.recording.RecorderProblem? {
        nextProblem?.let { nextProblem = null; return it }
        startedPaths += filePath
        this.onEvent = onEvent
        if (startImmediately) onEvent(com.ayan.keepup.domain.recording.SegmentEvent.Started)
        return null
    }

    override fun stopSegment() {
        stopRequests++
    }

    /** The current segment's file is closed, as CameraX would report it. */
    fun finish(
        recordedMs: Long,
        outcome: com.ayan.keepup.domain.recording.SegmentOutcome = com.ayan.keepup.domain.recording.SegmentOutcome.OK,
    ) {
        val callback = checkNotNull(onEvent) { "no segment is recording" }
        onEvent = null
        callback(com.ayan.keepup.domain.recording.SegmentEvent.Finished(recordedMs, outcome))
    }
}

class FakeRecordingFiles(var freeBytes: Long = 10L * 1024 * 1024 * 1024) : com.ayan.keepup.domain.repository.RecordingFiles {
    val deletedSessions = mutableListOf<Long>()
    override fun segmentPath(sessionId: Long, index: Int) = "/rec/session_$sessionId/segment_$index.mp4"
    override fun thumbnailPath(sessionId: Long) = "/thumbs/session_$sessionId.jpg"
    override fun timelapsePath(sessionId: Long) = "/timelapses/session_$sessionId.mp4"
    override fun storyPath(sessionId: Long, extension: String) = "/cache/stories/session_$sessionId.$extension"
    override fun temporaryStoryPath(fileName: String) = "/cache/stories/$fileName"
    override fun sharedStoryPath(fileName: String) = "/cache/shared/$fileName"
    val sharedCleanups = mutableListOf<Long>()
    override fun deleteTemporaryStoriesOlderThan(cutoffMillis: Long) {
        sharedCleanups += cutoffMillis
    }
    /** Bytes each session's full recording takes (what deleteFullRecordings frees). */
    val fullRecordingBytes = mutableMapOf<Long, Long>()
    val deletedFullRecordings = mutableListOf<Long>()
    override fun deleteFullRecordings(sessionId: Long): Long {
        deletedFullRecordings += sessionId
        return fullRecordingBytes.remove(sessionId) ?: 0
    }
    override fun storageUsage() = com.ayan.keepup.domain.model.StorageUsage(fullRecordingBytes.values.sum(), 0, 0, freeBytes)
    val deletedFiles = mutableListOf<String>()
    override fun deleteFile(path: String) {
        deletedFiles += path
    }
    override fun freeBytes() = freeBytes
    override fun deleteSessionFiles(sessionId: Long) {
        deletedSessions += sessionId
    }
}

object SilentLogger : com.ayan.keepup.core.util.AppLogger {
    override fun info(tag: String, message: String) = Unit
    override fun warn(tag: String, message: String, error: Throwable?) = Unit
}

class FakeSettingsRepository(initial: com.ayan.keepup.domain.model.UserSettings = com.ayan.keepup.domain.model.UserSettings()) :
    com.ayan.keepup.domain.repository.SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: kotlinx.coroutines.flow.Flow<com.ayan.keepup.domain.model.UserSettings> = state
    override suspend fun setDailyGoalMinutes(minutes: Int) { state.value = state.value.copy(dailyGoalMinutes = minutes) }
    override suspend fun setDimScreenWhileRecording(enabled: Boolean) { state.value = state.value.copy(dimScreenWhileRecording = enabled) }
    override suspend fun setUseFrontCamera(front: Boolean) { state.value = state.value.copy(useFrontCamera = front) }
    override suspend fun setLastSubject(subject: String) { state.value = state.value.copy(lastSubject = subject) }
    override suspend fun setKeepFullRecordings(keep: com.ayan.keepup.domain.model.KeepFullRecordings) {
        state.value = state.value.copy(keepFullRecordings = keep)
    }
    override suspend fun setAmbientSound(sound: com.ayan.keepup.domain.model.AmbientSound) {
        state.value = state.value.copy(ambientSound = sound)
    }

    override suspend fun setVideoQuality(quality: com.ayan.keepup.domain.model.VideoQuality) {
        state.value = state.value.copy(videoQuality = quality)
    }
    override suspend fun setDisplayName(name: String) { state.value = state.value.copy(displayName = name.trim().ifEmpty { null }) }
    override suspend fun setTimer(timer: com.ayan.keepup.domain.model.TimerSettings) {
        state.value = state.value.copy(timer = timer)
    }

    override suspend fun setSticker(layout: com.ayan.keepup.domain.model.StickerLayout, ink: com.ayan.keepup.domain.model.StickerInk) {
        state.value = state.value.copy(stickerLayout = layout, stickerInk = ink)
    }

    override suspend fun setOnboardingDone() {
        state.value = state.value.copy(onboardingDone = true)
    }

    override suspend fun setWeeklyStreakTarget(days: Int) {
        state.value = state.value.copy(weeklyStreakTarget = days.coerceIn(1, 7))
    }

    override suspend fun setAppearance(appearance: com.ayan.keepup.domain.model.Appearance) {
        state.value = state.value.copy(appearance = appearance)
    }

    override suspend fun setDoNotDisturb(enabled: Boolean) {
        state.value = state.value.copy(doNotDisturb = enabled)
    }

    override suspend fun setLockMode(enabled: Boolean) {
        state.value = state.value.copy(lockMode = enabled)
    }

    override suspend fun setCrashReports(enabled: Boolean) {
        state.value = state.value.copy(crashReports = enabled)
    }

    override suspend fun setShowFocusing(enabled: Boolean) {
        state.value = state.value.copy(showFocusing = enabled)
    }

    override suspend fun setPrivateProfile(enabled: Boolean) {
        state.value = state.value.copy(privateProfile = enabled)
    }

    override suspend fun setApproveFollowers(enabled: Boolean) {
        state.value = state.value.copy(approveFollowers = enabled)
    }

    override suspend fun setShareSessions(enabled: Boolean, nowMillis: Long) {
        val since = state.value.shareSessionsSince
        state.value = state.value.copy(shareSessionsSince = if (!enabled) 0L else if (since > 0L) since else nowMillis.coerceAtLeast(1L))
    }

    override suspend fun setRanksChip(name: String) {
        state.value = state.value.copy(ranksChip = name)
    }

    override suspend fun setNotesSeenAt(millis: Long) {
        state.value = state.value.copy(notesSeenAt = maxOf(state.value.notesSeenAt, millis))
    }

    override suspend fun setAlertChannel(channel: com.ayan.keepup.domain.model.AlertChannel, enabled: Boolean) {
        val now = state.value.alertChannels
        state.value = state.value.copy(alertChannels = if (enabled) now + channel else now - channel)
    }

    override suspend fun setQuietHours(quiet: com.ayan.keepup.domain.model.QuietHours) {
        state.value = state.value.copy(quietHours = quiet)
    }

    override suspend fun setNotificationsPromptDone() {
        state.value = state.value.copy(notificationsPromptDone = true)
    }

    override suspend fun setNotificationsAsked() {
        state.value = state.value.copy(notificationsAsked = true)
    }
    override suspend fun setWeeklyWrapAlert(enabled: Boolean) { state.value = state.value.copy(weeklyWrapAlert = enabled) }
    override suspend fun setWrapNotifiedWeek(monday: Int) { state.value = state.value.copy(wrapNotifiedWeek = monday) }
    override suspend fun setWrapSeenWeek(monday: Int) { state.value = state.value.copy(wrapSeenWeek = monday) }
}

/** The achievements table in memory (T6). */
class FakeAchievementRepository : com.ayan.keepup.domain.repository.AchievementRepository {
    val rows = MutableStateFlow<Map<String, com.ayan.keepup.domain.model.Achievement>>(emptyMap())

    override fun observeAll(): Flow<List<com.ayan.keepup.domain.model.Achievement>> =
        rows.map { all -> all.values.sortedByDescending { it.earnedAtMillis } }

    override suspend fun getAll() = rows.value.values.toList()

    override suspend fun addBadge(achievement: com.ayan.keepup.domain.model.Achievement) {
        if (achievement.key !in rows.value) rows.value = rows.value + (achievement.key to achievement)
    }

    override suspend fun putRecord(achievement: com.ayan.keepup.domain.model.Achievement) {
        rows.value = rows.value + (achievement.key to achievement)
    }

    override suspend fun removeFor(sessionId: Long) {
        rows.value = rows.value.filterValues { it.sessionId != sessionId }
    }
}

/** The goals table in memory (T7). */
class FakeGoalRepository : com.ayan.keepup.domain.repository.GoalRepository {
    val goals = MutableStateFlow<List<com.ayan.keepup.domain.model.Goal>>(emptyList())
    private var nextId = 1L

    override fun observeGoals(): Flow<List<com.ayan.keepup.domain.model.Goal>> = goals

    override suspend fun save(goal: com.ayan.keepup.domain.model.Goal): Long {
        val id = if (goal.id == 0L) nextId++ else goal.id
        goals.value = goals.value.filter { it.id != id } + goal.copy(id = id)
        return id
    }

    override suspend fun delete(id: Long) {
        goals.value = goals.value.filter { it.id != id }
    }
}

/** Part C: an account kept in memory. [nextProblem] is what the next sign-in returns (null = it works). */
class FakeAccountRepository(
    override val available: Boolean = true,
    signedIn: com.ayan.keepup.domain.model.Account? = null,
) : com.ayan.keepup.domain.repository.AccountRepository {
    private val current = MutableStateFlow(signedIn)
    override val account: kotlinx.coroutines.flow.StateFlow<com.ayan.keepup.domain.model.Account?> = current
    var nextProblem: com.ayan.keepup.domain.model.SignInProblem? = null
    val tokensSeen = mutableListOf<String>()
    var signOuts = 0

    override suspend fun signInWithGoogle(idToken: String): com.ayan.keepup.domain.model.SignInProblem? {
        tokensSeen += idToken
        val problem = nextProblem
        if (problem == null) current.value = com.ayan.keepup.domain.model.Account("uid-1", "Test Person", "test@example.com")
        return problem
    }

    override suspend fun signOut() {
        signOuts++
        current.value = null
    }

    /** Step 18: [confirmProblem] / [deleteProblem] answer the next calls; [calls] records them in order. */
    var confirmProblem: com.ayan.keepup.domain.model.DeleteProblem? = null
    var deleteProblem: com.ayan.keepup.domain.model.DeleteProblem? = null
    val calls = mutableListOf<String>()

    override suspend fun confirm(idToken: String): com.ayan.keepup.domain.model.DeleteProblem? {
        calls += "confirm $idToken"
        return confirmProblem
    }

    override suspend fun delete(): com.ayan.keepup.domain.model.DeleteProblem? {
        calls += "delete"
        val problem = deleteProblem
        if (problem == null) current.value = null
        return problem
    }
}

/** Part C: Android's account sheet, answering with [next]. */
class FakeGoogleAccountPicker(var next: com.ayan.keepup.core.util.GooglePick = com.ayan.keepup.core.util.GooglePick.Token("token-1")) :
    com.ayan.keepup.core.util.GoogleAccountPicker {
    var shown = 0
    var forgotten = 0
    override suspend fun pick(activity: android.app.Activity): com.ayan.keepup.core.util.GooglePick {
        shown++
        return next
    }
    override suspend fun forget() {
        forgotten++
    }
}

/** Part C step 14: this phone's notes of what was synced, in memory (per account). */
class FakeSyncRecordRepository : com.ayan.keepup.domain.repository.SyncRecordRepository {
    val rows = mutableMapOf<Pair<String, String>, com.ayan.keepup.domain.model.SyncRecord>()
    private val changes = kotlinx.coroutines.flow.MutableStateFlow(0)

    override suspend fun records(uid: String) = rows.filterKeys { it.first == uid }.values.sortedBy { it.key }
    override fun observe(uid: String) = kotlinx.coroutines.flow.flow { changes.collect { emit(records(uid)) } }
    override suspend fun put(uid: String, record: com.ayan.keepup.domain.model.SyncRecord) { rows[uid to record.key] = record; changes.value++ }
    override suspend fun remove(uid: String, key: String) { rows.remove(uid to key); changes.value++ }
    override suspend fun removeAll(uid: String) { rows.keys.removeAll { it.first == uid }; changes.value++ }
}

/**
 * A pretend Firestore: day documents per account, changed through the same [com.ayan.keepup.domain.usecase.DayRules]
 * as the real store. [down] makes every call fail with that problem (offline…); [writes] counts real writes.
 */
class FakeDayServer(override val available: Boolean = true) : com.ayan.keepup.domain.repository.DayStore {
    val days = mutableMapOf<Pair<String, Int>, com.ayan.keepup.domain.model.DayDocument>()
    var down: com.ayan.keepup.domain.model.SyncProblem? = null
    var writes = 0

    fun day(uid: String, day: Int) = days[uid to day] ?: com.ayan.keepup.domain.model.DayDocument()

    override suspend fun add(uid: String, entry: com.ayan.keepup.domain.model.SyncedEntry, nowMillis: Long) =
        change(uid, entry.day) { com.ayan.keepup.domain.usecase.DayRules.add(it, entry, nowMillis) }

    override suspend fun recategorize(uid: String, entry: com.ayan.keepup.domain.model.SyncedEntry) =
        change(uid, entry.day) { com.ayan.keepup.domain.usecase.DayRules.recategorize(it, entry.key, entry.category) }

    override suspend fun remove(uid: String, day: Int, key: String) =
        change(uid, day) { com.ayan.keepup.domain.usecase.DayRules.remove(it, key) }

    override suspend fun deleteAll(uid: String): com.ayan.keepup.domain.model.SyncProblem? {
        down?.let { return it }
        days.keys.removeAll { it.first == uid }
        return null
    }

    private fun change(
        uid: String,
        day: Int,
        decide: (com.ayan.keepup.domain.model.DayDocument) -> com.ayan.keepup.domain.usecase.DayChange,
    ): com.ayan.keepup.domain.model.StoreOutcome {
        down?.let { return com.ayan.keepup.domain.model.StoreOutcome.Unavailable(it) }
        return when (val decision = decide(day(uid, day))) {
            is com.ayan.keepup.domain.usecase.DayChange.Write -> {
                days[uid to day] = decision.document
                writes++
                com.ayan.keepup.domain.model.StoreOutcome.Applied
            }
            com.ayan.keepup.domain.usecase.DayChange.NothingToDo -> com.ayan.keepup.domain.model.StoreOutcome.Applied
            com.ayan.keepup.domain.usecase.DayChange.Missing -> com.ayan.keepup.domain.model.StoreOutcome.Missing
            is com.ayan.keepup.domain.usecase.DayChange.Refused -> com.ayan.keepup.domain.model.StoreOutcome.Refused(decision.why)
        }
    }
}

/**
 * A pretend group server (Part C step 15a): groups, invite codes, member lines and each user's
 * list, kept consistent as the security rules demand. [down] makes every call fail with that problem.
 */
class FakeGroupServer(override val available: Boolean = true) : com.ayan.keepup.domain.repository.GroupRepository {
    data class Stored(var group: com.ayan.keepup.domain.model.Group, val members: MutableMap<String, com.ayan.keepup.domain.model.MemberStats>)

    val groups = mutableMapOf<String, Stored>()
    val codes = mutableMapOf<String, String>()
    val joinedBy = mutableMapOf<String, MutableList<String>>()
    var down: com.ayan.keepup.domain.model.GroupProblem? = null
    var nextCodes = ArrayDeque<String>()
    var publishes = 0
    /** Server time for heartbeats ("beatAt" of a line published while focusing). */
    var clock = 0L
    private val beats = mutableMapOf<String, Long>()
    /** "groupId/uid" → when they joined (server time = [clock] then). */
    val joinedAt = mutableMapOf<String, Long>()
    /** Reads the "once" calls made (step 16), to check what a background check costs. */
    var onceReads = 0
    val notes = mutableMapOf<String, com.ayan.keepup.domain.model.GroupNote>()
    private val changes = MutableStateFlow(0)
    private var nextId = 1

    private fun group(id: String) = groups.getValue(id).let { it.group.copy(memberCount = it.members.size) }

    override fun myGroups(uid: String) = kotlinx.coroutines.flow.flow<com.ayan.keepup.domain.model.Live<List<com.ayan.keepup.domain.model.Group>>> {
        changes.collect { emit(com.ayan.keepup.domain.model.Live.Ready(joinedBy[uid].orEmpty().map(::group))) }
    }

    override fun members(groupId: String) = kotlinx.coroutines.flow.flow<com.ayan.keepup.domain.model.Live<List<com.ayan.keepup.domain.model.GroupMember>>> {
        changes.collect {
            val lines = groups[groupId]?.members.orEmpty().map { (uid, s) ->
                com.ayan.keepup.domain.model.GroupMember(
                    uid, s.name, s.weekStart, s.weekSeconds, s.todayDate, s.todaySeconds, s.focusingSince, beats["$groupId/$uid"],
                    joinedAt["$groupId/$uid"], isPrivate = s.isPrivate,
                )
            }
            emit(com.ayan.keepup.domain.model.Live.Ready(lines))
        }
    }

    private inline fun <T> answer(block: () -> com.ayan.keepup.domain.model.GroupResult<T>): com.ayan.keepup.domain.model.GroupResult<T> {
        down?.let { return com.ayan.keepup.domain.model.GroupResult.Problem(it) }
        return block().also { changes.value++ }
    }

    override suspend fun findByCode(code: String) = answer {
        val id = codes[code]
        if (id == null) {
            com.ayan.keepup.domain.model.GroupResult.Problem(com.ayan.keepup.domain.model.GroupProblem.NO_SUCH_CODE)
        } else {
            com.ayan.keepup.domain.model.GroupResult.Ok(com.ayan.keepup.domain.model.JoinPreview(id, groups.getValue(id).group.name, code))
        }
    }

    override suspend fun create(uid: String, name: String, me: com.ayan.keepup.domain.model.MemberStats) = answer {
        val code = nextCodes.removeFirstOrNull() ?: com.ayan.keepup.domain.usecase.InviteCodes.generate(kotlin.random.Random(nextId))
        val id = "g${nextId++}"
        val group = com.ayan.keepup.domain.model.Group(id, name, code, 1)
        groups[id] = Stored(group, mutableMapOf(uid to me))
        joinedAt["$id/$uid"] = clock
        codes[code] = id
        joinedBy.getOrPut(uid) { mutableListOf() } += id
        com.ayan.keepup.domain.model.GroupResult.Ok(group)
    }

    override suspend fun join(uid: String, group: com.ayan.keepup.domain.model.JoinPreview, me: com.ayan.keepup.domain.model.MemberStats) = answer {
        val stored = groups[group.groupId]
        when {
            stored == null || codes[group.code] != group.groupId ->
                com.ayan.keepup.domain.model.GroupResult.Problem(com.ayan.keepup.domain.model.GroupProblem.NO_SUCH_CODE)
            uid in stored.members || stored.members.size >= com.ayan.keepup.domain.model.Group.MAX_MEMBERS ->
                com.ayan.keepup.domain.model.GroupResult.Problem(com.ayan.keepup.domain.model.GroupProblem.NOT_ALLOWED)
            else -> {
                stored.members[uid] = me
                joinedAt["${group.groupId}/$uid"] = clock
                joinedBy.getOrPut(uid) { mutableListOf() } += group.groupId
                com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
            }
        }
    }

    override suspend fun leave(uid: String, groupId: String) = answer {
        val stored = groups.getValue(groupId)
        stored.members.remove(uid)
        joinedBy[uid]?.remove(groupId)
        if (stored.members.isEmpty()) {
            groups.remove(groupId)
            codes.remove(stored.group.code)
        }
        com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
    }

    /** Step 18: the next list read answers this instead (a read that missed a group), once. */
    var staleIdsOnce: List<String>? = null

    override suspend fun myGroupIds(uid: String) = answer {
        val ids = staleIdsOnce ?: joinedBy[uid].orEmpty().toList()
        staleIdsOnce = null
        com.ayan.keepup.domain.model.GroupResult.Ok(ids)
    }

    override suspend fun publish(uid: String, groupId: String, me: com.ayan.keepup.domain.model.MemberStats) = answer {
        groups.getValue(groupId).members[uid] = me
        if (me.focusingSince != null) beats["$groupId/$uid"] = clock
        publishes++
        com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
    }

    override suspend fun setGoal(groupId: String, hours: Int, byUid: String) = answer {
        val stored = groups.getValue(groupId)
        stored.group = stored.group.copy(weeklyGoalHours = hours, goalSetBy = byUid, goalReachedWeek = 0)
        com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
    }

    override suspend fun markGoalReached(groupId: String, monday: Int) = answer {
        val stored = groups.getValue(groupId)
        stored.group = stored.group.copy(goalReachedWeek = monday)
        com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
    }

    private fun lines(groupId: String) = groups[groupId]?.members.orEmpty().map { (uid, s) ->
        com.ayan.keepup.domain.model.GroupMember(
            uid, s.name, s.weekStart, s.weekSeconds, s.todayDate, s.todaySeconds, s.focusingSince, beats["$groupId/$uid"], joinedAt["$groupId/$uid"],
            isPrivate = s.isPrivate,
        )
    }

    override suspend fun myGroupsOnce(uid: String) = answer {
        val ids = joinedBy[uid].orEmpty()
        onceReads += maxOf(1, ids.size) * 2
        com.ayan.keepup.domain.model.GroupResult.Ok(ids.map(::group))
    }

    override suspend fun groupOnce(groupId: String) = answer {
        onceReads++
        com.ayan.keepup.domain.model.GroupResult.Ok(groups[groupId]?.let { group(groupId) })
    }

    override suspend fun membersOnce(groupId: String) = answer {
        val list = lines(groupId)
        onceReads += maxOf(1, list.size)
        com.ayan.keepup.domain.model.GroupResult.Ok(list)
    }

    override suspend fun membersJoinedAfter(groupId: String, afterMillis: Long) = answer {
        val list = lines(groupId).filter { (it.joinedAt ?: 0L) > afterMillis }
        onceReads += maxOf(1, list.size)
        com.ayan.keepup.domain.model.GroupResult.Ok(list)
    }

    override suspend fun notesToAfter(uid: String, groupId: String, afterMillis: Long) = answer {
        val list = notes.values.filter { it.groupId == groupId && it.to == uid && (it.atMillis ?: 0L) > afterMillis }
        onceReads += maxOf(1, list.size)
        com.ayan.keepup.domain.model.GroupResult.Ok(list)
    }

    private fun noteList(groupId: String, keep: (com.ayan.keepup.domain.model.GroupNote) -> Boolean) =
        kotlinx.coroutines.flow.flow<com.ayan.keepup.domain.model.Live<List<com.ayan.keepup.domain.model.GroupNote>>> {
            changes.collect { emit(com.ayan.keepup.domain.model.Live.Ready(notes.values.filter { it.groupId == groupId && keep(it) })) }
        }

    override fun notesTo(uid: String, groupId: String) = noteList(groupId) { it.to == uid }

    override fun notesSent(uid: String, groupId: String, day: Int) = noteList(groupId) { it.from == uid && it.day == day }

    /** As the rules: one of each kind a day; a nudge only to someone with under a minute that day and an open profile. */
    override suspend fun send(note: com.ayan.keepup.domain.model.GroupNote) = answer {
        val target = groups[note.groupId]?.members?.get(note.to)
        val focused = target != null && (target.isPrivate || (target.todayDate == note.day && target.todaySeconds >= 60))
        if (note.id in notes || target == null || (note.type == com.ayan.keepup.domain.model.NoteType.NUDGE && focused)) {
            com.ayan.keepup.domain.model.GroupResult.Problem(com.ayan.keepup.domain.model.GroupProblem.NOT_ALLOWED)
        } else {
            notes[note.id] = note.copy(atMillis = clock)
            com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
        }
    }

    override suspend fun deleteNotes(groupId: String, ids: List<String>) = answer {
        ids.forEach { notes.remove(it) }
        com.ayan.keepup.domain.model.GroupResult.Ok(Unit)
    }

    fun line(groupId: String, uid: String) = groups[groupId]?.members?.get(uid)
}


/** [com.ayan.keepup.domain.repository.GroupMemoryRepository] in memory (step 16). */
class FakeGroupMemory : com.ayan.keepup.domain.repository.GroupMemoryRepository {
    val marks = MutableStateFlow<com.ayan.keepup.domain.model.AlertMarks?>(null)
    var published: String? = null
    override val alertMarks: kotlinx.coroutines.flow.Flow<com.ayan.keepup.domain.model.AlertMarks?> = marks
    override suspend fun setAlertMarks(marks: com.ayan.keepup.domain.model.AlertMarks) { this.marks.value = marks }
    override suspend fun lastPublished(): String? = published
    override suspend fun setLastPublished(stamp: String?) { published = stamp }
    val weeks = MutableStateFlow<List<com.ayan.keepup.domain.model.GroupWeek>>(emptyList())
    override val groupWeeks: kotlinx.coroutines.flow.Flow<List<com.ayan.keepup.domain.model.GroupWeek>> = weeks
    override suspend fun setGroupWeeks(weeks: List<com.ayan.keepup.domain.model.GroupWeek>) { this.weeks.value = weeks }
    val kudos = MutableStateFlow<com.ayan.keepup.domain.model.KudosMarks?>(null)
    override val kudosMarks: kotlinx.coroutines.flow.Flow<com.ayan.keepup.domain.model.KudosMarks?> = kudos
    override suspend fun setKudosMarks(marks: com.ayan.keepup.domain.model.KudosMarks) { kudos.value = marks }
    override suspend fun forget() {
        marks.value = null
        published = null
        weeks.value = emptyList()
        kudos.value = null
    }
}

/** Notifications in memory (step 16): what [show] would put in the shade, merged as the real one does. */
class FakeAlertNotifier(
    permission: com.ayan.keepup.domain.repository.AlertNotifier.Permission =
        com.ayan.keepup.domain.repository.AlertNotifier.Permission(needsPermission = true, granted = true, enabled = true),
) : com.ayan.keepup.domain.repository.AlertNotifier {
    private val state = MutableStateFlow(permission)
    override val permitted: kotlinx.coroutines.flow.StateFlow<com.ayan.keepup.domain.repository.AlertNotifier.Permission> = state
    /** Key → what the notification shows. */
    val shade = linkedMapOf<String, com.ayan.keepup.domain.model.GroupAlert>()
    var refreshes = 0

    fun allow(granted: Boolean, enabled: Boolean = true) {
        state.value = state.value.copy(granted = granted, enabled = enabled)
    }

    override fun refresh() { refreshes++ }

    override fun show(alerts: List<com.ayan.keepup.domain.model.GroupAlert>) {
        if (!state.value.allowed) return
        alerts.forEach { alert -> shade[alert.key] = shade[alert.key]?.let(alert::mergedWith) ?: alert }
    }

    override fun cancel(keys: Collection<String>) { keys.forEach { shade.remove(it) } }

    override fun cancelGroup(groupId: String) { shade.keys.removeAll { it.endsWith(":$groupId") } }

    override fun cancelAll() { shade.clear() }
}

class FakeAlertScheduler : com.ayan.keepup.domain.repository.AlertScheduler {
    val calls = mutableListOf<Boolean>()
    val on: Boolean get() = calls.lastOrNull() == true
    override fun schedule(wanted: Boolean) { calls += wanted }
}

/** The weekly wrap's notification in memory (step 19). */
class FakeWrapNotifier : com.ayan.keepup.domain.repository.WrapNotifier {
    val shown = mutableListOf<com.ayan.keepup.domain.model.WrapNotice>()
    var showing: com.ayan.keepup.domain.model.WrapNotice? = null
    override fun show(notice: com.ayan.keepup.domain.model.WrapNotice) { shown += notice; showing = notice }
    override fun cancel() { showing = null }
}

/** The weekly wrap's job (step 19): what was asked, newest last. */
class FakeWrapScheduler : com.ayan.keepup.domain.repository.WrapScheduler {
    val wanted = mutableListOf<Boolean>()
    /** The delays asked for, by [schedule] (first run) and [next]. */
    val delays = mutableListOf<Long>()
    val on: Boolean get() = wanted.lastOrNull() == true
    override fun schedule(wanted: Boolean, firstRunInMillis: Long) { this.wanted += wanted; if (wanted) delays += firstRunInMillis }
    override fun next(inMillis: Long) { delays += inMillis }
}
