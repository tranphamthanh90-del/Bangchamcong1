package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

/**
 * Persists all Read-Only shared boards that the user has opened via a Zalo share code,
 * so recipients can track and reopen shared timesheets anytime from the "Đang theo dõi (Chỉ xem)" list.
 */
class FollowedBoardsStore(
    context: Context
) {
    private val file = File(context.applicationContext.filesDir, "followed_shared_boards_v1.json")
    private val mutex = Mutex()

    private val _followedBoards = MutableStateFlow(loadFromDisk())
    val followedBoards: StateFlow<List<SharedBoard>> = _followedBoards.asStateFlow()

    fun getBoard(shareCode: String): SharedBoard? {
        val normalized = shareCode.trim().uppercase()
        return _followedBoards.value.firstOrNull { it.shareCode.equals(normalized, ignoreCase = true) }
    }

    suspend fun saveFollowedBoard(board: SharedBoard) = mutex.withLock {
        val normalizedCode = board.shareCode.trim().uppercase()
        val enforcedReadOnly = board.copy(
            shareCode = normalizedCode,
            readOnly = true,
            updatedAt = board.updatedAt ?: Timestamp.now()
        )
        val updatedList = listOf(enforcedReadOnly) +
            _followedBoards.value.filterNot { it.shareCode.equals(normalizedCode, ignoreCase = true) }
        commit(updatedList.take(50))
    }

    suspend fun removeFollowedBoard(shareCode: String) = mutex.withLock {
        val normalizedCode = shareCode.trim().uppercase()
        val updatedList = _followedBoards.value.filterNot {
            it.shareCode.equals(normalizedCode, ignoreCase = true)
        }
        commit(updatedList)
    }

    private suspend fun commit(list: List<SharedBoard>) {
        _followedBoards.value = list
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray().apply { list.forEach { put(encodeBoard(it)) } }
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(arr.toString(), Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(arr.toString(), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    private fun loadFromDisk(): List<SharedBoard> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeBoard(it)) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBoard(b: SharedBoard): JSONObject = JSONObject().apply {
        put("shareCode", b.shareCode)
        put("ownerId", b.ownerId)
        put("ownerName", b.ownerName)
        put("scopeType", b.scopeType)
        put("scopeTitle", b.scopeTitle)
        put("hoursPerDay", b.hoursPerDay)
        put("otMultiplier", b.otMultiplier)
        put("createdAtMs", b.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", b.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
        put("projects", JSONArray().apply {
            b.projects.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("note", p.note)
                    put("shareCode", p.shareCode)
                    put("activeWeekId", p.activeWeekId)
                    put("weeks", JSONArray().apply {
                        p.weeks.forEach { w ->
                            put(JSONObject().apply {
                                put("weekId", w.weekId)
                                put("name", w.name)
                                put("workers", JSONArray().apply {
                                    w.workers.forEach { wk ->
                                        put(JSONObject().apply {
                                            put("workerId", wk.workerId)
                                            put("name", wk.name)
                                            put("role", wk.role)
                                            if (wk.wage != null && wk.wage > 0L) put("wage", wk.wage)
                                            put("days", JSONObject().apply {
                                                DayKey.entries.forEach { d ->
                                                    val c = wk.days[d.key] ?: DayCell()
                                                    put(d.key, JSONObject().apply {
                                                        put("base", c.base)
                                                        put("ot", c.ot)
                                                    })
                                                }
                                            })
                                        })
                                    }
                                })
                            })
                        }
                    })
                })
            }
        })
    }

    private fun decodeBoard(o: JSONObject): SharedBoard {
        val projectsArr = o.optJSONArray("projects") ?: JSONArray()
        val projects = buildList {
            for (i in 0 until projectsArr.length()) {
                val pObj = projectsArr.optJSONObject(i) ?: continue
                val weeksArr = pObj.optJSONArray("weeks") ?: JSONArray()
                val weeks = buildList {
                    for (wi in 0 until weeksArr.length()) {
                        val wObj = weeksArr.optJSONObject(wi) ?: continue
                        val workersArr = wObj.optJSONArray("workers") ?: JSONArray()
                        val workers = buildList {
                            for (ki in 0 until workersArr.length()) {
                                val kObj = workersArr.optJSONObject(ki) ?: continue
                                val daysObj = kObj.optJSONObject("days")
                                val days = DayKey.entries.associate { d ->
                                    val cObj = daysObj?.optJSONObject(d.key)
                                    val base = cObj?.optDouble("base", 0.0)?.coerceAtLeast(0.0) ?: 0.0
                                    val ot = cObj?.optDouble("ot", 0.0)?.coerceAtLeast(0.0) ?: 0.0
                                    d.key to DayCell(base = base, ot = ot)
                                }
                                val wage = if (kObj.has("wage")) {
                                    kObj.optLong("wage", 0L).takeIf { it > 0L }
                                } else null
                                add(
                                    Worker(
                                        workerId = kObj.optString("workerId", "w-$ki"),
                                        name = kObj.optString("name", ""),
                                        role = if (kObj.optString("role") == "phụ") "phụ" else "thợ",
                                        wage = wage,
                                        days = days
                                    )
                                )
                            }
                        }
                        add(
                            WeekSheet(
                                weekId = wObj.optString("weekId", "week-$wi"),
                                name = wObj.optString("name", "TUẦN ${wi + 1}"),
                                workers = workers
                            )
                        )
                    }
                }
                val activeWeekId = pObj.optString("activeWeekId", "")
                    .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
                add(
                    Project(
                        id = pObj.optString("id", "proj-$i"),
                        name = pObj.optString("name", "Công trình"),
                        note = pObj.optString("note", ""),
                        shareCode = pObj.optString("shareCode", ""),
                        activeWeekId = activeWeekId,
                        weeks = weeks
                    )
                )
            }
        }
        val createdMs = o.optLong("createdAtMs", 0L)
        val updatedMs = o.optLong("updatedAtMs", 0L)
        return SharedBoard(
            shareCode = o.optString("shareCode", ""),
            ownerId = o.optString("ownerId", ""),
            ownerName = o.optString("ownerName", APP_AUTHOR_NAME).ifBlank { APP_AUTHOR_NAME },
            scopeType = if (o.optString("scopeType") == "all") "all" else "project",
            scopeTitle = o.optString("scopeTitle", "Bảng chấm công"),
            hoursPerDay = o.optDouble("hoursPerDay", 8.0).coerceIn(1.0, 24.0),
            otMultiplier = o.optDouble("otMultiplier", 1.0).coerceIn(0.5, 5.0),
            projects = projects,
            readOnly = true,
            createdAt = createdMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = updatedMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }
}
