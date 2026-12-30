package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

/**
 * Persistent on-device JSON storage fallback used when the APK is built without google-services.json
 * (e.g., standalone GitHub Actions APK). Guarantees zero launch crash and full offline persistence
 * for projects, weeks, attendance, calculation settings, and saved Read-Only Zalo share snapshots.
 */
class LocalTimesheetDataSource(
    context: Context
) : TimesheetDataSource {

    private val storageFile = File(context.applicationContext.filesDir, "bang_cham_cong_store_v1.json")
    private val mutex = Mutex()

    private data class StoreSnapshot(
        val settings: UserSettings = UserSettings(userId = LOCAL_USER_ID),
        val projects: List<Project> = emptyList(),
        val sharedBoards: Map<String, SharedBoard> = emptyMap()
    )

    private val storeFlow = MutableStateFlow(loadFromDisk())

    override fun observeSettings(userId: String): Flow<UserSettings> =
        storeFlow.map { it.settings }

    override fun observeProjects(userId: String): Flow<List<Project>> =
        storeFlow.map { it.projects }

    override fun observeSharedBoard(shareCode: String): Flow<SharedBoard?> {
        val code = shareCode.trim().uppercase()
        return storeFlow.map { it.sharedBoards[code] }
    }

    override suspend fun getSharedBoardOnce(shareCode: String): Result<SharedBoard?> {
        val code = shareCode.trim().uppercase()
        return Result.success(storeFlow.value.sharedBoards[code])
    }

    override suspend fun ensureInitialWorkspace(userId: String): Result<Unit> = mutex.withLock {
        val current = storeFlow.value
        if (current.projects.isNotEmpty()) {
            return Result.success(Unit)
        }
        val now = Timestamp.now()
        val firstWeekId = "week-1"
        val starterWeek = WeekSheet(
            weekId = firstWeekId,
            name = "TUẦN 1",
            workers = createStarterWorkers("starter")
        )
        val starterProject = Project(
            id = "proj-1",
            userId = userId,
            name = "Công trình Tân Phú",
            note = "Dự án công trình mẫu — nhấn vào để chấm công theo tuần",
            activeWeekId = firstWeekId,
            weeks = listOf(starterWeek),
            createdAt = now,
            updatedAt = now
        )
        val updated = current.copy(
            settings = current.settings.copy(userId = userId, createdAt = current.settings.createdAt ?: now, updatedAt = now),
            projects = listOf(starterProject)
        )
        commit(updated)
        Result.success(Unit)
    }

    override suspend fun saveSettings(
        userId: String,
        hoursPerDay: Double,
        otMultiplier: Double,
        viewMode: String,
        allProjectsShareCode: String?
    ): Result<Unit> = mutex.withLock {
        val current = storeFlow.value
        val now = Timestamp.now()
        val nextSettings = current.settings.copy(
            userId = userId,
            hoursPerDay = hoursPerDay.coerceIn(1.0, 24.0),
            otMultiplier = otMultiplier.coerceIn(0.5, 5.0),
            viewMode = if (viewMode == "cards") "cards" else "table",
            allProjectsShareCode = allProjectsShareCode?.trim()?.take(32)
                ?: current.settings.allProjectsShareCode,
            updatedAt = now
        )
        commit(current.copy(settings = nextSettings))
        Result.success(Unit)
    }

    override suspend fun createProject(
        userId: String,
        name: String,
        note: String
    ): Result<String> = mutex.withLock {
        val cleanName = name.trim().take(120)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập tên dự án công trình."))
        }
        val ts = System.currentTimeMillis()
        val now = Timestamp.now()
        val projectId = "proj-$ts"
        val weekId = "week-$ts"
        val starterWeek = WeekSheet(
            weekId = weekId,
            name = "TUẦN 1",
            workers = createStarterWorkers(ts.toString().takeLast(5))
        )
        val newProj = Project(
            id = projectId,
            userId = userId,
            name = cleanName,
            note = note.trim().take(300),
            activeWeekId = weekId,
            weeks = listOf(starterWeek),
            createdAt = now,
            updatedAt = now
        )
        val current = storeFlow.value
        commit(current.copy(projects = current.projects + newProj))
        Result.success(projectId)
    }

    override suspend fun updateProject(
        userId: String,
        project: Project
    ): Result<Unit> = mutex.withLock {
        val cleanName = project.name.trim().take(120)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tên dự án không được để trống."))
        }
        val now = Timestamp.now()
        val sanitized = project.copy(
            name = cleanName,
            note = project.note.trim().take(300),
            activeWeekId = project.activeWeekId.take(64),
            weeks = project.weeks.take(60),
            updatedAt = now
        )
        val current = storeFlow.value
        val nextProjects = current.projects.map { if (it.id == sanitized.id) sanitized else it }
        commit(current.copy(projects = nextProjects))
        Result.success(Unit)
    }

    override suspend fun deleteProject(
        userId: String,
        project: Project
    ): Result<Unit> = mutex.withLock {
        val current = storeFlow.value
        val nextProjects = current.projects.filter { it.id != project.id }
        val nextShared = if (project.shareCode.isNotBlank()) {
            current.sharedBoards - project.shareCode
        } else {
            current.sharedBoards
        }
        commit(current.copy(projects = nextProjects, sharedBoards = nextShared))
        Result.success(Unit)
    }

    override suspend fun publishSharedBoard(
        userId: String,
        ownerName: String,
        scopeType: String,
        scopeTitle: String,
        existingShareCode: String?,
        settings: UserSettings,
        projectsToPublish: List<Project>
    ): Result<String> = mutex.withLock {
        val shareCode = existingShareCode?.trim()?.uppercase()?.takeIf {
            it.matches(Regex("^[a-zA-Z0-9_\\-]{4,32}$"))
        } ?: generateShareCode()
        val now = Timestamp.now()
        val safeScopeType = if (scopeType == "all") "all" else "project"
        val current = storeFlow.value
        val existingBoard = current.sharedBoards[shareCode]
        val board = SharedBoard(
            shareCode = shareCode,
            ownerId = userId,
            ownerName = ownerName.trim().ifBlank { APP_AUTHOR_NAME }.take(100),
            scopeType = safeScopeType,
            scopeTitle = scopeTitle.trim().ifBlank { "Bảng chấm công" }.take(150),
            hoursPerDay = settings.hoursPerDay.coerceIn(1.0, 24.0),
            otMultiplier = settings.otMultiplier.coerceIn(0.5, 5.0),
            projects = projectsToPublish.take(30),
            readOnly = true,
            createdAt = existingBoard?.createdAt ?: now,
            updatedAt = now
        )
        val nextProjects = if (safeScopeType == "project" && projectsToPublish.size == 1) {
            val targetId = projectsToPublish.first().id
            current.projects.map { p ->
                if (p.id == targetId && p.shareCode != shareCode) p.copy(shareCode = shareCode, updatedAt = now)
                else p
            }
        } else {
            current.projects
        }
        val nextSettings = if (safeScopeType == "all" && current.settings.allProjectsShareCode != shareCode) {
            current.settings.copy(allProjectsShareCode = shareCode, updatedAt = now)
        } else {
            current.settings
        }
        commit(
            current.copy(
                settings = nextSettings,
                projects = nextProjects,
                sharedBoards = current.sharedBoards + (shareCode to board)
            )
        )
        Result.success(shareCode)
    }

    override suspend fun restoreWorkspace(
        userId: String,
        settings: UserSettings,
        projects: List<Project>,
        replaceExisting: Boolean
    ): Result<Int> = mutex.withLock {
        val current = storeFlow.value
        val now = Timestamp.now()
        val sanitizedIncoming = projects.take(60).mapIndexed { idx, p ->
            val safeId = p.id.trim().ifBlank { "proj-restored-${System.currentTimeMillis()}-$idx" }
            val safeWeeks = p.weeks.take(60).ifEmpty { listOf(WeekSheet(weekId = "week-1", name = "TUẦN 1")) }
            val safeActiveWeekId = p.activeWeekId.takeIf { id -> safeWeeks.any { it.weekId == id } }
                ?: safeWeeks.first().weekId
            p.copy(
                id = safeId,
                userId = userId,
                name = p.name.trim().ifBlank { "Công trình ${idx + 1}" }.take(120),
                note = p.note.trim().take(300),
                activeWeekId = safeActiveWeekId,
                weeks = safeWeeks,
                createdAt = p.createdAt ?: now,
                updatedAt = now
            )
        }

        val mergedProjects = if (replaceExisting) {
            sanitizedIncoming.ifEmpty { current.projects }
        } else {
            val existingById = current.projects.associateBy { it.id }.toMutableMap()
            val resultList = current.projects.toMutableList()
            sanitizedIncoming.forEach { incoming ->
                if (existingById.containsKey(incoming.id)) {
                    val uniqueId = "${incoming.id}-bk-${System.currentTimeMillis().toString().takeLast(4)}"
                    resultList.add(incoming.copy(id = uniqueId))
                } else {
                    existingById[incoming.id] = incoming
                    resultList.add(incoming)
                }
            }
            resultList.take(80)
        }

        val nextSettings = current.settings.copy(
            userId = userId,
            hoursPerDay = settings.hoursPerDay.coerceIn(1.0, 24.0),
            otMultiplier = settings.otMultiplier.coerceIn(0.5, 5.0),
            viewMode = if (settings.viewMode == "cards") "cards" else "table",
            updatedAt = now
        )
        commit(current.copy(settings = nextSettings, projects = mergedProjects))
        Result.success(sanitizedIncoming.size)
    }

    private suspend fun commit(snapshot: StoreSnapshot) {
        storeFlow.value = snapshot
        withContext(Dispatchers.IO) {
            runCatching {
                val json = encodeStore(snapshot).toString()
                val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
                tmp.writeText(json, Charsets.UTF_8)
                if (!tmp.renameTo(storageFile)) {
                    storageFile.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    private fun loadFromDisk(): StoreSnapshot {
        if (!storageFile.exists()) return StoreSnapshot()
        return runCatching {
            val root = JSONObject(storageFile.readText(Charsets.UTF_8))
            val settings = root.optJSONObject("settings")?.let(::decodeSettings)
                ?: UserSettings(userId = LOCAL_USER_ID)
            val projectsArr = root.optJSONArray("projects") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projectsArr.length()) {
                    projectsArr.optJSONObject(i)?.let { add(decodeProject(it)) }
                }
            }
            val boardsObj = root.optJSONObject("sharedBoards") ?: JSONObject()
            val boards = mutableMapOf<String, SharedBoard>()
            val keys = boardsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                boardsObj.optJSONObject(k)?.let { boards[k] = decodeSharedBoard(k, it) }
            }
            StoreSnapshot(settings = settings, projects = projects, sharedBoards = boards)
        }.getOrDefault(StoreSnapshot())
    }

    private fun encodeStore(snapshot: StoreSnapshot): JSONObject = JSONObject().apply {
        put("settings", encodeSettings(snapshot.settings))
        put("projects", JSONArray().apply { snapshot.projects.forEach { put(encodeProject(it)) } })
        put("sharedBoards", JSONObject().apply {
            snapshot.sharedBoards.forEach { (code, board) -> put(code, encodeSharedBoard(board)) }
        })
    }

    private fun encodeSettings(s: UserSettings): JSONObject = JSONObject().apply {
        put("userId", s.userId)
        put("hoursPerDay", s.hoursPerDay)
        put("otMultiplier", s.otMultiplier)
        put("viewMode", s.viewMode)
        put("allProjectsShareCode", s.allProjectsShareCode)
        put("createdAtMs", s.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", s.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun decodeSettings(o: JSONObject): UserSettings = UserSettings(
        userId = o.optString("userId", LOCAL_USER_ID),
        hoursPerDay = o.optDouble("hoursPerDay", 8.0).coerceIn(1.0, 24.0),
        otMultiplier = o.optDouble("otMultiplier", 1.0).coerceIn(0.5, 5.0),
        viewMode = if (o.optString("viewMode") == "cards") "cards" else "table",
        allProjectsShareCode = o.optString("allProjectsShareCode", ""),
        createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
        updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
    )

    private fun encodeProject(p: Project): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("userId", p.userId)
        put("name", p.name)
        put("note", p.note)
        put("shareCode", p.shareCode)
        put("activeWeekId", p.activeWeekId)
        put("weeks", JSONArray().apply { p.weeks.forEach { put(encodeWeek(it)) } })
        put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun decodeProject(o: JSONObject): Project {
        val weeksArr = o.optJSONArray("weeks") ?: JSONArray()
        val weeks = buildList {
            for (i in 0 until weeksArr.length()) {
                weeksArr.optJSONObject(i)?.let { add(decodeWeek(it)) }
            }
        }
        val activeWeekId = o.optString("activeWeekId", "")
            .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
        return Project(
            id = o.optString("id", "proj-${System.nanoTime()}"),
            userId = o.optString("userId", LOCAL_USER_ID),
            name = o.optString("name", "Công trình"),
            note = o.optString("note", ""),
            shareCode = o.optString("shareCode", ""),
            activeWeekId = activeWeekId,
            weeks = weeks,
            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }

    private fun encodeWeek(w: WeekSheet): JSONObject = JSONObject().apply {
        put("weekId", w.weekId)
        put("name", w.name)
        put("workers", JSONArray().apply { w.workers.forEach { put(encodeWorker(it)) } })
    }

    private fun decodeWeek(o: JSONObject): WeekSheet {
        val arr = o.optJSONArray("workers") ?: JSONArray()
        val workers = buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(decodeWorker(it)) }
            }
        }
        return WeekSheet(
            weekId = o.optString("weekId", "week-1"),
            name = o.optString("name", "TUẦN 1"),
            workers = workers
        )
    }

    private fun encodeWorker(w: Worker): JSONObject = JSONObject().apply {
        put("workerId", w.workerId)
        put("name", w.name)
        put("role", w.role)
        if (w.wage != null && w.wage > 0L) put("wage", w.wage)
        put("days", JSONObject().apply {
            DayKey.entries.forEach { d ->
                val c = w.days[d.key] ?: DayCell()
                put(d.key, JSONObject().apply {
                    put("base", c.base)
                    put("ot", c.ot)
                })
            }
        })
    }

    private fun decodeWorker(o: JSONObject): Worker {
        val daysObj = o.optJSONObject("days")
        val days = DayKey.entries.associate { d ->
            val cellObj = daysObj?.optJSONObject(d.key)
            val base = cellObj?.optDouble("base", 0.0)?.coerceAtLeast(0.0) ?: 0.0
            val ot = cellObj?.optDouble("ot", 0.0)?.coerceAtLeast(0.0) ?: 0.0
            d.key to DayCell(base = base, ot = ot)
        }
        val wage = if (o.has("wage")) o.optLong("wage", 0L).takeIf { it > 0L } else null
        return Worker(
            workerId = o.optString("workerId", "w-${System.nanoTime()}"),
            name = o.optString("name", ""),
            role = if (o.optString("role") == "phụ") "phụ" else "thợ",
            wage = wage,
            days = days
        )
    }

    private fun encodeSharedBoard(b: SharedBoard): JSONObject = JSONObject().apply {
        put("ownerId", b.ownerId)
        put("ownerName", b.ownerName)
        put("scopeType", b.scopeType)
        put("scopeTitle", b.scopeTitle)
        put("hoursPerDay", b.hoursPerDay)
        put("otMultiplier", b.otMultiplier)
        put("projects", JSONArray().apply { b.projects.forEach { put(encodeProject(it)) } })
        put("createdAtMs", b.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", b.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun decodeSharedBoard(code: String, o: JSONObject): SharedBoard {
        val arr = o.optJSONArray("projects") ?: JSONArray()
        val projects = buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(decodeProject(it)) }
            }
        }
        return SharedBoard(
            shareCode = code,
            ownerId = o.optString("ownerId", LOCAL_USER_ID),
            ownerName = o.optString("ownerName", APP_AUTHOR_NAME),
            scopeType = if (o.optString("scopeType") == "all") "all" else "project",
            scopeTitle = o.optString("scopeTitle", "Bảng chấm công"),
            hoursPerDay = o.optDouble("hoursPerDay", 8.0).coerceIn(1.0, 24.0),
            otMultiplier = o.optDouble("otMultiplier", 1.0).coerceIn(0.5, 5.0),
            projects = projects,
            readOnly = true,
            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }

    companion object {
        const val LOCAL_USER_ID = "local-owner"
    }
}
