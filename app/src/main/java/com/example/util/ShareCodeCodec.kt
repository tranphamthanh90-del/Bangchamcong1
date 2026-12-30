package com.example.util

import android.util.Base64
import com.example.data.APP_AUTHOR_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.data.generateShareCode
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

sealed interface ExtractedShareInput {
    data class EmbeddedSnapshot(
        val token: String,
        val board: SharedBoard
    ) : ExtractedShareInput

    data class ShortCode(
        val code: String
    ) : ExtractedShareInput
}

/**
 * Encodes and decodes self-contained, strictly Read-Only timesheet snapshots into compact
 * GZIP + URL-safe Base64 share codes ("BCC1-...") so two separate Android devices can share
 * and track timesheets directly via Zalo even without cloud configuration, while also
 * recognizing live Firestore short codes ("BCC-XXXXXX").
 */
object ShareCodeCodec {

    const val TOKEN_PREFIX = "BCC1-"
    private const val MAX_DECOMPRESSED_BYTES = 2 * 1024 * 1024 // 2 MB safety cap

    private val EMBEDDED_TOKEN_REGEX = Regex("BCC1-[A-Za-z0-9_\\-]{16,}")
    private val SHORT_BCC_CODE_REGEX = Regex("\\bBCC-[A-Za-z0-9]{4,16}\\b", RegexOption.IGNORE_CASE)
    private val GENERIC_SHORT_CODE_REGEX = Regex("^[A-Za-z0-9_\\-]{4,32}$")

    fun encodeSnapshotToken(
        shareCode: String,
        ownerName: String,
        scopeType: String,
        scopeTitle: String,
        settings: UserSettings,
        projects: List<Project>,
        updatedAtMs: Long = System.currentTimeMillis()
    ): String {
        val safeCode = shareCode.trim().uppercase().ifBlank { generateShareCode() }
        val root = JSONObject().apply {
            put("v", 1)
            put("c", safeCode)
            put("o", ownerName.trim().ifBlank { APP_AUTHOR_NAME }.take(80))
            put("st", if (scopeType == "all") "a" else "p")
            put("t", scopeTitle.trim().ifBlank { "Bảng chấm công" }.take(120))
            put("h", settings.hoursPerDay.coerceIn(1.0, 24.0))
            put("m", settings.otMultiplier.coerceIn(0.5, 5.0))
            put("u", updatedAtMs)
            put("p", JSONArray().apply {
                projects.take(30).forEach { proj ->
                    put(JSONObject().apply {
                        put("id", proj.id.take(40))
                        put("n", proj.name.trim().take(120))
                        if (proj.note.isNotBlank()) put("nt", proj.note.trim().take(240))
                        put("aw", proj.activeWeekId.take(40))
                        put("w", JSONArray().apply {
                            proj.weeks.take(60).forEach { week ->
                                put(JSONObject().apply {
                                    put("id", week.weekId.take(40))
                                    put("n", week.name.trim().take(60))
                                    put("wk", JSONArray().apply {
                                        week.workers.forEach { worker ->
                                            put(JSONObject().apply {
                                                put("id", worker.workerId.take(40))
                                                put("n", worker.name.trim().take(80))
                                                put("r", if (worker.role == "phụ") 1 else 0)
                                                if (worker.wage != null && worker.wage > 0L) {
                                                    put("wg", worker.wage)
                                                }
                                                val nonZeroDays = JSONObject()
                                                DayKey.entries.forEach { d ->
                                                    val cell = worker.days[d.key]
                                                    if (cell != null && (cell.base > 0.0 || cell.ot > 0.0)) {
                                                        nonZeroDays.put(d.key, JSONArray().apply {
                                                            put(cell.base)
                                                            put(cell.ot)
                                                        })
                                                    }
                                                }
                                                if (nonZeroDays.length() > 0) {
                                                    put("d", nonZeroDays)
                                                }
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

        val rawBytes = root.toString().toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(rawBytes)
        }
        val encoded = Base64.encodeToString(
            bos.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$TOKEN_PREFIX$encoded"
    }

    fun decodeSnapshotToken(rawInput: String): SharedBoard? {
        val match = EMBEDDED_TOKEN_REGEX.find(rawInput) ?: return null
        val token = match.value
        val payload = token.removePrefix(TOKEN_PREFIX)
        return runCatching {
            val compressed = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val jsonBytes = decompressSafely(compressed) ?: return null
            val root = JSONObject(String(jsonBytes, Charsets.UTF_8))
            if (root.optInt("v", 0) != 1) return null

            val code = root.optString("c", "").trim().uppercase().ifBlank { generateShareCode() }
            val ownerName = root.optString("o", APP_AUTHOR_NAME).ifBlank { APP_AUTHOR_NAME }
            val scopeType = if (root.optString("st") == "a") "all" else "project"
            val scopeTitle = root.optString("t", "Bảng chấm công").ifBlank { "Bảng chấm công" }
            val hpd = root.optDouble("h", 8.0).coerceIn(1.0, 24.0)
            val mult = root.optDouble("m", 1.0).coerceIn(0.5, 5.0)
            val updatedMs = root.optLong("u", System.currentTimeMillis())
            val updatedTs = Timestamp(Date(updatedMs))

            val projArr = root.optJSONArray("p") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projArr.length()) {
                    val pObj = projArr.optJSONObject(i) ?: continue
                    val wArr = pObj.optJSONArray("w") ?: JSONArray()
                    val weeks = buildList {
                        for (wi in 0 until wArr.length()) {
                            val wObj = wArr.optJSONObject(wi) ?: continue
                            val wkArr = wObj.optJSONArray("wk") ?: JSONArray()
                            val workers = buildList {
                                for (ki in 0 until wkArr.length()) {
                                    val kObj = wkArr.optJSONObject(ki) ?: continue
                                    val dObj = kObj.optJSONObject("d")
                                    val days = DayKey.entries.associate { d ->
                                        val arr = dObj?.optJSONArray(d.key)
                                        val base = arr?.optDouble(0, 0.0)?.coerceAtLeast(0.0) ?: 0.0
                                        val ot = arr?.optDouble(1, 0.0)?.coerceAtLeast(0.0) ?: 0.0
                                        d.key to DayCell(base = base, ot = ot)
                                    }
                                    val wage = if (kObj.has("wg")) {
                                        kObj.optLong("wg", 0L).takeIf { it > 0L }
                                    } else {
                                        null
                                    }
                                    add(
                                        Worker(
                                            workerId = kObj.optString("id", "w-$ki"),
                                            name = kObj.optString("n", ""),
                                            role = if (kObj.optInt("r", 0) == 1) "phụ" else "thợ",
                                            wage = wage,
                                            days = days
                                        )
                                    )
                                }
                            }
                            add(
                                WeekSheet(
                                    weekId = wObj.optString("id", "week-$wi"),
                                    name = wObj.optString("n", "TUẦN ${wi + 1}"),
                                    workers = workers
                                )
                            )
                        }
                    }
                    val activeWeekId = pObj.optString("aw", "")
                        .ifBlank { weeks.firstOrNull()?.weekId.orEmpty() }
                    add(
                        Project(
                            id = pObj.optString("id", "proj-$i"),
                            name = pObj.optString("n", "Công trình"),
                            note = pObj.optString("nt", ""),
                            shareCode = code,
                            activeWeekId = activeWeekId,
                            weeks = weeks,
                            updatedAt = updatedTs
                        )
                    )
                }
            }

            SharedBoard(
                shareCode = code,
                ownerId = "shared",
                ownerName = ownerName,
                scopeType = scopeType,
                scopeTitle = scopeTitle,
                hoursPerDay = hpd,
                otMultiplier = mult,
                projects = projects,
                readOnly = true,
                createdAt = updatedTs,
                updatedAt = updatedTs
            )
        }.getOrNull()
    }

    /**
     * Intelligently extracts a share code from raw user input, whether they pasted:
     * - An entire Zalo message containing text, emojis, and a BCC1-... or BCC-XXXXXX code
     * - A bangchamcong://view?code=... deep link
     * - Just the BCC1-... portable token
     * - Just a short BCC-XXXXXX cloud code
     */
    fun extractShareInput(rawInput: String): ExtractedShareInput? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // 1. Check for self-contained portable snapshot token (BCC1-...) anywhere in the text
        val tokenMatch = EMBEDDED_TOKEN_REGEX.find(trimmed)
        if (tokenMatch != null) {
            val board = decodeSnapshotToken(tokenMatch.value)
            if (board != null) {
                return ExtractedShareInput.EmbeddedSnapshot(
                    token = tokenMatch.value,
                    board = board
                )
            }
        }

        // 2. Check for BCC-XXXXXX code anywhere inside a pasted Zalo message or link
        val bccMatch = SHORT_BCC_CODE_REGEX.find(trimmed)
        if (bccMatch != null) {
            return ExtractedShareInput.ShortCode(bccMatch.value.uppercase())
        }

        // 3. Check for bangchamcong://view?code=... link
        val linkRegex = Regex("code=([A-Za-z0-9_\\-]{4,})")
        val linkMatch = linkRegex.find(trimmed)
        if (linkMatch != null) {
            val extracted = linkMatch.groupValues[1]
            if (extracted.startsWith(TOKEN_PREFIX)) {
                val board = decodeSnapshotToken(extracted)
                if (board != null) {
                    return ExtractedShareInput.EmbeddedSnapshot(extracted, board)
                }
            }
            if (GENERIC_SHORT_CODE_REGEX.matches(extracted)) {
                return ExtractedShareInput.ShortCode(extracted.uppercase())
            }
        }

        // 4. Direct short code entry
        val singleToken = trimmed.replace("\\s+".toRegex(), "")
        if (GENERIC_SHORT_CODE_REGEX.matches(singleToken)) {
            return ExtractedShareInput.ShortCode(singleToken.uppercase())
        }

        return null
    }

    private fun decompressSafely(compressed: ByteArray): ByteArray? {
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = gzip.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_DECOMPRESSED_BYTES) return null
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }
}
