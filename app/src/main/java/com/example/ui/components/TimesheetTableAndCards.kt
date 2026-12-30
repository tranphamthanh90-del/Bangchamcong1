package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.APP_AUTHOR_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.Project
import com.example.data.TotalsSummary
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.data.calcWorkerStats
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.ui.theme.AmberRoleBg
import com.example.ui.theme.AmberRoleText
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SheetFooterCream
import com.example.ui.theme.SheetGridBorder
import com.example.ui.theme.SheetHeaderSand
import com.example.ui.theme.ThoRoleBg
import com.example.ui.theme.ThoRoleText

@Composable
fun AuthorFooterBar(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bảng chấm công • Tác giả: ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = APP_AUTHOR_NAME,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = CrimsonPrimary
                )
            }
        }
    }
}

@Composable
fun WeekSummaryKpiRow(
    totals: TotalsSummary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KpiCard(
            label = "TỔNG CÔNG",
            value = if (totals.totalCong > 0.0) formatNumberVN(totals.totalCong) else "0",
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        KpiCard(
            label = "TĂNG CA",
            value = if (totals.totalOtHours > 0.0) "${formatNumberVN(totals.totalOtHours)} giờ" else "—",
            valueColor = BlueprintNavy,
            modifier = Modifier.weight(1f)
        )
        KpiCard(
            label = "TỔNG LƯƠNG",
            value = if (totals.anyWage && totals.totalMoney > 0.0) formatMoneyVN(totals.totalMoney) else "—",
            valueColor = CrimsonPrimary,
            modifier = Modifier.weight(1.25f)
        )
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TimesheetLedgerTable(
    project: Project,
    week: WeekSheet,
    totals: TotalsSummary,
    hoursPerDay: Double,
    otMultiplier: Double,
    readOnly: Boolean,
    onCellClick: (Worker, DayKey) -> Unit,
    onWorkerClick: (Worker) -> Unit,
    modifier: Modifier = Modifier
) {
    val oneHourCong = formatNumberVN((1.0 / hoursPerDay.coerceAtLeast(1.0)) * otMultiplier)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = project.name.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "BẢNG CHẤM CÔNG ${week.name.uppercase()}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (readOnly) BlueprintNavy else CrimsonPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = AmberRoleBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "1 ngày = ${formatNumberVN(hoursPerDay)} tiếng • 1h tăng ca = $oneHourCong công (${formatNumberVN(otMultiplier)}x)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberRoleText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Horizontally scrollable spreadsheet grid
            val hScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
                    .padding(start = 10.dp, end = 10.dp, bottom = 14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier
                        .background(SheetHeaderSand)
                        .border(1.dp, SheetGridBorder)
                ) {
                    TableHeaderCell("STT", 42.dp)
                    TableHeaderCell("HỌ TÊN", 140.dp)
                    TableHeaderCell("THỢ/PHỤ", 70.dp)
                    DayKey.entries.forEach { day ->
                        TableHeaderCell(day.label, 68.dp)
                    }
                    TableHeaderCell("TC (GIỜ)", 70.dp)
                    TableHeaderCell("TỔNG\nCÔNG", 70.dp)
                    TableHeaderCell("LƯƠNG/NGÀY", 112.dp)
                    TableHeaderCell("TỔNG LƯƠNG", 122.dp)
                }

                // Data Rows
                if (week.workers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(1102.dp)
                            .border(0.5.dp, SheetGridBorder)
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (readOnly) "Tuần này chưa có dữ liệu nhân sự." else "Chưa có thợ/phụ — nhấn \"+ Thêm thợ/phụ\" để bắt đầu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    week.workers.forEachIndexed { idx, worker ->
                        val stats = calcWorkerStats(worker, hoursPerDay, otMultiplier)
                        val rowBg = if (idx % 2 == 1) Color(0xFFFAFAFA) else Color.White

                        Row(
                            modifier = Modifier
                                .background(rowBg)
                                .border(0.5.dp, SheetGridBorder),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // STT
                            TableBodyCell(width = 42.dp) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            // Name
                            TableBodyCell(
                                width = 140.dp,
                                alignment = Alignment.CenterStart,
                                clickable = !readOnly,
                                onClick = { onWorkerClick(worker) }
                            ) {
                                Text(
                                    text = worker.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                            // Role
                            TableBodyCell(width = 70.dp) {
                                RoleBadge(role = worker.role)
                            }
                            // 7 Day cells
                            DayKey.entries.forEach { day ->
                                val cell = worker.days[day.key] ?: DayCell()
                                TableBodyCell(
                                    width = 68.dp,
                                    clickable = !readOnly,
                                    onClick = { onCellClick(worker, day) }
                                ) {
                                    DayCellContent(cell = cell)
                                }
                            }
                            // OT sum
                            TableBodyCell(width = 70.dp, bg = Color(0xFFF8FAFC)) {
                                Text(
                                    text = if (stats.totalOtHours > 0) "${formatNumberVN(stats.totalOtHours)}h" else "",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = BlueprintNavy
                                )
                            }
                            // Total Cong
                            TableBodyCell(width = 70.dp, bg = Color(0xFFF9FAFB)) {
                                Text(
                                    text = if (stats.totalCong > 0) formatNumberVN(stats.totalCong) else "",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            // Daily Wage
                            TableBodyCell(
                                width = 112.dp,
                                alignment = Alignment.CenterEnd,
                                clickable = !readOnly,
                                onClick = { onWorkerClick(worker) }
                            ) {
                                Text(
                                    text = if (stats.wageValid && worker.wage != null) formatMoneyVN(worker.wage) else "",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                            // Total Salary
                            TableBodyCell(
                                width = 122.dp,
                                alignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = if (stats.wageValid && stats.totalCong > 0 && stats.totalSalary != null) {
                                        formatMoneyVN(stats.totalSalary)
                                    } else "",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = CrimsonPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Footer Total Row
                Row(
                    modifier = Modifier
                        .background(SheetFooterCream)
                        .border(1.5.dp, Color(0xFF1F2937)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(728.dp) // 42 + 140 + 70 + 7*68
                            .heightIn(min = 44.dp)
                            .border(0.5.dp, SheetGridBorder)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "TỔNG CỘNG TUẦN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CrimsonPrimary
                        )
                    }
                    TableBodyCell(width = 70.dp) {
                        Text(
                            text = if (totals.totalOtHours > 0) "${formatNumberVN(totals.totalOtHours)}h" else "",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = BlueprintNavy
                        )
                    }
                    TableBodyCell(width = 70.dp) {
                        Text(
                            text = if (totals.totalCong > 0) formatNumberVN(totals.totalCong) else "",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TableBodyCell(width = 112.dp) {}
                    TableBodyCell(width = 122.dp, alignment = Alignment.CenterEnd) {
                        Text(
                            text = if (totals.anyWage && totals.totalMoney > 0) formatMoneyVN(totals.totalMoney) else "",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = CrimsonPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 44.dp)
            .border(0.5.dp, SheetGridBorder)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF111827),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TableBodyCell(
    width: Dp,
    bg: Color = Color.Transparent,
    alignment: Alignment = Alignment.Center,
    clickable: Boolean = false,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val clickMod = if (clickable) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 48.dp)
            .background(bg)
            .border(0.5.dp, SheetGridBorder)
            .then(clickMod)
            .padding(vertical = 4.dp),
        contentAlignment = alignment
    ) {
        content()
    }
}

@Composable
private fun DayCellContent(cell: DayCell) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (cell.base > 0.0) {
            Text(
                text = formatNumberVN(cell.base),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (cell.ot > 0.0) {
            Surface(
                color = ThoRoleBg,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = if (cell.base > 0.0) "+${formatNumberVN(cell.ot)}h" else "${formatNumberVN(cell.ot)}h",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = BlueprintNavy,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun RoleBadge(role: String) {
    val isPhu = role == "phụ"
    Surface(
        color = if (isPhu) AmberRoleBg else ThoRoleBg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = if (isPhu) "phụ" else "thợ",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isPhu) AmberRoleText else ThoRoleText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkerCardsList(
    week: WeekSheet,
    hoursPerDay: Double,
    otMultiplier: Double,
    readOnly: Boolean,
    onCellClick: (Worker, DayKey) -> Unit,
    onWorkerClick: (Worker) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (week.workers.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (readOnly) "Tuần này chưa có dữ liệu nhân sự." else "Chưa có thợ/phụ — nhấn \"+ Thêm thợ/phụ\" để thêm mới.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        }

        week.workers.forEachIndexed { idx, worker ->
            val stats = calcWorkerStats(worker, hoursPerDay, otMultiplier)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("worker_card_$idx")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${worker.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoleBadge(role = worker.role)
                                val wageText = if (stats.wageValid && worker.wage != null) {
                                    "Lương: ${formatMoneyVN(worker.wage)}/ngày"
                                } else if (readOnly) {
                                    "Chưa nhập lương/ngày"
                                } else {
                                    "+ Nhập lương/ngày"
                                }
                                Text(
                                    text = wageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (readOnly) MaterialTheme.colorScheme.onSurfaceVariant else BlueprintNavy,
                                    textDecoration = if (readOnly) TextDecoration.None else TextDecoration.Underline,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = if (!readOnly) {
                                        Modifier.clickable { onWorkerClick(worker) }
                                    } else Modifier
                                )
                            }
                        }

                        if (!readOnly) {
                            OutlinedButton(
                                onClick = { onWorkerClick(worker) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("edit_worker_button_$idx")
                            ) {
                                Text("Sửa", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DayKey.entries.forEach { day ->
                            val cell = worker.days[day.key] ?: DayCell()
                            val hasWork = cell.base > 0.0
                            val hasOt = cell.ot > 0.0
                            val chipBg = when {
                                hasOt -> BlueprintSoft
                                hasWork -> EmeraldSoft
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val chipBorder = when {
                                hasOt -> Color(0xFF60A5FA)
                                hasWork -> EmeraldBorder
                                else -> MaterialTheme.colorScheme.outline
                            }
                            val chipClick = if (!readOnly) {
                                Modifier.clickable { onCellClick(worker, day) }
                            } else Modifier

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .width(74.dp)
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(chipBg)
                                    .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
                                    .then(chipClick)
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = day.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        hasWork -> formatNumberVN(cell.base)
                                        hasOt -> "0"
                                        else -> "—"
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (hasOt) {
                                    Text(
                                        text = "+${formatNumberVN(cell.ot)}h",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = BlueprintNavy
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Tổng công: ${if (stats.totalCong > 0) formatNumberVN(stats.totalCong) else "0"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (stats.totalOtHours > 0) {
                                Text(
                                    text = "TC: ${formatNumberVN(stats.totalOtHours)}h",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BlueprintNavy
                                )
                            }
                        }
                        if (stats.wageValid && stats.totalCong > 0 && stats.totalSalary != null) {
                            Text(
                                text = formatMoneyVN(stats.totalSalary),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = CrimsonPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
