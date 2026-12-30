package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TimesheetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : TimesheetDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập Google trước khi truy cập dữ liệu.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Phiên đăng nhập đã thay đổi." }
        }
        return uid
    }

    override fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot -> snapshot.toUserSettings() ?: UserSettings(userId = uid) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeProjects(userId: String): Flow<List<Project>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents
                        .mapNotNull { it.toProject() }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeSharedBoard(shareCode: String): Flow<SharedBoard?> = flow {
        val uid = requireUserId()
        val normalizedCode = shareCode.trim().uppercase()
        require(normalizedCode.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            "Mã chia sẻ không hợp lệ."
        }
        val path = "shared_boards/$normalizedCode"
        emitAll(
            db.collection("shared_boards").document(normalizedCode)
                .snapshots()
                .map { snapshot -> snapshot.toSharedBoard() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun getSharedBoardOnce(shareCode: String): Result<SharedBoard?> {
        val normalizedCode = shareCode.trim().uppercase()
        val path = "shared_boards/$normalizedCode"
        return try {
            requireUserId()
            require(normalizedCode.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                "Mã chia sẻ chỉ được chứa chữ cái, số và dấu gạch ngang."
            }
            val snap = db.collection("shared_boards").document(normalizedCode).get().await()
            Result.success(snap.toSharedBoard())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun ensureInitialWorkspace(userId: String): Result<Unit> {
        val settingsPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "hoursPerDay" to 8.0,
                    "otMultiplier" to 1.0,
                    "viewMode" to "table",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(settingsPayload).await()
            }

            val projectsSnap = userRef.collection("projects").limit(1).get().await()
            if (projectsSnap.isEmpty) {
                val firstWeekId = "week-1"
                val starterWeek = WeekSheet(
                    weekId = firstWeekId,
                    name = "TUẦN 1",
                    workers = createStarterWorkers("starter")
                )
                val projRef = userRef.collection("projects").document("proj-1")
                val projPayload = mapOf(
                    "userId" to uid,
                    "name" to "Công trình Tân Phú",
                    "note" to "Dự án công trình mẫu — nhấn vào để chấm công theo tuần",
                    "activeWeekId" to firstWeekId,
                    "weeks" to listOf(starterWeek.toFirestoreMap()),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                projRef.set(projPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, settingsPath)
            Result.failure(e)
        }
    }

    override suspend fun saveSettings(
        userId: String,
        hoursPerDay: Double,
        otMultiplier: Double,
        viewMode: String,
        allProjectsShareCode: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeHpd = hoursPerDay.coerceIn(1.0, 24.0)
            val safeMult = otMultiplier.coerceIn(0.5, 5.0)
            val safeView = if (viewMode == "cards") "cards" else "table"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "hoursPerDay" to safeHpd,
                    "otMultiplier" to safeMult,
                    "viewMode" to safeView,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!allProjectsShareCode.isNullOrBlank()) {
                    payload["allProjectsShareCode"] = allProjectsShareCode.trim().take(32)
                }
                @Suppress("UNCHECKED_CAST")
                docRef.set(payload.filterValues { it != null } as Map<String, Any>).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "hoursPerDay" to safeHpd,
                    "otMultiplier" to safeMult,
                    "viewMode" to safeView,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!allProjectsShareCode.isNullOrBlank()) {
                    updates["allProjectsShareCode"] = allProjectsShareCode.trim().take(32)
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun createProject(
        userId: String,
        name: String,
        note: String
    ): Result<String> {
        val basePath = "users/$userId/projects"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Vui lòng nhập tên dự án công trình." }
            val cleanNote = note.trim().take(300)
            val projectId = "proj-${System.currentTimeMillis()}"
            val weekId = "week-${System.currentTimeMillis()}"
            val starterWeek = WeekSheet(
                weekId = weekId,
                name = "TUẦN 1",
                workers = createStarterWorkers(System.currentTimeMillis().toString().takeLast(5))
            )
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "note" to cleanNote,
                "activeWeekId" to weekId,
                "weeks" to listOf(starterWeek.toFirestoreMap()),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .set(payload)
                .await()
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, basePath)
            Result.failure(e)
        }
    }

    override suspend fun updateProject(
        userId: String,
        project: Project
    ): Result<Unit> {
        val path = "users/$userId/projects/${project.id}"
        return try {
            val uid = requireUserId(userId)
            require(project.id.isNotBlank()) { "Mã dự án không hợp lệ." }
            val cleanName = project.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Tên dự án không được để trống." }
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "note" to project.note.trim().take(300),
                "activeWeekId" to project.activeWeekId.take(64),
                "weeks" to project.weeks.take(60).map { it.toFirestoreMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (project.shareCode.isNotBlank()) {
                updates["shareCode"] = project.shareCode.trim().take(32)
            }
            db.collection("users").document(uid)
                .collection("projects").document(project.id)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(
        userId: String,
        project: Project
    ): Result<Unit> {
        val path = "users/$userId/projects/${project.id}"
        return try {
            val uid = requireUserId(userId)
            require(project.id.isNotBlank()) { "Mã dự án không hợp lệ." }
            db.collection("users").document(uid)
                .collection("projects").document(project.id)
                .delete()
                .await()
            if (project.shareCode.isNotBlank()) {
                runCatching {
                    db.collection("shared_boards").document(project.shareCode).delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Always saves (creates or updates) a persistent Read-Only snapshot in Firestore
     * at /shared_boards/{shareCode} so recipients via Zalo can always view it without edit rights.
     */
    override suspend fun publishSharedBoard(
        userId: String,
        ownerName: String,
        scopeType: String,
        scopeTitle: String,
        existingShareCode: String?,
        settings: UserSettings,
        projectsToPublish: List<Project>
    ): Result<String> {
        val shareCode = existingShareCode?.trim()?.uppercase()?.takeIf {
            it.matches(Regex("^[a-zA-Z0-9_\\-]{4,32}$"))
        } ?: generateShareCode()
        val path = "shared_boards/$shareCode"
        return try {
            val uid = requireUserId(userId)
            val safeOwnerName = ownerName.trim().ifBlank { APP_AUTHOR_NAME }.take(100)
            val safeScopeType = if (scopeType == "all") "all" else "project"
            val safeScopeTitle = scopeTitle.trim().ifBlank { "Bảng chấm công" }.take(150)
            val projectSnapshots = projectsToPublish.take(30).map { it.toSnapshotMap() }

            val docRef = db.collection("shared_boards").document(shareCode)
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val createPayload = mapOf(
                    "ownerId" to uid,
                    "ownerName" to safeOwnerName,
                    "scopeType" to safeScopeType,
                    "scopeTitle" to safeScopeTitle,
                    "hoursPerDay" to settings.hoursPerDay.coerceIn(1.0, 24.0),
                    "otMultiplier" to settings.otMultiplier.coerceIn(0.5, 5.0),
                    "projects" to projectSnapshots,
                    "readOnly" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "ownerName" to safeOwnerName,
                    "scopeType" to safeScopeType,
                    "scopeTitle" to safeScopeTitle,
                    "hoursPerDay" to settings.hoursPerDay.coerceIn(1.0, 24.0),
                    "otMultiplier" to settings.otMultiplier.coerceIn(0.5, 5.0),
                    "projects" to projectSnapshots,
                    "readOnly" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }

            // Persist the permanent share code back to the project or user settings so future edits auto-sync
            if (safeScopeType == "project" && projectsToPublish.size == 1) {
                val targetProj = projectsToPublish.first()
                if (targetProj.shareCode != shareCode) {
                    db.collection("users").document(uid)
                        .collection("projects").document(targetProj.id)
                        .update(
                            mapOf(
                                "shareCode" to shareCode,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            } else if (safeScopeType == "all" && settings.allProjectsShareCode != shareCode) {
                saveSettings(
                    userId = uid,
                    hoursPerDay = settings.hoursPerDay,
                    otMultiplier = settings.otMultiplier,
                    viewMode = settings.viewMode,
                    allProjectsShareCode = shareCode
                )
            }

            Result.success(shareCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun restoreWorkspace(
        userId: String,
        settings: UserSettings,
        projects: List<Project>,
        replaceExisting: Boolean
    ): Result<Int> {
        val basePath = "users/$userId/projects"
        return try {
            val uid = requireUserId(userId)
            saveSettings(
                userId = uid,
                hoursPerDay = settings.hoursPerDay,
                otMultiplier = settings.otMultiplier,
                viewMode = settings.viewMode,
                allProjectsShareCode = settings.allProjectsShareCode.ifBlank { null }
            )

            val projCollection = db.collection("users").document(uid).collection("projects")
            val existingDocs = projCollection.get().await().documents
            val existingIds = existingDocs.map { it.id }.toSet()

            if (replaceExisting && projects.isNotEmpty()) {
                val incomingIds = projects.map { it.id }.toSet()
                existingDocs.forEach { doc ->
                    if (doc.id !in incomingIds) {
                        projCollection.document(doc.id).delete().await()
                    }
                }
            }

            var restoredCount = 0
            projects.take(60).forEachIndexed { idx, proj ->
                val safeWeeks = proj.weeks.take(60).ifEmpty { listOf(WeekSheet(weekId = "week-1", name = "TUẦN 1")) }
                val safeActive = proj.activeWeekId.takeIf { id -> safeWeeks.any { it.weekId == id } }
                    ?: safeWeeks.first().weekId
                val baseId = proj.id.trim().ifBlank { "proj-restored-${System.currentTimeMillis()}-$idx" }
                val targetId = if (!replaceExisting && baseId in existingIds) {
                    "$baseId-bk-${System.currentTimeMillis().toString().takeLast(4)}"
                } else {
                    baseId
                }
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to proj.name.trim().ifBlank { "Công trình ${idx + 1}" }.take(120),
                    "note" to proj.note.trim().take(300),
                    "activeWeekId" to safeActive.take(64),
                    "weeks" to safeWeeks.map { it.toFirestoreMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (proj.shareCode.isNotBlank()) {
                    payload["shareCode"] = proj.shareCode.trim().take(32)
                }
                projCollection.document(targetId).set(payload).await()
                restoredCount++
            }
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }
}
