package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.formatTimestampVN
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ZaloBlue
import com.example.util.BackupPayload
import com.example.util.LocalBackupEntry
import com.example.util.LocalBackupManager
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalBackupRestoreSheet(
    projects: List<Project>,
    followedBoards: List<SharedBoard>,
    onBuildBackupJson: () -> String?,
    onRestorePayload: (payload: BackupPayload, replaceExisting: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var localBackups by remember { mutableStateOf<List<LocalBackupEntry>>(emptyList()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<BackupPayload?>(null) }
    var pendingSaveJson by remember { mutableStateOf<String?>(null) }

    fun reloadLocalList() {
        scope.launch {
            localBackups = withContext(Dispatchers.IO) {
                LocalBackupManager.listInternalBackups(context)
            }
        }
    }

    LaunchedEffect(Unit) {
        reloadLocalList()
    }

    // SAF CreateDocument launcher: lets user save .json backup anywhere on device (zero permissions)
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val json = pendingSaveJson
        pendingSaveJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                LocalBackupManager.saveInternalSnapshot(context, jsonText = json)
                LocalBackupManager.writeBackupToUri(context, uri, json)
            }
            res.onSuccess {
                statusBanner = "Đã lưu file sao lưu về máy thành công!"
                onShowMessage("Đã lưu file sao lưu (.json) về máy!")
                reloadLocalList()
            }.onFailure { err ->
                onShowMessage("Không lưu được file: ${err.localizedMessage ?: "Thử lại"}")
            }
        }
    }

    // SAF OpenDocument launcher: lets user pick any .json backup file from device to restore
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                LocalBackupManager.readBackupFromUri(context, uri)
                    .mapCatching { text -> LocalBackupManager.parseBackup(text).getOrThrow() }
            }
            parsed.onSuccess { payload ->
                pendingRestore = payload
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "File không hợp lệ hoặc bị hỏng.")
            }
        }
    }

    // Confirmation dialog before restoring a backup payload
    pendingRestore?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, tint = BlueprintNavy)
                    Text("Khôi phục dữ liệu sao lưu", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = BlueprintSoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BlueprintBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Thông tin bản sao lưu:",
                                style = MaterialTheme.typography.labelLarge,
                                color = BlueprintNavy
                            )
                            Text(
                                text = "• ${payload.projects.size} công trình (${payload.totalWeeksCount} tuần, ${payload.totalWorkersCount} lượt thợ/phụ)",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlueprintNavy
                            )
                            if (payload.followedBoards.isNotEmpty()) {
                                Text(
                                    text = "• ${payload.followedBoards.size} bảng đang theo dõi (Chỉ xem)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BlueprintNavy
                                )
                            }
                            Text(
                                text = "• Lưu lúc: ${formatTimestampVN(Timestamp(Date(payload.exportedAtMs)))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlueprintNavy.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Text(
                        text = "Chọn cách khôi phục:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "• Gộp thêm (Khuyên dùng): Giữ nguyên công trình đang có và nạp thêm từ bản sao lưu.\n• Thay thế toàn bộ: Xóa dữ liệu hiện tại và khôi phục y hệt bản sao lưu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            val target = payload
                            pendingRestore = null
                            onRestorePayload(target, false)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_restore_merge_button")
                    ) {
                        Text("Gộp thêm vào dữ liệu hiện tại")
                    }

                    OutlinedButton(
                        onClick = {
                            val target = payload
                            pendingRestore = null
                            onRestorePayload(target, true)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_restore_replace_button")
                    ) {
                        Text("Thay thế toàn bộ dữ liệu", color = DangerRed)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Hủy") }
            }
        )
    }

    val totalWeeks = projects.sumOf { it.weeks.size }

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Backup,
                    contentDescription = null,
                    tint = EmeraldSuccess
                )
                Text(
                    text = "Sao lưu & Khôi phục về máy",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Current data summary card
            Surface(
                color = EmeraldSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Dữ liệu sẵn sàng sao lưu trên máy:",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSuccess
                    )
                    Text(
                        text = "${projects.size} công trình • $totalWeeks tuần chấm công • ${followedBoards.size} bảng đang theo dõi",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF065F46)
                    )
                    Text(
                        text = "File sao lưu (.json) lưu trực tiếp vào bộ nhớ máy để phòng đổi điện thoại hoặc cài lại app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF065F46).copy(alpha = 0.9f)
                    )
                }
            }

            if (statusBanner != null) {
                Surface(
                    color = BlueprintSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BlueprintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BlueprintNavy
                        )
                    }
                }
            }

            // 1. Quick 1-tap Save to Downloads
            Button(
                onClick = {
                    val json = onBuildBackupJson()
                    if (json == null) {
                        onShowMessage("Chưa có dữ liệu sẵn sàng để sao lưu.")
                        return@Button
                    }
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            LocalBackupManager.saveQuickBackupToDevice(
                                context = context,
                                jsonText = json,
                                projectsCount = projects.size,
                                followedCount = followedBoards.size
                            )
                        }
                        res.onSuccess { location ->
                            statusBanner = "Đã sao lưu về máy: $location"
                            onShowMessage("Đã sao lưu về máy thành công!")
                            reloadLocalList()
                        }.onFailure { err ->
                            onShowMessage("Lỗi sao lưu: ${err.localizedMessage ?: "Thử lại"}")
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("quick_backup_downloads_button")
            ) {
                Icon(Icons.Filled.SaveAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sao lưu nhanh về máy (Thư mục Tải xuống)", style = MaterialTheme.typography.titleSmall)
            }

            // 2. Choose custom folder via Android SAF
            Button(
                onClick = {
                    val json = onBuildBackupJson()
                    if (json == null) {
                        onShowMessage("Chưa có dữ liệu sẵn sàng để sao lưu.")
                        return@Button
                    }
                    pendingSaveJson = json
                    createBackupLauncher.launch(LocalBackupManager.defaultBackupFileName())
                },
                colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("saf_save_backup_button")
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chọn thư mục lưu file sao lưu (.json)", style = MaterialTheme.typography.titleSmall)
            }

            // 3. Share backup file to Zalo "Cloud của tôi" or Drive
            OutlinedButton(
                onClick = {
                    val json = onBuildBackupJson()
                    if (json == null) {
                        onShowMessage("Chưa có dữ liệu sẵn sàng để sao lưu.")
                        return@OutlinedButton
                    }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            LocalBackupManager.saveInternalSnapshot(context, jsonText = json)
                        }
                        LocalBackupManager.shareBackupFile(context, json)
                        reloadLocalList()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_backup_file_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = ZaloBlue, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gửi file sao lưu (.json) qua Zalo / Drive", color = ZaloBlue, fontWeight = FontWeight.SemiBold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

            // 4. Restore from .json file on device
            Text(
                text = "Khôi phục dữ liệu đã sao lưu",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Button(
                onClick = {
                    openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("restore_backup_file_button")
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chọn file sao lưu trên máy (.json) để khôi phục", style = MaterialTheme.typography.titleSmall)
            }

            // 5. Recent on-device quick restore points
            if (localBackups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Bản sao lưu gần đây trên máy (${localBackups.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    localBackups.take(5).forEachIndexed { idx, entry ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formatTimestampVN(Timestamp(Date(entry.savedAtMs))),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${entry.projectsCount} công trình • ${entry.followedCount} theo dõi • ${(entry.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val parsed = withContext(Dispatchers.IO) {
                                                LocalBackupManager.readInternalBackup(entry.filePath)
                                                    .mapCatching { LocalBackupManager.parseBackup(it).getOrThrow() }
                                            }
                                            parsed.onSuccess { pendingRestore = it }
                                                .onFailure { onShowMessage("Không đọc được bản sao lưu này.") }
                                        }
                                    },
                                    modifier = Modifier.testTag("restore_snapshot_$idx")
                                ) {
                                    Text("Khôi phục", color = BlueprintNavy, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                LocalBackupManager.deleteInternalBackup(entry.filePath)
                                            }
                                            reloadLocalList()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Xóa bản sao lưu",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
