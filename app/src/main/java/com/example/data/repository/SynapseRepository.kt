package com.example.data.repository

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class SynapseRepository(
    private val db: FirebaseFirestore?,
    private val isLocalSession: Boolean = false,
    private val localUserId: String = "local_student_fesc"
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
        isLocalSession = false
    )

    private val useLocalStore: Boolean
        get() = isLocalSession || db == null

    private val auth: FirebaseAuth?
        get() = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    private val localProfileFlow = MutableStateFlow<StudentProfile?>(null)
    private val localTablesFlow = MutableStateFlow<List<StudyTable>>(emptyList())
    private val localSosFlow = MutableStateFlow<List<SosAlert>>(emptyList())
    private val localMessagesFlow = MutableStateFlow<List<CollaborationMessage>>(emptyList())

    private fun requireUserId(): String {
        if (useLocalStore) return localUserId
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de usar FESC Synapse.")
    }

    fun observeStudentProfile(userId: String): Flow<StudentProfile?> {
        val firestore = db
        if (useLocalStore || firestore == null) return localProfileFlow.asStateFlow()
        return callbackFlow {
            val path = "users/$userId"
            val registration = firestore.collection("users").document(userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val profile = if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                    trySend(profile)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeStudyTables(userId: String): Flow<List<StudyTable>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localTablesFlow.asStateFlow()
        return callbackFlow {
            val path = "study_tables"
            val registration = firestore.collection(path)
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val tables = snapshot?.toObjects(
                        StudyTable::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) }
                        ?.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } ?: emptyList()
                    trySend(tables)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeSosAlerts(userId: String): Flow<List<SosAlert>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localSosFlow.asStateFlow()
        return callbackFlow {
            val path = "sos_alerts"
            val registration = firestore.collection(path)
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val alerts = snapshot?.toObjects(
                        SosAlert::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) }
                        ?.sortedWith(
                            compareBy<SosAlert> { it.isResolved }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        ) ?: emptyList()
                    trySend(alerts)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeMessages(userId: String): Flow<List<CollaborationMessage>> {
        val firestore = db
        if (useLocalStore || firestore == null) return localMessagesFlow.asStateFlow()
        return callbackFlow {
            val path = "collaboration_messages"
            val registration = firestore.collection(path)
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val messages = snapshot?.toObjects(
                        CollaborationMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.filterNot { isLegacyDemoDocumentId(it.id) || isLegacyDemoDocumentId(it.parentId) }
                        ?.sortedBy { it.createdAt ?: Timestamp(0, 0) } ?: emptyList()
                    trySend(messages)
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    suspend fun saveOrUpdateProfile(
        displayName: String,
        program: String,
        semester: Int,
        currentZone: String,
        statusMode: String,
        enrolledSubjects: List<String>,
        helpedPeersCount: Int
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val safeName = displayName.trim().ifBlank { "Estudiante FESC" }.take(80)
        val safeProgram = program.trim().ifBlank { "Ingeniería de Software" }.take(80)
        val safeSemester = semester.coerceIn(1, 12)
        val safeZone = currentZone.trim().ifBlank { CampusZone.LIBRARY.id }.take(60)
        val safeStatus = statusMode.trim().ifBlank { StudentStatusMode.STUDYING.id }.take(60)
        val safeSubjects = enrolledSubjects.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10)
        val safeHelped = helpedPeersCount.coerceIn(0, 10000)

        val firestore = db
        if (useLocalStore || firestore == null) {
            val now = Timestamp.now()
            localProfileFlow.value = StudentProfile(
                id = uid,
                userId = uid,
                displayName = safeName,
                program = safeProgram,
                semester = safeSemester.toLong(),
                currentZone = safeZone,
                statusMode = safeStatus,
                enrolledSubjects = safeSubjects,
                helpedPeersCount = safeHelped.toLong(),
                createdAt = localProfileFlow.value?.createdAt ?: now,
                updatedAt = now
            )
            return@runCatching
        }

        val docRef = firestore.collection("users").document(uid)
        try {
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "program" to safeProgram,
                    "semester" to safeSemester,
                    "currentZone" to safeZone,
                    "statusMode" to safeStatus,
                    "enrolledSubjects" to safeSubjects,
                    "helpedPeersCount" to safeHelped,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "program" to safeProgram,
                    "semester" to safeSemester,
                    "currentZone" to safeZone,
                    "statusMode" to safeStatus,
                    "enrolledSubjects" to safeSubjects,
                    "helpedPeersCount" to safeHelped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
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

        val firestore = db
        if (useLocalStore || firestore == null) {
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
            localTablesFlow.value = listOf(newTable) + localTablesFlow.value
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
            throw e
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

        val firestore = db
        if (useLocalStore || firestore == null) {
            localTablesFlow.value = localTablesFlow.value.map { existing ->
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
            throw e
        }
    }

    suspend fun deleteStudyTable(tableId: String): Result<Unit> = runCatching {
        requireUserId()
        val firestore = db
        if (useLocalStore || firestore == null) {
            localTablesFlow.value = localTablesFlow.value.filterNot { it.id == tableId }
            return@runCatching
        }
        val docRef = firestore.collection("study_tables").document(tableId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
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

        val firestore = db
        if (useLocalStore || firestore == null) {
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
            localSosFlow.value = listOf(newAlert) + localSosFlow.value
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
            throw e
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

        val firestore = db
        if (useLocalStore || firestore == null) {
            localSosFlow.value = localSosFlow.value.map { existing ->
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

            postCollaborationMessage(
                parentId = alert.id,
                parentType = "SOS",
                senderName = cleanHelper,
                senderRole = helperProgram.ifBlank { "Mentor Par FESC" },
                content = msgText,
                isGoingInPerson = true
            ).getOrThrow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun toggleSosResolved(alert: SosAlert): Result<Boolean> = runCatching {
        requireUserId()
        val newResolved = !alert.isResolved
        val firestore = db
        if (useLocalStore || firestore == null) {
            localSosFlow.value = localSosFlow.value.map { existing ->
                if (existing.id == alert.id) {
                    existing.copy(isResolved = newResolved, updatedAt = Timestamp.now())
                } else {
                    existing
                }
            }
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
            throw e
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

        val firestore = db
        if (useLocalStore || firestore == null) {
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
            localMessagesFlow.value = localMessagesFlow.value + newMessage
            if (cleanType == "SOS") {
                val totalForSos = localMessagesFlow.value.count { it.parentId == parentId }
                localSosFlow.value = localSosFlow.value.map { existing ->
                    if (existing.id == parentId) {
                        existing.copy(responsesCount = totalForSos.toLong(), updatedAt = now)
                    } else {
                        existing
                    }
                }
            }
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
            throw e
        }
    }

    private fun isLegacyDemoDocumentId(id: String): Boolean {
        return LEGACY_DEMO_SUFFIXES.any { suffix -> id.endsWith(suffix) }
    }

    suspend fun purgeLegacyDemoData(): Result<Unit> = runCatching {
        val firestore = db
        if (useLocalStore || firestore == null) {
            localTablesFlow.value = localTablesFlow.value.filterNot { isLegacyDemoDocumentId(it.id) }
            localSosFlow.value = localSosFlow.value.filterNot { isLegacyDemoDocumentId(it.id) }
            localMessagesFlow.value = localMessagesFlow.value.filterNot {
                isLegacyDemoDocumentId(it.id) || isLegacyDemoDocumentId(it.parentId)
            }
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
