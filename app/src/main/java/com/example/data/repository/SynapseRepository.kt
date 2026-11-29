package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.CampusZone
import com.example.data.model.CollaborationMessage
import com.example.data.model.SosAlert
import com.example.data.model.StudentProfile
import com.example.data.model.StudentStatusMode
import com.example.data.model.StudyTable
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SynapseRepository(
    private val db: FirebaseFirestore?,
    private val isLocalSession: Boolean = false,
    private val localUserId: String = "local_student_fesc",
    private val context: Context? = null
) {
    constructor(context: Context) : this(
        db = kotlin.runCatching {
            val resId = context.resources.getIdentifier(
                "firestore_database_id",
                "string",
                context.packageName
            )
            val dbId = if (resId != 0) context.getString(resId) else "(default)"
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull(),
        isLocalSession = false,
        context = context.applicationContext
    )

    private val prefs: SharedPreferences? = kotlin.runCatching {
        context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    private val useLocalStore: Boolean
        get() = isLocalSession || db == null

    private val auth: FirebaseAuth?
        get() = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initialLoadComplete = CompletableDeferred<Unit>()

    private val localProfileFlow = MutableStateFlow<StudentProfile?>(null)
    private val localTablesFlow = MutableStateFlow<List<StudyTable>>(emptyList())
    private val localSosFlow = MutableStateFlow<List<SosAlert>>(emptyList())
    private val localMessagesFlow = MutableStateFlow<List<CollaborationMessage>>(emptyList())

    init {
        ioScope.launch {
            try {
                val persistedProfile = loadPersistedProfile()
                if (persistedProfile != null && localProfileFlow.value == null) {
                    localProfileFlow.value = persistedProfile
                }
                val persistedTables = loadPersistedTables()
                if (persistedTables.isNotEmpty()) {
                    localTablesFlow.value = (localTablesFlow.value + persistedTables)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                val persistedAlerts = loadPersistedSosAlerts()
                if (persistedAlerts.isNotEmpty()) {
                    localSosFlow.value = (localSosFlow.value + persistedAlerts)
                        .distinctBy { it.id }
                        .sortedWith(
                            compareBy<SosAlert> { it.isResolved }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                val persistedMessages = loadPersistedMessages()
                if (persistedMessages.isNotEmpty()) {
                    localMessagesFlow.value = (localMessagesFlow.value + persistedMessages)
                        .distinctBy { it.id }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
            } finally {
                initialLoadComplete.complete(Unit)
            }
        }
    }

    suspend fun awaitInitialLoad() {
        initialLoadComplete.await()
    }

    private fun requireUserId(): String {
        if (useLocalStore) return localUserId
        return auth?.currentUser?.uid
            ?: localUserId.ifBlank { "local_student_fesc" }
    }

    private fun updateAndPersistProfile(profile: StudentProfile?) {
        localProfileFlow.value = profile
        val storage = prefs ?: return
        runCatching {
            if (profile == null) {
                storage.edit().remove("${KEY_PROFILE}_$localUserId").apply()
            } else {
                val json = JSONObject().apply {
                    put("id", profile.id)
                    put("userId", profile.userId)
                    put("displayName", profile.displayName)
                    put("email", profile.email)
                    put("photoUrl", profile.photoUrl)
                    put("program", profile.program)
                    put("semester", profile.semester)
                    put("currentZone", profile.currentZone)
                    put("statusMode", profile.statusMode)
                    put("enrolledSubjects", JSONArray(profile.enrolledSubjects))
                    put("helpedPeersCount", profile.helpedPeersCount)
                    put("createdAtSec", profile.createdAt?.seconds ?: Timestamp.now().seconds)
                    put("updatedAtSec", profile.updatedAt?.seconds ?: Timestamp.now().seconds)
                }
                storage.edit()
                    .putString("${KEY_PROFILE}_$localUserId", json.toString())
                    .putString(KEY_LAST_ACTIVE_PROFILE, json.toString())
                    .apply()
            }
        }
    }

    private fun loadPersistedProfile(): StudentProfile? {
        val storage = prefs ?: return null
        return runCatching {
            val raw = storage.getString("${KEY_PROFILE}_$localUserId", null)
                ?: storage.getString(KEY_LAST_ACTIVE_PROFILE, null)
                ?: return null
            val obj = JSONObject(raw)
            val subjectsArr = obj.optJSONArray("enrolledSubjects") ?: JSONArray()
            val subjects = buildList {
                for (i in 0 until subjectsArr.length()) {
                    val s = subjectsArr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
            StudentProfile(
                id = obj.optString("id", localUserId),
                userId = obj.optString("userId", localUserId),
                displayName = obj.optString("displayName", ""),
                email = obj.optString("email", ""),
                photoUrl = obj.optString("photoUrl", ""),
                program = obj.optString("program", "Ingeniería de Software"),
                semester = obj.optLong("semester", 5L),
                currentZone = obj.optString("currentZone", CampusZone.LIBRARY.id),
                statusMode = obj.optString("statusMode", StudentStatusMode.STUDYING.id),
                enrolledSubjects = subjects,
                helpedPeersCount = obj.optLong("helpedPeersCount", 0L),
                createdAt = Timestamp(obj.optLong("createdAtSec", Timestamp.now().seconds), 0),
                updatedAt = Timestamp(obj.optLong("updatedAtSec", Timestamp.now().seconds), 0)
            )
        }.getOrNull()
    }

    private fun updateAndPersistTables(tables: List<StudyTable>) {
        val cleanList = tables.filterNot { isLegacyDemoDocumentId(it.id) }
        localTablesFlow.value = cleanList
        val storage = prefs ?: return
        runCatching {
            val arr = JSONArray()
            cleanList.forEach { t ->
                val obj = JSONObject().apply {
                    put("id", t.id)
                    put("userId", t.userId)
                    put("subject", t.subject)
                    put("topic", t.topic)
                    put("campusZone", t.campusZone)
                    put("spotReference", t.spotReference)
                    put("studyVibe", t.studyVibe)
                    put("hostName", t.hostName)
                    put("hostProgram", t.hostProgram)
                    put("maxSeats", t.maxSeats)
                    put("occupiedSeats", t.occupiedSeats)
                    put("participantNames", JSONArray(t.participantNames))
                    put("isJoinedByCurrentUser", t.isJoinedByCurrentUser)
                    put("isActive", t.isActive)
                    put("createdAtSec", t.createdAt?.seconds ?: Timestamp.now().seconds)
                    put("updatedAtSec", t.updatedAt?.seconds ?: Timestamp.now().seconds)
                }
                arr.put(obj)
            }
            storage.edit().putString(KEY_TABLES, arr.toString()).apply()
        }
    }

    private fun loadPersistedTables(): List<StudyTable> {
        val storage = prefs ?: return emptyList()
        return runCatching {
            val raw = storage.getString(KEY_TABLES, null) ?: return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank() || isLegacyDemoDocumentId(id)) continue
                    val partArr = obj.optJSONArray("participantNames") ?: JSONArray()
                    val participants = buildList {
                        for (j in 0 until partArr.length()) {
                            val p = partArr.optString(j).trim()
                            if (p.isNotEmpty()) add(p)
                        }
                    }
                    add(
                        StudyTable(
                            id = id,
                            userId = obj.optString("userId", localUserId),
                            subject = obj.optString("subject"),
                            topic = obj.optString("topic"),
                            campusZone = obj.optString("campusZone", CampusZone.LIBRARY.id),
                            spotReference = obj.optString("spotReference"),
                            studyVibe = obj.optString("studyVibe"),
                            hostName = obj.optString("hostName"),
                            hostProgram = obj.optString("hostProgram"),
                            maxSeats = obj.optLong("maxSeats", 5L),
                            occupiedSeats = obj.optLong("occupiedSeats", 1L),
                            participantNames = participants,
                            isJoinedByCurrentUser = obj.optBoolean("isJoinedByCurrentUser", true),
                            isActive = obj.optBoolean("isActive", true),
                            createdAt = Timestamp(obj.optLong("createdAtSec", Timestamp.now().seconds), 0),
                            updatedAt = Timestamp(obj.optLong("updatedAtSec", Timestamp.now().seconds), 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun updateAndPersistSosAlerts(alerts: List<SosAlert>) {
        val cleanList = alerts.filterNot { isLegacyDemoDocumentId(it.id) }
        localSosFlow.value = cleanList
        val storage = prefs ?: return
        runCatching {
            val arr = JSONArray()
            cleanList.forEach { a ->
                val obj = JSONObject().apply {
                    put("id", a.id)
                    put("userId", a.userId)
                    put("subject", a.subject)
                    put("questionTitle", a.questionTitle)
                    put("questionDetail", a.questionDetail)
                    put("examUrgency", a.examUrgency)
                    put("campusZone", a.campusZone)
                    put("spotReference", a.spotReference)
                    put("authorName", a.authorName)
                    put("authorProgram", a.authorProgram)
                    put("isResolved", a.isResolved)
                    put("helperNames", JSONArray(a.helperNames))
                    put("isCurrentUserHelping", a.isCurrentUserHelping)
                    put("responsesCount", a.responsesCount)
                    put("noteImageBase64", a.noteImageBase64)
                    put("createdAtSec", a.createdAt?.seconds ?: Timestamp.now().seconds)
                    put("updatedAtSec", a.updatedAt?.seconds ?: Timestamp.now().seconds)
                }
                arr.put(obj)
            }
            storage.edit().putString(KEY_SOS_ALERTS, arr.toString()).apply()
        }
    }

    private fun loadPersistedSosAlerts(): List<SosAlert> {
        val storage = prefs ?: return emptyList()
        return runCatching {
            val raw = storage.getString(KEY_SOS_ALERTS, null) ?: return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank() || isLegacyDemoDocumentId(id)) continue
                    val helpersArr = obj.optJSONArray("helperNames") ?: JSONArray()
                    val helpers = buildList {
                        for (j in 0 until helpersArr.length()) {
                            val h = helpersArr.optString(j).trim()
                            if (h.isNotEmpty()) add(h)
                        }
                    }
                    add(
                        SosAlert(
                            id = id,
                            userId = obj.optString("userId", localUserId),
                            subject = obj.optString("subject"),
                            questionTitle = obj.optString("questionTitle"),
                            questionDetail = obj.optString("questionDetail"),
                            examUrgency = obj.optString("examUrgency"),
                            campusZone = obj.optString("campusZone", CampusZone.LIBRARY.id),
                            spotReference = obj.optString("spotReference"),
                            authorName = obj.optString("authorName"),
                            authorProgram = obj.optString("authorProgram"),
                            isResolved = obj.optBoolean("isResolved", false),
                            helperNames = helpers,
                            isCurrentUserHelping = obj.optBoolean("isCurrentUserHelping", false),
                            responsesCount = obj.optLong("responsesCount", 0L),
                            noteImageBase64 = obj.optString("noteImageBase64", ""),
                            createdAt = Timestamp(obj.optLong("createdAtSec", Timestamp.now().seconds), 0),
                            updatedAt = Timestamp(obj.optLong("updatedAtSec", Timestamp.now().seconds), 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun updateAndPersistMessages(messages: List<CollaborationMessage>) {
        val cleanList = messages.filterNot {
            isLegacyDemoDocumentId(it.id) || isLegacyDemoDocumentId(it.parentId)
        }
        localMessagesFlow.value = cleanList
        val storage = prefs ?: return
        runCatching {
            val arr = JSONArray()
            cleanList.forEach { m ->
                val obj = JSONObject().apply {
                    put("id", m.id)
                    put("userId", m.userId)
                    put("parentId", m.parentId)
                    put("parentType", m.parentType)
                    put("senderName", m.senderName)
                    put("senderRole", m.senderRole)
                    put("content", m.content)
                    put("isGoingInPerson", m.isGoingInPerson)
                    put("noteImageBase64", m.noteImageBase64)
                    put("createdAtSec", m.createdAt?.seconds ?: Timestamp.now().seconds)
                    put("updatedAtSec", m.updatedAt?.seconds ?: Timestamp.now().seconds)
                }
                arr.put(obj)
            }
            storage.edit().putString(KEY_MESSAGES, arr.toString()).apply()
        }
    }

    private fun loadPersistedMessages(): List<CollaborationMessage> {
        val storage = prefs ?: return emptyList()
        return runCatching {
            val raw = storage.getString(KEY_MESSAGES, null) ?: return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val parentId = obj.optString("parentId")
                    if (id.isBlank() || isLegacyDemoDocumentId(id) || isLegacyDemoDocumentId(parentId)) continue
                    add(
                        CollaborationMessage(
                            id = id,
                            userId = obj.optString("userId", localUserId),
                            parentId = parentId,
                            parentType = obj.optString("parentType", "SOS"),
                            senderName = obj.optString("senderName"),
                            senderRole = obj.optString("senderRole"),
                            content = obj.optString("content"),
                            isGoingInPerson = obj.optBoolean("isGoingInPerson", false),
                            noteImageBase64 = obj.optString("noteImageBase64", ""),
                            createdAt = Timestamp(obj.optLong("createdAtSec", Timestamp.now().seconds), 0),
                            updatedAt = Timestamp(obj.optLong("updatedAtSec", Timestamp.now().seconds), 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun observeStudentProfile(userId: String): Flow<StudentProfile?> {
        val firestore = db
        if (useLocalStore || firestore == null) return localProfileFlow.asStateFlow()
        return callbackFlow {
            localProfileFlow.value?.let { trySend(it) }
            val path = "users/$userId"
            val registration = firestore.collection("users").document(userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        trySend(localProfileFlow.value)
                        return@addSnapshotListener
                    }
                    val remoteProfile = if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                    if (remoteProfile != null) {
                        updateAndPersistProfile(remoteProfile)
                        trySend(remoteProfile)
                    } else {
                        trySend(localProfileFlow.value)
                    }
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeStudyTables(userId: String): Flow<List<StudyTable>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localTablesFlow.asStateFlow()
        return callbackFlow {
            if (localTablesFlow.value.isNotEmpty()) {
                trySend(localTablesFlow.value)
            }
            val path = "study_tables"
            val registration = firestore.collection(path)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        trySend(localTablesFlow.value)
                        return@addSnapshotListener
                    }
                    val myName = localProfileFlow.value?.displayName.orEmpty()
                    val remoteTables = snapshot?.toObjects(
                        StudyTable::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) }
                        ?.map { table ->
                            val joinedByMe = table.userId == userId ||
                                (myName.isNotBlank() && table.participantNames.any { it.equals(myName, ignoreCase = true) })
                            table.copy(isJoinedByCurrentUser = joinedByMe)
                        } ?: emptyList()

                    val merged = (remoteTables + localTablesFlow.value)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    updateAndPersistTables(merged)
                    trySend(merged)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeSosAlerts(userId: String): Flow<List<SosAlert>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localSosFlow.asStateFlow()
        return callbackFlow {
            if (localSosFlow.value.isNotEmpty()) {
                trySend(localSosFlow.value)
            }
            val path = "sos_alerts"
            val registration = firestore.collection(path)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        trySend(localSosFlow.value)
                        return@addSnapshotListener
                    }
                    val myName = localProfileFlow.value?.displayName.orEmpty()
                    val remoteAlerts = snapshot?.toObjects(
                        SosAlert::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) }
                        ?.map { alert ->
                            val helpingByMe = myName.isNotBlank() &&
                                alert.helperNames.any { it.equals(myName, ignoreCase = true) }
                            alert.copy(isCurrentUserHelping = helpingByMe || alert.isCurrentUserHelping)
                        } ?: emptyList()

                    val merged = (remoteAlerts + localSosFlow.value)
                        .distinctBy { it.id }
                        .sortedWith(
                            compareBy<SosAlert> { it.isResolved }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                    updateAndPersistSosAlerts(merged)
                    trySend(merged)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeMessages(userId: String): Flow<List<CollaborationMessage>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localMessagesFlow.asStateFlow()
        return callbackFlow {
            if (localMessagesFlow.value.isNotEmpty()) {
                trySend(localMessagesFlow.value)
            }
            val path = "collaboration_messages"
            val registration = firestore.collection(path)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        trySend(localMessagesFlow.value)
                        return@addSnapshotListener
                    }
                    val remoteMessages = snapshot?.toObjects(
                        CollaborationMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) || isLegacyDemoDocumentId(it.parentId) }
                        ?: emptyList()

                    val merged = (remoteMessages + localMessagesFlow.value)
                        .distinctBy { it.id }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    updateAndPersistMessages(merged)
                    trySend(merged)
                }
            awaitClose { registration.remove() }
        }
    }

    suspend fun getStudyTableById(tableId: String): Result<StudyTable?> = runCatching {
        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching localTablesFlow.value.find { it.id == tableId }
        }
        val path = "study_tables/$tableId"
        try {
            val doc = firestore.collection("study_tables").document(tableId).get().await()
            doc.toObject(StudyTable::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: localTablesFlow.value.find { it.id == tableId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            localTablesFlow.value.find { it.id == tableId }
        }
    }

    suspend fun saveOrUpdateProfile(
        displayName: String,
        program: String,
        semester: Int,
        currentZone: String,
        statusMode: String,
        enrolledSubjects: List<String>,
        helpedPeersCount: Int,
        email: String = "",
        photoUrl: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val previousName = localProfileFlow.value?.displayName
        val safeName = displayName.trim().ifBlank { "Estudiante FESC" }.take(80)
        val safeEmail = email.trim().ifBlank { localProfileFlow.value?.email.orEmpty() }.take(150)
        val safePhotoUrl = photoUrl.trim().ifBlank { localProfileFlow.value?.photoUrl.orEmpty() }.take(1000)
        val safeProgram = program.trim().ifBlank { "Ingeniería de Software" }.take(80)
        val safeSemester = semester.coerceIn(1, 12)
        val safeZone = currentZone.trim().ifBlank { CampusZone.LIBRARY.id }.take(60)
        val safeStatus = statusMode.trim().ifBlank { StudentStatusMode.STUDYING.id }.take(60)
        val safeSubjects = enrolledSubjects.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10)
        val safeHelped = helpedPeersCount.coerceIn(0, 10000)

        val now = Timestamp.now()
        val updatedProfile = StudentProfile(
            id = uid,
            userId = uid,
            displayName = safeName,
            email = safeEmail,
            photoUrl = safePhotoUrl,
            program = safeProgram,
            semester = safeSemester.toLong(),
            currentZone = safeZone,
            statusMode = safeStatus,
            enrolledSubjects = safeSubjects,
            helpedPeersCount = safeHelped.toLong(),
            createdAt = localProfileFlow.value?.createdAt ?: now,
            updatedAt = now
        )
        updateAndPersistProfile(updatedProfile)

        // Also update the user's display name on any local tables or SOS alerts they authored
        if (!previousName.isNullOrBlank() && previousName != safeName) {
            val updatedTables = localTablesFlow.value.map { table ->
                if (table.userId == uid || table.hostName == previousName) {
                    table.copy(
                        hostName = safeName,
                        participantNames = table.participantNames.map { if (it == previousName) safeName else it }
                    )
                } else {
                    table
                }
            }
            updateAndPersistTables(updatedTables)

            val updatedAlerts = localSosFlow.value.map { alert ->
                if (alert.userId == uid || alert.authorName == previousName) {
                    alert.copy(authorName = safeName)
                } else {
                    alert
                }
            }
            updateAndPersistSosAlerts(updatedAlerts)
        }

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching
        }

        val docRef = firestore.collection("users").document(uid)
        try {
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail.isNotEmpty()) put("email", safeEmail)
                    if (safePhotoUrl.isNotEmpty()) put("photoUrl", safePhotoUrl)
                    put("program", safeProgram)
                    put("semester", safeSemester)
                    put("currentZone", safeZone)
                    put("statusMode", safeStatus)
                    put("enrolledSubjects", safeSubjects)
                    put("helpedPeersCount", safeHelped)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safeEmail.isNotEmpty()) put("email", safeEmail)
                    if (safePhotoUrl.isNotEmpty()) put("photoUrl", safePhotoUrl)
                    put("program", safeProgram)
                    put("semester", safeSemester)
                    put("currentZone", safeZone)
                    put("statusMode", safeStatus)
                    put("enrolledSubjects", safeSubjects)
                    put("helpedPeersCount", safeHelped)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
        }
    }

    suspend fun createStudyTable(
        subject: String,
        topic: String,
        campusZone: String,
        spotReference: String,
        studyVibe: String,
        hostName: String,
        hostProgram: String,
        maxSeats: Int
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docId = "table_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val cleanHost = hostName.trim().ifBlank { "Estudiante FESC" }.take(80)
        val cleanProgram = hostProgram.trim().ifBlank { "Ingeniería de Software" }.take(80)
        val cleanMaxSeats = maxSeats.coerceIn(2, 12)

        val now = Timestamp.now()
        val newTable = StudyTable(
            id = docId,
            userId = uid,
            subject = subject.trim().take(100),
            topic = topic.trim().take(200),
            campusZone = campusZone.trim().take(50),
            spotReference = spotReference.trim().take(120),
            studyVibe = studyVibe.trim().take(60),
            hostName = cleanHost,
            hostProgram = cleanProgram,
            maxSeats = cleanMaxSeats.toLong(),
            occupiedSeats = 1L,
            participantNames = listOf(cleanHost),
            isJoinedByCurrentUser = true,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
        updateAndPersistTables(listOf(newTable) + localTablesFlow.value)

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching docId
        }

        val docRef = firestore.collection("study_tables").document(docId)
        val payload = mapOf(
            "userId" to uid,
            "subject" to subject.trim().take(100),
            "topic" to topic.trim().take(200),
            "campusZone" to campusZone.trim().take(50),
            "spotReference" to spotReference.trim().take(120),
            "studyVibe" to studyVibe.trim().take(60),
            "hostName" to cleanHost,
            "hostProgram" to cleanProgram,
            "maxSeats" to cleanMaxSeats,
            "occupiedSeats" to 1,
            "participantNames" to listOf(cleanHost),
            "isJoinedByCurrentUser" to true,
            "isActive" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            docId
        }
    }

    suspend fun toggleJoinStudyTable(
        table: StudyTable,
        studentName: String
    ): Result<Boolean> = runCatching {
        requireUserId()
        require(table.id.isNotBlank()) { "El ID de la mesa no puede estar vacío." }
        val cleanStudent = studentName.trim().ifBlank { "Tú (FESC)" }.take(80)

        val joining = !table.isJoinedByCurrentUser
        val updatedParticipants = if (joining) {
            (table.participantNames + cleanStudent).distinct().take(table.maxSeats.toInt())
        } else {
            val filtered = table.participantNames.filterNot {
                it.equals(cleanStudent, ignoreCase = true) || it.startsWith("Tú")
            }
            if (filtered.isEmpty()) listOf(table.hostName.ifBlank { "Anfitrión FESC" }) else filtered
        }
        val newOccupied = updatedParticipants.size.coerceIn(1, table.maxSeats.toInt())

        updateAndPersistTables(
            localTablesFlow.value.map { existing ->
                if (existing.id == table.id) {
                    existing.copy(
                        occupiedSeats = newOccupied.toLong(),
                        participantNames = updatedParticipants,
                        isJoinedByCurrentUser = joining,
                        updatedAt = Timestamp.now()
                    )
                } else {
                    existing
                }
            }
        )

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching joining
        }

        val docRef = firestore.collection("study_tables").document(table.id)
        val updateMap = mapOf(
            "occupiedSeats" to newOccupied,
            "participantNames" to updatedParticipants,
            "isJoinedByCurrentUser" to joining,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updateMap).await()
            joining
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            joining
        }
    }

    suspend fun deleteStudyTable(tableId: String): Result<Unit> = runCatching {
        requireUserId()
        updateAndPersistTables(localTablesFlow.value.filterNot { it.id == tableId })
        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching
        }
        val docRef = firestore.collection("study_tables").document(tableId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
        }
    }

    suspend fun createSosAlert(
        subject: String,
        questionTitle: String,
        questionDetail: String,
        examUrgency: String,
        campusZone: String,
        spotReference: String,
        authorName: String,
        authorProgram: String,
        noteImageBase64: String = ""
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docId = "sos_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val cleanAuthor = authorName.trim().ifBlank { "Estudiante FESC" }.take(80)
        val cleanProgram = authorProgram.trim().ifBlank { "Ingeniería de Software" }.take(80)
        val cleanNoteImage = noteImageBase64.trim().take(500_000)

        val now = Timestamp.now()
        val newAlert = SosAlert(
            id = docId,
            userId = uid,
            subject = subject.trim().take(100),
            questionTitle = questionTitle.trim().take(140),
            questionDetail = questionDetail.trim().take(500),
            examUrgency = examUrgency.trim().take(60),
            campusZone = campusZone.trim().take(50),
            spotReference = spotReference.trim().take(120),
            authorName = cleanAuthor,
            authorProgram = cleanProgram,
            isResolved = false,
            helperNames = emptyList(),
            isCurrentUserHelping = false,
            responsesCount = 0L,
            noteImageBase64 = cleanNoteImage,
            createdAt = now,
            updatedAt = now
        )
        updateAndPersistSosAlerts(listOf(newAlert) + localSosFlow.value)

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching docId
        }

        val docRef = firestore.collection("sos_alerts").document(docId)
        val payload = buildMap<String, Any> {
            put("userId", uid)
            put("subject", subject.trim().take(100))
            put("questionTitle", questionTitle.trim().take(140))
            put("questionDetail", questionDetail.trim().take(500))
            put("examUrgency", examUrgency.trim().take(60))
            put("campusZone", campusZone.trim().take(50))
            put("spotReference", spotReference.trim().take(120))
            put("authorName", cleanAuthor)
            put("authorProgram", cleanProgram)
            put("isResolved", false)
            put("helperNames", emptyList<String>())
            put("isCurrentUserHelping", false)
            put("responsesCount", 0)
            if (cleanNoteImage.isNotEmpty()) {
                put("noteImageBase64", cleanNoteImage)
            }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        try {
            docRef.set(payload).await()
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            docId
        }
    }

    suspend fun offerHelpOnSos(
        alert: SosAlert,
        helperName: String,
        helperProgram: String,
        customMessage: String? = null
    ): Result<Unit> = runCatching {
        requireUserId()
        require(alert.id.isNotBlank()) { "El ID de la alerta SOS no puede estar vacío." }
        val cleanHelper = helperName.trim().ifBlank { "Mentor FESC" }.take(80)
        val updatedHelpers = (alert.helperNames + cleanHelper).distinct().take(10)
        val newResponsesCount = (alert.responsesCount.toInt() + 1).coerceIn(0, 1000)
        val msgText = customMessage?.trim()?.takeIf { it.isNotEmpty() }
            ?: "¡Voy en camino a ${alert.spotReference} (${CampusZone.fromId(alert.campusZone).shortName}) para explicarte paso a paso!"

        updateAndPersistSosAlerts(
            localSosFlow.value.map { existing ->
                if (existing.id == alert.id) {
                    existing.copy(
                        helperNames = updatedHelpers,
                        isCurrentUserHelping = true,
                        responsesCount = newResponsesCount.toLong(),
                        updatedAt = Timestamp.now()
                    )
                } else {
                    existing
                }
            }
        )

        val firestore = db
        if (useLocalStore || firestore == null) {
            postCollaborationMessage(
                parentId = alert.id,
                parentType = "SOS",
                senderName = cleanHelper,
                senderRole = helperProgram.ifBlank { "Mentor Par FESC" },
                content = msgText,
                isGoingInPerson = true
            ).getOrThrow()
            return@runCatching
        }

        val docRef = firestore.collection("sos_alerts").document(alert.id)
        try {
            docRef.update(
                mapOf(
                    "helperNames" to updatedHelpers,
                    "isCurrentUserHelping" to true,
                    "responsesCount" to newResponsesCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }

        postCollaborationMessage(
            parentId = alert.id,
            parentType = "SOS",
            senderName = cleanHelper,
            senderRole = helperProgram.ifBlank { "Mentor Par FESC" },
            content = msgText,
            isGoingInPerson = true
        ).getOrThrow()
    }

    suspend fun toggleSosResolved(alert: SosAlert): Result<Boolean> = runCatching {
        requireUserId()
        val newResolved = !alert.isResolved
        updateAndPersistSosAlerts(
            localSosFlow.value.map { existing ->
                if (existing.id == alert.id) {
                    existing.copy(isResolved = newResolved, updatedAt = Timestamp.now())
                } else {
                    existing
                }
            }
        )

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching newResolved
        }

        val docRef = firestore.collection("sos_alerts").document(alert.id)
        try {
            docRef.update(
                mapOf(
                    "isResolved" to newResolved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            newResolved
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            newResolved
        }
    }

    suspend fun postCollaborationMessage(
        parentId: String,
        parentType: String,
        senderName: String,
        senderRole: String,
        content: String,
        isGoingInPerson: Boolean = false,
        noteImageBase64: String = ""
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val cleanType = if (parentType == "SOS") "SOS" else "TABLE"
        val cleanSender = senderName.trim().ifBlank { "Estudiante FESC" }.take(80)
        val cleanRole = senderRole.trim().ifBlank { "Par Académico" }.take(60)
        val cleanNoteImage = noteImageBase64.trim().take(500_000)
        val cleanContent = content.trim().ifBlank {
            if (cleanNoteImage.isNotEmpty()) "Adjuntó una foto de apuntes para la explicación." else "Mensaje de apoyo"
        }.take(500)

        val now = Timestamp.now()
        val newMessage = CollaborationMessage(
            id = msgId,
            userId = uid,
            parentId = parentId.trim().take(128),
            parentType = cleanType,
            senderName = cleanSender,
            senderRole = cleanRole,
            content = cleanContent,
            isGoingInPerson = isGoingInPerson,
            noteImageBase64 = cleanNoteImage,
            createdAt = now,
            updatedAt = now
        )
        updateAndPersistMessages(localMessagesFlow.value + newMessage)
        if (cleanType == "SOS") {
            val totalForSos = localMessagesFlow.value.count { it.parentId == parentId }
            updateAndPersistSosAlerts(
                localSosFlow.value.map { existing ->
                    if (existing.id == parentId) {
                        existing.copy(responsesCount = totalForSos.toLong(), updatedAt = now)
                    } else {
                        existing
                    }
                }
            )
        }

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching msgId
        }

        val docRef = firestore.collection("collaboration_messages").document(msgId)
        val payload = buildMap<String, Any> {
            put("userId", uid)
            put("parentId", parentId.trim().take(128))
            put("parentType", cleanType)
            put("senderName", cleanSender)
            put("senderRole", cleanRole)
            put("content", cleanContent)
            put("isGoingInPerson", isGoingInPerson)
            if (cleanNoteImage.isNotEmpty()) {
                put("noteImageBase64", cleanNoteImage)
            }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        try {
            docRef.set(payload).await()
            msgId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            msgId
        }
    }

    private fun isLegacyDemoDocumentId(id: String): Boolean {
        return LEGACY_DEMO_SUFFIXES.any { suffix -> id.endsWith(suffix) }
    }

    suspend fun purgeLegacyDemoData(): Result<Unit> = runCatching {
        awaitInitialLoad()
        val currentTables = localTablesFlow.value
        val filteredTables = currentTables.filterNot { isLegacyDemoDocumentId(it.id) }
        if (filteredTables.size != currentTables.size) {
            updateAndPersistTables(filteredTables)
        }

        val currentAlerts = localSosFlow.value
        val filteredAlerts = currentAlerts.filterNot { isLegacyDemoDocumentId(it.id) }
        if (filteredAlerts.size != currentAlerts.size) {
            updateAndPersistSosAlerts(filteredAlerts)
        }

        val currentMessages = localMessagesFlow.value
        val filteredMessages = currentMessages.filterNot {
            isLegacyDemoDocumentId(it.id) || isLegacyDemoDocumentId(it.parentId)
        }
        if (filteredMessages.size != currentMessages.size) {
            updateAndPersistMessages(filteredMessages)
        }

        val firestore = db
        if (useLocalStore || firestore == null) {
            return@runCatching
        }

        val uid = auth?.currentUser?.uid ?: return@runCatching
        val legacyTableIds = listOf(
            "table_fesc_calc_lib",
            "table_fesc_algo_labs",
            "table_fesc_fin_cub",
            "table_fesc_ux_plaza",
            "table_fesc_stat_cafe"
        )
        val legacySosIds = listOf(
            "sos_fesc_calc_1",
            "sos_fesc_poo_2",
            "sos_fesc_fin_3"
        )

        for (tableSuffix in legacyTableIds) {
            runCatching {
                firestore.collection("study_tables").document("${uid}_$tableSuffix").delete().await()
            }
        }
        for (sosSuffix in legacySosIds) {
            runCatching {
                firestore.collection("sos_alerts").document("${uid}_$sosSuffix").delete().await()
            }
        }
        runCatching {
            firestore.collection("collaboration_messages").document("${uid}_msg_init_1").delete().await()
        }
    }

    private companion object {
        const val PREFS_NAME = "fesc_synapse_persistent_data_v1"
        const val KEY_PROFILE = "student_profile"
        const val KEY_LAST_ACTIVE_PROFILE = "last_active_student_profile"
        const val KEY_TABLES = "study_tables_list"
        const val KEY_SOS_ALERTS = "sos_alerts_list"
        const val KEY_MESSAGES = "collaboration_messages_list"

        val LEGACY_DEMO_SUFFIXES = listOf(
            "_table_fesc_calc_lib",
            "_table_fesc_algo_labs",
            "_table_fesc_fin_cub",
            "_table_fesc_ux_plaza",
            "_table_fesc_stat_cafe",
            "_sos_fesc_calc_1",
            "_sos_fesc_poo_2",
            "_sos_fesc_fin_3",
            "_msg_init_1"
        )
    }
}
