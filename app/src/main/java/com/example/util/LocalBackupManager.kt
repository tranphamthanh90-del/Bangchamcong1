package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.APP_AUTHOR_NAME
import com.example.data.APP_VERSION_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.LocalTimesheetDataSource
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.Worker
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupPayload(
    val appVersion: String,
    val author: String,
    val exportedAtMs: Long,
    val settings: UserSettings,
    val projects: List<Project>,
    val followedBoards: List<SharedBoard>
) {
    val totalWeeksCount: Int
        get() = projects.sumOf { it.weeks.size }

    val totalWorkersCount: Int
        get() = projects.sumOf { proj -> proj.weeks.sumOf { it.workers.size } }
}

data class LocalBackupEntry(
    val fileName: String,
    val filePath: String,
    val savedAtMs: Long,
    val sizeBytes: Long,
    val projectsCount: Int,
    val followedCount: Int
)

/**
 * Handles zero-permission device backup & restore for Bảng chấm công:
 * - Saves / restores full JSON backups via Android Storage Access Framework (CreateDocument / OpenDocument).
 * - Saves one-tap copies to Downloads/BangChamCong (MediaStore on API 29+) and maintains
 *   in-app quick restore points in filesDir/local_backups/.
 */
object LocalBackupManager {

    private const val BACKUP_FORMAT_ID = "bang_cham_cong_backup"
    private const val BACKUP_SCHEMA_VERSION = 1
    private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    private const val LOCAL_BACKUPS_DIR = "local_backups"
    private const val MAX_LOCAL_SNAPSHOTS = 10

    fun defaultBackupFileName(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "BangChamCong_SaoLuu_${sdf.format(Date(nowMs))}.json"
    }

    fun serializeBackup(
        settings: UserSettings,
        projects: List<Project>,
        followedBoards: List<SharedBoard>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT_ID)
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("appVersion", APP_VERSION_NAME)
            put("author", APP_AUTHOR_NAME)
            put("exportedAtMs", exportedAtMs)
            put("settings", encodeSettings(settings))
            put("projects", JSONArray().apply {
                projects.forEach { put(encodeProject(it)) }
            })
            put("followedBoards", JSONArray().apply {
                followedBoards.forEach { put(encodeSharedBoard(it)) }
            })
        }
        return root.toString(2)
    }

    fun parseBackup(rawJson: String): Result<BackupPayload> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "File sao lưu đang trống." }
            require(trimmed.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
                "File sao lưu quá lớn (vượt quá 10MB)."
            }

            val root = JSONObject(trimmed)
            val format = root.optString("format", "")
            val hasProjectsArray = root.has("projects") && root.optJSONArray("projects") != null
            require(format == BACKUP_FORMAT_ID || hasProjectsArray) {
                "Đây không phải file sao lưu hợp lệ của ứng dụng Bảng chấm công."
            }

            val settings = root.optJSONObject("settings")?.let(::decodeSettings)
                ?: UserSettings(userId = LocalTimesheetDataSource.LOCAL_USER_ID)

            val projectsArr = root.optJSONArray("projects") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projectsArr.length()) {
                    projectsArr.optJSONObject(i)?.let { add(decodeProject(it, i)) }
                }
            }

            val followedArr = root.optJSONArray("followedBoards") ?: JSONArray()
            val followedBoards = buildList {
                for (i in 0 until followedArr.length()) {
                    followedArr.optJSONObject(i)?.let { boardObj ->
                        val decoded = decodeSharedBoard(boardObj)
                        if (decoded.shareCode.isNotBlank()) add(decoded)
                    }
                }
            }

            require(projects.isNotEmpty() || followedBoards.isNotEmpty()) {
                "File sao lưu không có dự án công trình hay bảng theo dõi nào."
            }

            BackupPayload(
                appVersion = root.optString("appVersion", APP_VERSION_NAME),
                author = root.optString("author", APP_AUTHOR_NAME).ifBlank { APP_AUTHOR_NAME },
                exportedAtMs = root.optLong("exportedAtMs", System.currentTimeMillis()),
                settings = settings,
                projects = projects,
                followedBoards = followedBoards
            )
        }
    }

    fun writeBackupToUri(context: Context, uri: Uri, jsonText: String): Result<Unit> {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Không thể mở vị trí lưu file trên máy.")
            stream.use { out ->
                out.write(jsonText.toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Không thể đọc file sao lưu đã chọn.")
            stream.use { input ->
                val bytes = input.readBytes()
                require(bytes.size <= MAX_BACKUP_BYTES) { "File sao lưu vượt quá giới hạn 10MB." }
                String(bytes, Charsets.UTF_8)
            }
        }
    }

    /**
     * Saves a quick backup copy to the public Downloads/BangChamCong folder on Android 10+
     * (zero storage permissions needed via MediaStore), and always stores an internal restore point.
     */
    fun saveQuickBackupToDevice(
        context: Context,
        jsonText: String,
        projectsCount: Int,
        followedCount: Int
    ): Result<String> {
        return runCatching {
            val fileName = defaultBackupFileName()
            saveInternalSnapshot(context, fileName, jsonText)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BangChamCong")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    try {
                        resolver.openOutputStream(itemUri)?.use { out ->
                            out.write(jsonText.toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                        val doneValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, doneValues, null, null)
                        return@runCatching "Downloads/BangChamCong/$fileName"
                    } catch (_: Throwable) {
                        runCatching { resolver.delete(itemUri, null, null) }
                    }
                }
            }

            // Fallback on API 24-28 or restricted providers: saved safely inside app's external/internal backup folder
            val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir, "BangChamCong_Backups")
            fallbackDir.mkdirs()
            val outFile = File(fallbackDir, fileName)
            outFile.writeText(jsonText, Charsets.UTF_8)
            "Bộ nhớ ứng dụng/$fileName ($projectsCount dự án, $followedCount đang theo dõi)"
        }
    }

    fun saveInternalSnapshot(
        context: Context,
        fileName: String = defaultBackupFileName(),
        jsonText: String
    ): Result<File> {
        return runCatching {
            val dir = File(context.applicationContext.filesDir, LOCAL_BACKUPS_DIR).apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val target = File(dir, safeName)
            val tmp = File(dir, "$safeName.tmp")
            tmp.writeText(jsonText, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(jsonText, Charsets.UTF_8)
                tmp.delete()
            }
            // Keep only the most recent snapshots
            val existing = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            existing.drop(MAX_LOCAL_SNAPSHOTS).forEach { runCatching { it.delete() } }
            target
        }
    }

    fun listInternalBackups(context: Context): List<LocalBackupEntry> {
        val dir = File(context.applicationContext.filesDir, LOCAL_BACKUPS_DIR)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file ->
                runCatching {
                    val root = JSONObject(file.readText(Charsets.UTF_8))
                    val projCount = root.optJSONArray("projects")?.length() ?: 0
                    val folCount = root.optJSONArray("followedBoards")?.length() ?: 0
                    val exportedMs = root.optLong("exportedAtMs", file.lastModified())
                    LocalBackupEntry(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        savedAtMs = exportedMs,
                        sizeBytes = file.length(),
                        projectsCount = projCount,
                        followedCount = folCount
                    )
                }.getOrNull()
            }.orEmpty()
    }

    fun readInternalBackup(filePath: String): Result<String> {
        return runCatching {
            val file = File(filePath)
            require(file.exists() && file.isFile) { "Không tìm thấy bản sao lưu trên máy." }
            file.readText(Charsets.UTF_8)
        }
    }

    fun deleteInternalBackup(filePath: String): Boolean {
        return runCatching { File(filePath).delete() }.getOrDefault(false)
    }

    fun shareBackupFile(context: Context, jsonText: String) {
        runCatching {
            val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
            val fileName = defaultBackupFileName()
            val outFile = File(dir, fileName)
            outFile.writeText(jsonText, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sao lưu Bảng chấm công ($APP_AUTHOR_NAME)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "File sao lưu dữ liệu Bảng chấm công v$APP_VERSION_NAME. Dùng chức năng \"Khôi phục từ file sao lưu (.json)\" trên app để nạp lại."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Gửi file sao lưu (.json) qua Zalo / Drive")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    // --- JSON Codecs ---

    private fun encodeSettings(s: UserSettings): JSONObject = JSONObject().apply {
        put("hoursPerDay", s.hoursPerDay)
        put("otMultiplier", s.otMultiplier)
        put("viewMode", s.viewMode)
        put("allProjectsShareCode", s.allProjectsShareCode)
    }

    private fun decodeSettings(o: JSONObject): UserSettings = UserSettings(
        userId = LocalTimesheetDataSource.LOCAL_USER_ID,
        hoursPerDay = o.optDouble("hoursPerDay", 8.0).coerceIn(1.0, 24.0),
        otMultiplier = o.optDouble("otMultiplier", 1.0).coerceIn(0.5, 5.0),
        viewMode = if (o.optString("viewMode") == "cards") "cards" else "table",
        allProjectsShareCode = o.optString("allProjectsShareCode", "")
    )

    private fun encodeProject(p: Project): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("note", p.note)
        put("shareCode", p.shareCode)
        put("activeWeekId", p.activeWeekId)
        put("weeks", JSONArray().apply { p.weeks.forEach { put(encodeWeek(it)) } })
        put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun decodeProject(o: JSONObject, index: Int): Project {
        val weeksArr = o.optJSONArray("weeks") ?: JSONArray()
        val weeks = buildList {
            for (i in 0 until weeksArr.length()) {
                weeksArr.optJSONObject(i)?.let { add(decodeWeek(it, i)) }
            }
        }
        val activeWeekId = o.optString("activeWeekId", "")
            .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
        return Project(
            id = o.optString("id", "").ifBlank { "proj-restored-$index-${System.currentTimeMillis()}" },
            name = o.optString("name", "Công trình").trim().ifBlank { "Công trình ${index + 1}" }.take(120),
            note = o.optString("note", "").trim().take(300),
            shareCode = o.optString("shareCode", "").trim().take(32),
            activeWeekId = activeWeekId,
            weeks = weeks.ifEmpty { listOf(WeekSheet(weekId = "week-1", name = "TUẦN 1")) },
            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }

    private fun encodeWeek(w: WeekSheet): JSONObject = JSONObject().apply {
        put("weekId", w.weekId)
        put("name", w.name)
        put("workers", JSONArray().apply { w.workers.forEach { put(encodeWorker(it)) } })
    }

    private fun decodeWeek(o: JSONObject, index: Int): WeekSheet {
        val workersArr = o.optJSONArray("workers") ?: JSONArray()
        val workers = buildList {
            for (i in 0 until workersArr.length()) {
                workersArr.optJSONObject(i)?.let { add(decodeWorker(it, i)) }
            }
        }
        return WeekSheet(
            weekId = o.optString("weekId", "").ifBlank { "week-${index + 1}" },
            name = o.optString("name", "TUẦN ${index + 1}").trim().ifBlank { "TUẦN ${index + 1}" }.take(80),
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

    private fun decodeWorker(o: JSONObject, index: Int): Worker {
        val daysObj = o.optJSONObject("days")
        val days = DayKey.entries.associate { d ->
            val cObj = daysObj?.optJSONObject(d.key)
            val base = cObj?.optDouble("base", 0.0)?.coerceIn(0.0, 3.0) ?: 0.0
            val ot = cObj?.optDouble("ot", 0.0)?.coerceIn(0.0, 24.0) ?: 0.0
            d.key to DayCell(base = base, ot = ot)
        }
        val wage = if (o.has("wage")) o.optLong("wage", 0L).takeIf { it > 0L } else null
        return Worker(
            workerId = o.optString("workerId", "").ifBlank { "w-$index-${System.nanoTime()}" },
            name = o.optString("name", "").trim().take(100),
            role = if (o.optString("role") == "phụ") "phụ" else "thợ",
            wage = wage,
            days = days
        )
    }

    private fun encodeSharedBoard(b: SharedBoard): JSONObject = JSONObject().apply {
        put("shareCode", b.shareCode)
        put("ownerId", b.ownerId)
        put("ownerName", b.ownerName)
        put("scopeType", b.scopeType)
        put("scopeTitle", b.scopeTitle)
        put("hoursPerDay", b.hoursPerDay)
        put("otMultiplier", b.otMultiplier)
        put("projects", JSONArray().apply { b.projects.forEach { put(encodeProject(it)) } })
        put("createdAtMs", b.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", b.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun decodeSharedBoard(o: JSONObject): SharedBoard {
        val projectsArr = o.optJSONArray("projects") ?: JSONArray()
        val projects = buildList {
            for (i in 0 until projectsArr.length()) {
                projectsArr.optJSONObject(i)?.let { add(decodeProject(it, i)) }
            }
        }
        return SharedBoard(
            shareCode = o.optString("shareCode", "").trim().uppercase(),
            ownerId = o.optString("ownerId", ""),
            ownerName = o.optString("ownerName", APP_AUTHOR_NAME).ifBlank { APP_AUTHOR_NAME },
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
}
