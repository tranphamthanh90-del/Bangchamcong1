package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.APP_AUTHOR_NAME
import com.example.data.APP_VERSION_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.Project
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.calcProjectTotals
import com.example.data.calcWeekTotals
import com.example.data.calcWorkerStats
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.data.formatTimestampVN
import com.google.firebase.Timestamp
import java.io.File

object ZaloShareHelper {

    private const val ZALO_PACKAGE = "com.zing.zalo"

    fun buildDeepLink(shareTokenOrCode: String): String =
        "bangchamcong://view?code=${shareTokenOrCode.trim()}"

    fun buildZaloReadOnlyShareMessage(
        scopeTitle: String,
        shareCode: String,
        portableToken: String,
        settings: UserSettings,
        projects: List<Project>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("👁️ THEO DÕI BẢNG CHẤM CÔNG (CHỈ XEM)")
        sb.appendLine("🔒 Quyền hạn: CHỈ XEM — KHÔNG CHỈNH SỬA")
        sb.appendLine("🏗️ Phạm vi: $scopeTitle")
        sb.appendLine("🏷️ Mã bảng: $shareCode")
        sb.appendLine("⏱️ Quy chuẩn: 1 ngày = ${formatNumberVN(settings.hoursPerDay)} tiếng • Hệ số TC: ${formatNumberVN(settings.otMultiplier)}x")
        sb.appendLine("-------------------------")

        projects.forEach { proj ->
            val pTotals = calcProjectTotals(proj, settings.hoursPerDay, settings.otMultiplier)
            sb.appendLine("📌 ${proj.name.uppercase()} (${proj.weeks.size} tuần)")
            val latestWeek = proj.weeks.firstOrNull { it.weekId == proj.activeWeekId } ?: proj.weeks.lastOrNull()
            if (latestWeek != null) {
                sb.appendLine("   • ${latestWeek.name}:")
                latestWeek.workers.forEachIndexed { idx, w ->
                    val st = calcWorkerStats(w, settings.hoursPerDay, settings.otMultiplier)
                    val otPart = if (st.totalOtHours > 0.0) " (TC: ${formatNumberVN(st.totalOtHours)}h)" else ""
                    if (st.wageValid && st.totalSalary != null) {
                        sb.appendLine("     ${idx + 1}. ${w.name} (${w.role}): ${formatNumberVN(st.totalCong)} công$otPart = ${formatMoneyVN(st.totalSalary)}")
                    } else {
                        sb.appendLine("     ${idx + 1}. ${w.name} (${w.role}): ${formatNumberVN(st.totalCong)} công$otPart")
                    }
                }
            }
            if (pTotals.anyWage && pTotals.totalMoney > 0.0) {
                sb.appendLine("   💰 Tổng lương dự án: ${formatMoneyVN(pTotals.totalMoney)}")
            }
        }
        sb.appendLine("-------------------------")
        sb.appendLine("📲 CÁCH XEM TRÊN APP BẢNG CHẤM CÔNG:")
        sb.appendLine("1. Copy tin nhắn này (hoặc mã bên dưới)")
        sb.appendLine("2. Mở app Bảng chấm công -> bấm \"Nhập mã chia sẻ\" -> Dán & Xem ngay")
        sb.appendLine("🔑 MÃ CHIA SẺ:")
        sb.appendLine(portableToken)
        sb.appendLine("-------------------------")
        sb.appendLine("✅ Dữ liệu luôn được lưu tự động để xem lại bất cứ lúc nào.")
        sb.append("— Bảng chấm công v$APP_VERSION_NAME (Tác giả: $APP_AUTHOR_NAME)")
        return sb.toString()
    }

    fun buildWeekTextSummary(
        project: Project,
        week: WeekSheet,
        settings: UserSettings
    ): String {
        val sb = StringBuilder()
        sb.appendLine("🏗️ ${project.name.uppercase()}")
        sb.appendLine("📋 BẢNG CHẤM CÔNG ${week.name.uppercase()}")
        sb.appendLine("(Quy chuẩn: 1 ngày công = ${formatNumberVN(settings.hoursPerDay)} tiếng)")
        sb.appendLine("-------------------------")

        val totals = calcWeekTotals(week, settings.hoursPerDay, settings.otMultiplier)
        week.workers.forEachIndexed { idx, w ->
            val st = calcWorkerStats(w, settings.hoursPerDay, settings.otMultiplier)
            val otPart = if (st.totalOtHours > 0.0) " (TC: ${formatNumberVN(st.totalOtHours)}h)" else ""
            if (st.wageValid && w.wage != null && st.totalSalary != null) {
                sb.appendLine("${idx + 1}. ${w.name} (${w.role}): ${formatNumberVN(st.totalCong)} công$otPart × ${formatMoneyVN(w.wage)} = ${formatMoneyVN(st.totalSalary)}")
            } else {
                sb.appendLine("${idx + 1}. ${w.name} (${w.role}): ${formatNumberVN(st.totalCong)} công$otPart")
            }
        }
        sb.appendLine("-------------------------")
        if (totals.totalOtHours > 0.0) {
            sb.appendLine("⏱️ Tổng tăng ca: ${formatNumberVN(totals.totalOtHours)} giờ")
        }
        if (totals.anyWage && totals.totalMoney > 0.0) {
            sb.appendLine("💰 TỔNG LƯƠNG TUẦN: ${formatMoneyVN(totals.totalMoney)}")
        }
        sb.append("— Bảng chấm công v$APP_VERSION_NAME (Tác giả: $APP_AUTHOR_NAME)")
        return sb.toString()
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun shareTextToZalo(context: Context, text: String, chooserTitle: String = "Chia sẻ qua Zalo (Chỉ xem)") {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Bảng chấm công (Chỉ xem) — $APP_AUTHOR_NAME")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            val zaloIntent = Intent(baseIntent).apply { setPackage(ZALO_PACKAGE) }
            context.startActivity(zaloIntent)
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun shareReadOnlyHtmlViaZalo(
        context: Context,
        scopeTitle: String,
        shareCode: String,
        settings: UserSettings,
        projects: List<Project>
    ) {
        val html = buildStandaloneReadOnlyHtml(
            scopeTitle = scopeTitle,
            shareCode = shareCode,
            settings = settings,
            projects = projects,
            updatedText = formatTimestampVN(Timestamp.now())
        )
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeName = scopeTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(36).ifBlank { "BangChamCong" }
        val file = File(dir, "BangChamCong_ChiXem_${safeName}_$shareCode.html")
        file.writeText(html, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Bảng chấm công (Chỉ xem) — $scopeTitle")
            putExtra(
                Intent.EXTRA_TEXT,
                "👁️ Bảng chấm công CHỈ XEM ($scopeTitle) — Mã: $shareCode — Tác giả: $APP_AUTHOR_NAME"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            val zaloIntent = Intent(baseIntent).apply { setPackage(ZALO_PACKAGE) }
            context.startActivity(zaloIntent)
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(baseIntent, "Gửi file Bảng Công Chỉ Xem qua Zalo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun exportWeekCsvAndShare(
        context: Context,
        project: Project,
        week: WeekSheet,
        settings: UserSettings
    ) {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("DỰ ÁN: ${project.name}", week.name, "Tác giả: $APP_AUTHOR_NAME"))
        rows.add(
            listOf(
                "STT", "HỌ TÊN", "Thợ/phụ",
                "CN", "THỨ 2", "THỨ 3", "THỨ 4", "THỨ 5", "THỨ 6", "THỨ 7",
                "TĂNG CA (GIỜ)", "TỔNG CÔNG", "LƯƠNG/NGÀY", "TỔNG LƯƠNG"
            )
        )
        val totals = calcWeekTotals(week, settings.hoursPerDay, settings.otMultiplier)
        week.workers.forEachIndexed { idx, w ->
            val st = calcWorkerStats(w, settings.hoursPerDay, settings.otMultiplier)
            val dayStrs = DayKey.entries.map { d ->
                val c = w.days[d.key] ?: DayCell()
                when {
                    c.base > 0 && c.ot > 0 -> "${formatNumberVN(c.base)} (+${formatNumberVN(c.ot)}h)"
                    c.base > 0 -> formatNumberVN(c.base)
                    c.ot > 0 -> "${formatNumberVN(c.ot)} tiếng"
                    else -> ""
                }
            }
            rows.add(
                listOf(
                    (idx + 1).toString(),
                    w.name,
                    w.role
                ) + dayStrs + listOf(
                    if (st.totalOtHours > 0) formatNumberVN(st.totalOtHours) else "",
                    if (st.totalCong > 0) formatNumberVN(st.totalCong) else "",
                    if (st.wageValid && w.wage != null) w.wage.toString() else "",
                    if (st.wageValid && st.totalCong > 0 && st.totalSalary != null) Math.round(st.totalSalary).toString() else ""
                )
            )
        }
        rows.add(
            listOf(
                "", "TỔNG CỘNG TUẦN", "", "", "", "", "", "", "", "",
                if (totals.totalOtHours > 0) formatNumberVN(totals.totalOtHours) else "",
                if (totals.totalCong > 0) formatNumberVN(totals.totalCong) else "",
                "",
                if (totals.anyWage && totals.totalMoney > 0) Math.round(totals.totalMoney).toString() else ""
            )
        )

        val csv = "\uFEFF" + rows.joinToString("\r\n") { row ->
            row.joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" }
        }
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeProj = project.name.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(28).ifBlank { "DuAn" }
        val safeWeek = week.name.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(18).ifBlank { "Tuan" }
        val file = File(dir, "Bang_Cham_Cong_${safeProj}_${safeWeek}.csv")
        file.writeText(csv, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Bảng chấm công ${project.name} - ${week.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Xuất file Excel (CSV)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildStandaloneReadOnlyHtml(
        scopeTitle: String,
        shareCode: String,
        settings: UserSettings,
        projects: List<Project>,
        updatedText: String
    ): String {
        val hpd = settings.hoursPerDay
        val mult = settings.otMultiplier
        val sections = buildString {
            projects.forEach { proj ->
                val projTotals = calcProjectTotals(proj, hpd, mult)
                append(
                    """
                    <section class="proj-card">
                      <div class="proj-head">
                        <h2>🏗️ ${escapeHtml(proj.name)}</h2>
                        ${if (proj.note.isNotBlank()) "<p>${escapeHtml(proj.note)}</p>" else ""}
                        <div class="kpis">
                          <div><span>Số tuần</span><strong>${proj.weeks.size}</strong></div>
                          <div><span>Tổng công</span><strong>${formatNumberVN(projTotals.totalCong)}</strong></div>
                          <div><span>Tăng ca</span><strong class="ot">${if (projTotals.totalOtHours > 0) "${formatNumberVN(projTotals.totalOtHours)}h" else "0h"}</strong></div>
                          <div><span>Tổng lương</span><strong class="money">${if (projTotals.anyWage && projTotals.totalMoney > 0) formatMoneyVN(projTotals.totalMoney) else "—"}</strong></div>
                        </div>
                      </div>
                    """.trimIndent()
                )
                proj.weeks.forEach { week ->
                    val wTotals = calcWeekTotals(week, hpd, mult)
                    append("<div class='week-title'>📋 BẢNG CHẤM CÔNG ${escapeHtml(week.name)}</div>")
                    append("<div class='table-wrap'><table><thead><tr>")
                    append("<th>STT</th><th>HỌ TÊN</th><th>Thợ/phụ</th>")
                    DayKey.entries.forEach { append("<th>${it.label}</th>") }
                    append("<th>TC (GIỜ)</th><th>TỔNG CÔNG</th><th>LƯƠNG/NGÀY</th><th>TỔNG LƯƠNG</th>")
                    append("</tr></thead><tbody>")
                    week.workers.forEachIndexed { idx, w ->
                        val st = calcWorkerStats(w, hpd, mult)
                        val roleCls = if (w.role == "phụ") "phu" else "tho"
                        append("<tr>")
                        append("<td>${idx + 1}</td>")
                        append("<td class='left'><strong>${escapeHtml(w.name)}</strong></td>")
                        append("<td><span class='badge $roleCls'>${escapeHtml(w.role)}</span></td>")
                        DayKey.entries.forEach { d ->
                            val c = w.days[d.key] ?: DayCell()
                            val cellHtml = when {
                                c.base > 0 && c.ot > 0 -> "<b>${formatNumberVN(c.base)}</b><br><span class='ot-tag'>+${formatNumberVN(c.ot)}h</span>"
                                c.base > 0 -> "<b>${formatNumberVN(c.base)}</b>"
                                c.ot > 0 -> "<span class='ot-tag'>${formatNumberVN(c.ot)}h</span>"
                                else -> ""
                            }
                            append("<td>$cellHtml</td>")
                        }
                        append("<td class='ot'>${if (st.totalOtHours > 0) "${formatNumberVN(st.totalOtHours)}h" else ""}</td>")
                        append("<td><strong>${if (st.totalCong > 0) formatNumberVN(st.totalCong) else ""}</strong></td>")
                        append("<td class='right'>${if (st.wageValid && w.wage != null) formatMoneyVN(w.wage) else ""}</td>")
                        append("<td class='right money'>${if (st.wageValid && st.totalCong > 0 && st.totalSalary != null) formatMoneyVN(st.totalSalary) else ""}</td>")
                        append("</tr>")
                    }
                    append("</tbody><tfoot><tr>")
                    append("<td colspan='10' class='right money'>TỔNG CỘNG TUẦN</td>")
                    append("<td class='ot'>${if (wTotals.totalOtHours > 0) "${formatNumberVN(wTotals.totalOtHours)}h" else ""}</td>")
                    append("<td>${if (wTotals.totalCong > 0) formatNumberVN(wTotals.totalCong) else ""}</td>")
                    append("<td></td>")
                    append("<td class='right money'>${if (wTotals.anyWage && wTotals.totalMoney > 0) formatMoneyVN(wTotals.totalMoney) else ""}</td>")
                    append("</tr></tfoot></table></div>")
                }
                append("</section>")
            }
        }

        return """
            <!DOCTYPE html>
            <html lang="vi">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Bảng chấm công (Chỉ xem) — ${escapeHtml(scopeTitle)}</title>
              <style>
                *{box-sizing:border-box}
                body{margin:0;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;background:#f3f4f6;color:#111827;padding-bottom:48px}
                .header{background:#1e3a8a;color:#fff;padding:16px}
                .header h1{margin:0;font-size:19px}
                .header .meta{font-size:12.5px;opacity:.92;margin-top:4px}
                .ro-bar{background:#eff6ff;border-bottom:2px solid #93c5fd;color:#1e3a8a;padding:10px 16px;font-size:13px;font-weight:700}
                .wrap{max-width:1080px;margin:14px auto;padding:0 12px}
                .proj-card{background:#fff;border:1px solid #e5e7eb;border-radius:12px;margin-bottom:16px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.06)}
                .proj-head{padding:14px 16px;border-bottom:1px solid #e5e7eb}
                .proj-head h2{margin:0;font-size:17px;color:#b71c1c}
                .proj-head p{margin:4px 0 0;font-size:12.5px;color:#6b7280}
                .kpis{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;margin-top:10px}
                .kpis div{background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:8px}
                .kpis span{display:block;font-size:11px;color:#6b7280}
                .kpis strong{font-size:14px}
                .week-title{padding:12px 16px 6px;font-weight:800;color:#b71c1c;font-size:15px}
                .table-wrap{overflow-x:auto;padding:0 12px 14px}
                table{width:100%;min-width:820px;border-collapse:collapse;font-size:13px}
                th,td{border:1px solid #4b5563;padding:7px 6px;text-align:center}
                thead th{background:#fce5cd;font-weight:800}
                tbody tr:nth-child(even){background:#fafafa}
                tfoot td{background:#fff7ed;font-weight:800;border-top:2px solid #111827}
                .left{text-align:left}.right{text-align:right;white-space:nowrap}
                .money{color:#b71c1c;font-weight:800}.ot{color:#1d4ed8;font-weight:700}
                .ot-tag{display:inline-block;background:#dbeafe;color:#1d4ed8;border-radius:4px;padding:1px 4px;font-size:11px;font-weight:700}
                .badge{padding:2px 7px;border-radius:6px;font-size:11.5px;font-weight:700}
                .tho{background:#dbeafe;color:#1e40af}.phu{background:#fef3c7;color:#92400e}
                footer{text-align:center;color:#4b5563;font-size:12.5px;margin-top:20px}
                footer strong{color:#b71c1c}
                @media (max-width:600px){.kpis{grid-template-columns:repeat(2,1fr)}}
              </style>
            </head>
            <body>
              <div class="header">
                <h1>👁️ BẢNG CHẤM CÔNG — ${escapeHtml(scopeTitle)}</h1>
                <div class="meta">Mã theo dõi trực tuyến: <strong>${escapeHtml(shareCode)}</strong> • Cập nhật: ${escapeHtml(updatedText)} • 1 ngày = ${formatNumberVN(hpd)} tiếng (TC ${formatNumberVN(mult)}x)</div>
              </div>
              <div class="ro-bar">🔒 TÀI LIỆU CHỈ XEM (READ-ONLY) — Không có quyền chỉnh sửa. Để xem cập nhật trực tiếp theo thời gian thực, mở ứng dụng Bảng chấm công và nhập mã ${escapeHtml(shareCode)}.</div>
              <div class="wrap">$sections</div>
              <footer>Bảng chấm công v${escapeHtml(APP_VERSION_NAME)} • Tác giả: <strong>${escapeHtml(APP_AUTHOR_NAME)}</strong></footer>
            </body>
            </html>
        """.trimIndent()
    }
}
