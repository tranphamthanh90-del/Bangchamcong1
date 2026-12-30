package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.Project
import com.example.data.UserSettings
import com.example.data.Worker
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CellAttendanceSheet(
    worker: Worker,
    dayKey: DayKey,
    hoursPerDay: Double,
    otMultiplier: Double,
    onDismiss: () -> Unit,
    onSave: (base: Double, ot: Double) -> Unit
) {
    val initialCell = worker.days[dayKey.key] ?: DayCell()
    var baseText by remember(worker.workerId, dayKey) {
        mutableStateOf(if (initialCell.base > 0.0) formatNumberVN(initialCell.base).replace(',', '.') else "")
    }
    var otText by remember(worker.workerId, dayKey) {
        mutableStateOf(if (initialCell.ot > 0.0) formatNumberVN(initialCell.ot).replace(',', '.') else "")
    }

    val baseVal = baseText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otVal = otText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otCong = (otVal / hoursPerDay.coerceAtLeast(1.0)) * otMultiplier
    val totalCong = baseVal + otCong
    val totalHours = baseVal * hoursPerDay + otVal

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${worker.name} — ${dayKey.label}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // 1. Base attendance
            Text(
                text = "1. Công chính (1 ngày = ${formatNumberVN(hoursPerDay)} tiếng)",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val quickBaseOptions = listOf(
                    "" to "Bỏ trống",
                    "0.5" to "0,5 công",
                    "1" to "1 công",
                    "1.5" to "1,5 công"
                )
                quickBaseOptions.forEach { (raw, label) ->
                    val selected = if (raw.isEmpty()) baseVal == 0.0 else raw.toDoubleOrNull() == baseVal
                    FilterChip(
                        selected = selected,
                        onClick = { baseText = raw },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            OutlinedTextField(
                value = baseText,
                onValueChange = { baseText = it },
                label = { Text("Số công chính (VD: 1, 0.5, 1.5)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_base_cong")
            )

            // 2. Overtime hours
            Text(
                text = "2. Số tiếng tăng ca / giờ lẻ (có thể bỏ trống)",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val quickOtOptions = listOf(
                    "" to "Bỏ trống",
                    "1" to "+1h",
                    "1.5" to "+1,5h",
                    "2" to "+2h",
                    "2.5" to "+2,5h",
                    "3" to "+3h",
                    "4" to "+4h",
                    "5" to "+5h"
                )
                quickOtOptions.forEach { (raw, label) ->
                    val selected = if (raw.isEmpty()) otVal == 0.0 else raw.toDoubleOrNull() == otVal
                    FilterChip(
                        selected = selected,
                        onClick = { otText = raw },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BlueprintNavy,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            OutlinedTextField(
                value = otText,
                onValueChange = { otText = it },
                label = { Text("Số tiếng tăng ca (VD: 1, 2, 3.5)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_ot_hours")
            )

            // Live calculation preview
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Công chính: ${if (baseVal > 0) "${formatNumberVN(baseVal)} công (${formatNumberVN(baseVal * hoursPerDay)} tiếng)" else "Bỏ trống"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Tăng ca: ${if (otVal > 0) "${formatNumberVN(otVal)} tiếng = ${formatNumberVN(otCong)} công (${formatNumberVN(otMultiplier)}x)" else "Bỏ trống"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    val payPart = if (worker.wage != null && worker.wage > 0L) {
                        " • Thành tiền: ${formatMoneyVN(totalCong * worker.wage.toDouble())}"
                    } else {
                        " • Chưa nhập lương/ngày"
                    }
                    Text(
                        text = "Tổng ngày: ${formatNumberVN(totalCong)} công (${formatNumberVN(totalHours)} tiếng)$payPart",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        baseText = ""
                        otText = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Xóa trống")
                }
                Button(
                    onClick = { onSave(baseVal, otVal) },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("save_attendance_button")
                ) {
                    Text("Lưu công")
                }
            }
        }
    }
}

@Composable
fun ProjectEditorDialog(
    editingProject: Project?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, note: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember(editingProject) { mutableStateOf(editingProject?.name.orEmpty()) }
    var note by remember(editingProject) { mutableStateOf(editingProject?.note.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && editingProject != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa dự án công trình?") },
            text = { Text("Bạn chắc chắn muốn xóa toàn bộ dữ liệu chấm công của \"${editingProject.name}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Xóa vĩnh viễn") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Hủy") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingProject == null) "Thêm dự án công trình" else "Sửa dự án công trình",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên dự án công trình") },
                    placeholder = { Text("VD: Công trình Tân Phú") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Địa chỉ / Ghi chú (không bắt buộc)") },
                    placeholder = { Text("VD: Nhà phố 3 tầng - Quận Tân Phú") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_note_input")
                )
                if (editingProject != null && canDelete && onDelete != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                    ) {
                        Text("Xóa dự án này")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, note) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("save_project_button")
            ) {
                Text("Lưu công trình")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun WorkerEditorDialog(
    editingWorker: Worker?,
    onDismiss: () -> Unit,
    onSave: (name: String, role: String, wage: Long?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember(editingWorker) { mutableStateOf(editingWorker?.name.orEmpty()) }
    var role by remember(editingWorker) { mutableStateOf(editingWorker?.role ?: "thợ") }
    var wageText by remember(editingWorker) {
        mutableStateOf(editingWorker?.wage?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && editingWorker != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa nhân sự?") },
            text = { Text("Xóa \"${editingWorker.name}\" khỏi bảng công tuần này?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Hủy") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingWorker == null) "Thêm thợ / phụ mới" else "Sửa thông tin thợ/phụ",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Họ và tên") },
                    placeholder = { Text("VD: Nguyễn Văn A") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_name_input")
                )
                Text("Phân loại", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = role == "thợ",
                        onClick = { role = "thợ" },
                        label = { Text("Thợ") }
                    )
                    FilterChip(
                        selected = role == "phụ",
                        onClick = { role = "phụ" },
                        label = { Text("Phụ") }
                    )
                }
                OutlinedTextField(
                    value = wageText,
                    onValueChange = { input -> wageText = input.filter { it.isDigit() } },
                    label = { Text("Lương / ngày (VNĐ — có thể bỏ trống)") },
                    placeholder = { Text("VD: 600000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("worker_wage_input")
                )
                if (editingWorker != null && onDelete != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                    ) {
                        Text("Xóa khỏi tuần này")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, role, wageText.toLongOrNull()) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("save_worker_button")
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun SettingsDialog(
    settings: UserSettings,
    activeWeekName: String?,
    canDeleteWeek: Boolean,
    showSignOut: Boolean,
    onDismiss: () -> Unit,
    onSave: (hoursPerDay: Double, otMultiplier: Double, weekName: String?) -> Unit,
    onOpenLocalBackup: () -> Unit,
    onDeleteWeek: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    var hpdText by remember(settings) {
        mutableStateOf(formatNumberVN(settings.hoursPerDay).replace(',', '.'))
    }
    var otMult by remember(settings) { mutableStateOf(settings.otMultiplier) }
    var weekName by remember(activeWeekName) { mutableStateOf(activeWeekName.orEmpty()) }
    var confirmDeleteWeek by remember { mutableStateOf(false) }

    if (confirmDeleteWeek && onDeleteWeek != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteWeek = false },
            title = { Text("Xóa tuần này?") },
            text = { Text("Bạn chắc chắn muốn xóa \"$activeWeekName\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteWeek = false
                        onDeleteWeek()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Xóa tuần") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteWeek = false }) { Text("Hủy") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cài đặt tính công", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = hpdText,
                    onValueChange = { hpdText = it },
                    label = { Text("Số tiếng cho 1 ngày công chuẩn") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Hệ số nhân giờ tăng ca", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.0 to "1.0x", 1.5 to "1.5x", 2.0 to "2.0x").forEach { (value, label) ->
                        FilterChip(
                            selected = otMult == value,
                            onClick = { otMult = value },
                            label = { Text(label) }
                        )
                    }
                }
                if (activeWeekName != null) {
                    OutlinedTextField(
                        value = weekName,
                        onValueChange = { weekName = it },
                        label = { Text("Tên tuần hiện tại") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (canDeleteWeek && onDeleteWeek != null) {
                        TextButton(
                            onClick = { confirmDeleteWeek = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                        ) {
                            Text("Xóa tuần này")
                        }
                    }
                }
                HorizontalDivider()
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenLocalBackup()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_local_backup_button")
                ) {
                    Text("Sao lưu & Khôi phục dữ liệu về máy (.json)", color = BlueprintNavy, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Bảng chấm công v${com.example.data.APP_VERSION_NAME} • Tác giả: ${com.example.data.APP_AUTHOR_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showSignOut) {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Đăng xuất tài khoản Google", color = DangerRed)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hpd = hpdText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 24.0) ?: 8.0
                    onSave(hpd, otMult, if (activeWeekName != null) weekName else null)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("save_settings_button")
            ) {
                Text("Lưu cài đặt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}
