package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.random.Random

const val APP_AUTHOR_NAME = "Trần Phạm Thành"
const val APP_VERSION_NAME = "1.2"

enum class DayKey(val key: String, val label: String, val shortLabel: String) {
    CN("cn", "CN", "CN"),
    T2("t2", "THỨ 2", "T2"),
    T3("t3", "THỨ 3", "T3"),
    T4("t4", "THỨ 4", "T4"),
    T5("t5", "THỨ 5", "T5"),
    T6("t6", "THỨ 6", "T6"),
    T7("t7", "THỨ 7", "T7")
}

@Keep
@IgnoreExtraProperties
data class DayCell(
    val base: Double = 0.0,
    val ot: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class Worker(
    val workerId: String = "",
    val name: String = "",
    val role: String = "thợ",
    val wage: Long? = null,
    val days: Map<String, DayCell> = emptyDaysMap()
)

@Keep
@IgnoreExtraProperties
data class WeekSheet(
    val weekId: String = "",
    val name: String = "TUẦN 1",
    val workers: List<Worker> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class Project(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val note: String = "",
    val shareCode: String = "",
    val activeWeekId: String = "",
    val weeks: List<WeekSheet> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    val userId: String = "",
    val hoursPerDay: Double = 8.0,
    val otMultiplier: Double = 1.0,
    val viewMode: String = "table",
    val allProjectsShareCode: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedBoard(
    val shareCode: String = "",
    val ownerId: String = "",
    val ownerName: String = APP_AUTHOR_NAME,
    val scopeType: String = "project",
    val scopeTitle: String = "",
    val hoursPerDay: Double = 8.0,
    val otMultiplier: Double = 1.0,
    val projects: List<Project> = emptyList(),
    val readOnly: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class WorkerStats(
    val baseCong: Double,
    val totalOtHours: Double,
    val totalCong: Double,
    val totalSalary: Double?,
    val wageValid: Boolean
)

data class TotalsSummary(
    val weeksCount: Int = 1,
    val totalCong: Double = 0.0,
    val totalOtHours: Double = 0.0,
    val totalMoney: Double = 0.0,
    val anyWage: Boolean = false
)

fun emptyDaysMap(): Map<String, DayCell> = DayKey.entries.associate { it.key to DayCell() }

fun createStarterWorkers(seedSuffix: String = "init"): List<Worker> = listOf(
    Worker(workerId = "w-1-$seedSuffix", name = "Nguyễn Văn A", role = "thợ", wage = null, days = emptyDaysMap()),
    Worker(workerId = "w-2-$seedSuffix", name = "Nguyễn Văn C", role = "thợ", wage = null, days = emptyDaysMap()),
    Worker(workerId = "w-3-$seedSuffix", name = "Nguyễn Thị A", role = "phụ", wage = null, days = emptyDaysMap())
)

fun generateShareCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val code = buildString {
        repeat(6) {
            append(chars[Random.nextInt(chars.length)])
        }
    }
    return "BCC-$code"
}

fun calcDayCong(cell: DayCell?, hoursPerDay: Double, otMultiplier: Double): Double {
    val safeCell = cell ?: DayCell()
    val hpd = if (hoursPerDay > 0.0) hoursPerDay else 8.0
    val mult = if (otMultiplier > 0.0) otMultiplier else 1.0
    return safeCell.base + (safeCell.ot / hpd) * mult
}

fun calcWorkerStats(worker: Worker, hoursPerDay: Double, otMultiplier: Double): WorkerStats {
    var baseCong = 0.0
    var totalOtHours = 0.0
    var totalCong = 0.0
    for (day in DayKey.entries) {
        val cell = worker.days[day.key] ?: DayCell()
        baseCong += cell.base
        totalOtHours += cell.ot
        totalCong += calcDayCong(cell, hoursPerDay, otMultiplier)
    }
    val wageVal = worker.wage
    val wageValid = wageVal != null && wageVal > 0L
    val totalSalary = if (wageValid) totalCong * wageVal.toDouble() else null
    return WorkerStats(
        baseCong = baseCong,
        totalOtHours = totalOtHours,
        totalCong = totalCong,
        totalSalary = totalSalary,
        wageValid = wageValid
    )
}

fun calcWeekTotals(week: WeekSheet, hoursPerDay: Double, otMultiplier: Double): TotalsSummary {
    var totalCong = 0.0
    var totalOt = 0.0
    var totalMoney = 0.0
    var anyWage = false
    for (worker in week.workers) {
        val stats = calcWorkerStats(worker, hoursPerDay, otMultiplier)
        totalCong += stats.totalCong
        totalOt += stats.totalOtHours
        if (stats.wageValid && stats.totalSalary != null) {
            anyWage = true
            totalMoney += stats.totalSalary
        }
    }
    return TotalsSummary(
        weeksCount = 1,
        totalCong = totalCong,
        totalOtHours = totalOt,
        totalMoney = totalMoney,
        anyWage = anyWage
    )
}

fun calcProjectTotals(project: Project, hoursPerDay: Double, otMultiplier: Double): TotalsSummary {
    var totalCong = 0.0
    var totalOt = 0.0
    var totalMoney = 0.0
    var anyWage = false
    for (week in project.weeks) {
        val wTotals = calcWeekTotals(week, hoursPerDay, otMultiplier)
        totalCong += wTotals.totalCong
        totalOt += wTotals.totalOtHours
        if (wTotals.anyWage) {
            anyWage = true
            totalMoney += wTotals.totalMoney
        }
    }
    return TotalsSummary(
        weeksCount = project.weeks.size,
        totalCong = totalCong,
        totalOtHours = totalOt,
        totalMoney = totalMoney,
        anyWage = anyWage
    )
}

fun formatNumberVN(value: Double): String {
    val rounded = (value * 1000.0).roundToLong() / 1000.0
    if (rounded == rounded.toLong().toDouble()) {
        return rounded.toLong().toString()
    }
    val raw = String.format(Locale.US, "%.3f", rounded)
        .trimEnd('0')
        .trimEnd('.')
    return raw.replace('.', ',')
}

fun formatMoneyVN(value: Double): String {
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    val formatter = DecimalFormat("#,##0", symbols)
    return "${formatter.format(value.roundToLong())} đ"
}

fun formatMoneyVN(value: Long): String = formatMoneyVN(value.toDouble())

fun formatTimestampVN(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    val sdf = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))
    return sdf.format(date)
}

// --- Safe Firestore Map Serialization & Deserialization ---

fun DayCell.toFirestoreMap(): Map<String, Any> = mapOf(
    "base" to base,
    "ot" to ot
)

fun Worker.toFirestoreMap(): Map<String, Any> {
    val daysMap = DayKey.entries.associate { d ->
        d.key to (days[d.key] ?: DayCell()).toFirestoreMap()
    }
    val raw = mutableMapOf<String, Any?>(
        "workerId" to workerId,
        "name" to name.trim().take(100),
        "role" to if (role == "phụ") "phụ" else "thợ",
        "days" to daysMap
    )
    if (wage != null && wage > 0L) {
        raw["wage"] = wage
    }
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
}

fun WeekSheet.toFirestoreMap(): Map<String, Any> = mapOf(
    "weekId" to weekId,
    "name" to name.trim().take(80),
    "workers" to workers.map { it.toFirestoreMap() }
)

fun Project.toSnapshotMap(): Map<String, Any> = mapOf(
    "projectId" to id,
    "name" to name.trim().take(120),
    "note" to note.trim().take(300),
    "activeWeekId" to activeWeekId.take(64),
    "weeks" to weeks.take(60).map { it.toFirestoreMap() }
)

fun parseDayCell(raw: Any?): DayCell {
    val map = raw as? Map<*, *> ?: return DayCell()
    val base = (map["base"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
    val ot = (map["ot"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
    return DayCell(base = base, ot = ot)
}

fun parseWorker(raw: Any?): Worker? {
    val map = raw as? Map<*, *> ?: return null
    val workerId = (map["workerId"] as? String).orEmpty().ifBlank { "w-${System.nanoTime()}" }
    val name = (map["name"] as? String).orEmpty()
    val role = when (map["role"] as? String) {
        "phụ" -> "phụ"
        else -> "thợ"
    }
    val wageNum = (map["wage"] as? Number)?.toLong()?.takeIf { it > 0L }
    val rawDays = map["days"] as? Map<*, *>
    val days = DayKey.entries.associate { d ->
        d.key to parseDayCell(rawDays?.get(d.key))
    }
    return Worker(
        workerId = workerId,
        name = name,
        role = role,
        wage = wageNum,
        days = days
    )
}

fun parseWeekSheet(raw: Any?): WeekSheet? {
    val map = raw as? Map<*, *> ?: return null
    val weekId = (map["weekId"] as? String).orEmpty().ifBlank { "week-${System.nanoTime()}" }
    val name = (map["name"] as? String).orEmpty().ifBlank { "TUẦN 1" }
    val rawWorkers = map["workers"] as? List<*> ?: emptyList<Any?>()
    val workers = rawWorkers.mapNotNull { parseWorker(it) }
    return WeekSheet(weekId = weekId, name = name, workers = workers)
}

fun DocumentSnapshot.toUserSettings(): UserSettings? {
    if (!exists()) return null
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
    val viewModeRaw = data["viewMode"] as? String
    val viewMode = if (viewModeRaw == "cards") "cards" else "table"
    return UserSettings(
        userId = (data["userId"] as? String).orEmpty().ifBlank { id },
        hoursPerDay = (data["hoursPerDay"] as? Number)?.toDouble()?.coerceIn(1.0, 24.0) ?: 8.0,
        otMultiplier = (data["otMultiplier"] as? Number)?.toDouble()?.coerceIn(0.5, 5.0) ?: 1.0,
        viewMode = viewMode,
        allProjectsShareCode = (data["allProjectsShareCode"] as? String).orEmpty(),
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toProject(): Project? {
    if (!exists()) return null
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
    val rawWeeks = data["weeks"] as? List<*> ?: emptyList<Any?>()
    val weeks = rawWeeks.mapNotNull { parseWeekSheet(it) }
    val activeWeekId = (data["activeWeekId"] as? String).orEmpty()
        .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
    return Project(
        id = id,
        userId = (data["userId"] as? String).orEmpty(),
        name = (data["name"] as? String).orEmpty(),
        note = (data["note"] as? String).orEmpty(),
        shareCode = (data["shareCode"] as? String).orEmpty(),
        activeWeekId = activeWeekId,
        weeks = weeks,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun parseEmbeddedProject(raw: Any?, index: Int): Project? {
    val map = raw as? Map<*, *> ?: return null
    val rawWeeks = map["weeks"] as? List<*> ?: emptyList<Any?>()
    val weeks = rawWeeks.mapNotNull { parseWeekSheet(it) }
    val projectId = (map["projectId"] as? String).orEmpty().ifBlank { "proj-$index" }
    val activeWeekId = (map["activeWeekId"] as? String).orEmpty()
        .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
    return Project(
        id = projectId,
        name = (map["name"] as? String).orEmpty(),
        note = (map["note"] as? String).orEmpty(),
        activeWeekId = activeWeekId,
        weeks = weeks
    )
}

fun DocumentSnapshot.toSharedBoard(): SharedBoard? {
    if (!exists()) return null
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
    val rawProjects = data["projects"] as? List<*> ?: emptyList<Any?>()
    val projects = rawProjects.mapIndexedNotNull { idx, item -> parseEmbeddedProject(item, idx) }
    val scopeTypeRaw = data["scopeType"] as? String
    return SharedBoard(
        shareCode = id,
        ownerId = (data["ownerId"] as? String).orEmpty(),
        ownerName = (data["ownerName"] as? String).orEmpty().ifBlank { APP_AUTHOR_NAME },
        scopeType = if (scopeTypeRaw == "all") "all" else "project",
        scopeTitle = (data["scopeTitle"] as? String).orEmpty(),
        hoursPerDay = (data["hoursPerDay"] as? Number)?.toDouble()?.coerceIn(1.0, 24.0) ?: 8.0,
        otMultiplier = (data["otMultiplier"] as? Number)?.toDouble()?.coerceIn(0.5, 5.0) ?: 1.0,
        projects = projects,
        readOnly = true,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}
