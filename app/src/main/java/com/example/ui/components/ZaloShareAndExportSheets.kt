package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.UserSettings
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ZaloBlue
import com.example.util.ExtractedShareInput
import com.example.util.ShareCodeCodec
import com.example.util.ZaloShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZaloShareReadOnlySheet(
    projects: List<Project>,
    settings: UserSettings,
    initialProjectId: String?,
    isCloudMode: Boolean,
    isSaving: Boolean,
    onEnsureSaved: (
        scopeProjectId: String?,
        onDone: (code: String, portableToken: String, scopeTitle: String, scopeProjects: List<Project>) -> Unit
    ) -> Unit,
    onShareMessageZalo: (code: String, portableToken: String, scopeTitle: String, scopeProjects: List<Project>) -> Unit,
    onShareHtmlFileZalo: (code: String, scopeTitle: String, scopeProjects: List<Project>) -> Unit,
    onCopyShareMessage: (code: String, portableToken: String, scopeTitle: String, scopeProjects: List<Project>) -> Unit,
    onCopyPortableCodeOnly: (code: String, portableToken: String) -> Unit,
    onPreviewReadOnly: (code: String, portableToken: String) -> Unit,
    onDismiss: () -> Unit
) {
    // null = ALL projects; non-null = specific projectId
    var selectedProjectId by remember(initialProjectId, projects) {
        mutableStateOf(
            if (initialProjectId != null && projects.any { it.id == initialProjectId }) initialProjectId
            else if (projects.size == 1) projects.first().id
            else null
        )
    }

    var savedShareCode by remember(selectedProjectId, projects, settings) {
        mutableStateOf(
            if (selectedProjectId != null) {
                projects.firstOrNull { it.id == selectedProjectId }?.shareCode.orEmpty()
            } else {
                settings.allProjectsShareCode
            }
        )
    }
    var savedPortableToken by remember(selectedProjectId) { mutableStateOf("") }

    // Automatically save snapshot immediately whenever the sheet opens or scope changes,
    // ensuring the Zalo shared snapshot is ALWAYS saved for viewers!
    LaunchedEffect(selectedProjectId) {
        onEnsureSaved(selectedProjectId) { code, token, _, _ ->
            savedShareCode = code
            savedPortableToken = token
        }
    }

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = ZaloBlue
                )
                Text(
                    text = "Chia sẻ qua Zalo (Chỉ xem)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Always-saved status badge
            Surface(
                color = EmeraldSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = EmeraldSuccess,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = EmeraldSuccess
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isSaving -> "Đang tự động lưu bản chỉ xem..."
                                isCloudMode -> "Luôn luôn lưu trực tuyến • Tự động cập nhật"
                                else -> "Luôn luôn lưu bản chỉ xem • Dùng được trên máy khác"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldSuccess
                        )
                        Text(
                            text = "Người nhận chỉ cần copy tin nhắn Zalo (hoặc mã chia sẻ) rồi dán vào mục \"Nhập mã chia sẻ\" trên app là xem ngay — không có quyền chỉnh sửa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF065F46)
                        )
                    }
                }
            }

            // Scope selection
            Text("Chọn phạm vi chia sẻ:", style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                projects.forEach { proj ->
                    FilterChip(
                        selected = selectedProjectId == proj.id,
                        onClick = { selectedProjectId = proj.id },
                        label = { Text("Dự án: ${proj.name}") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (projects.size > 1) {
                    FilterChip(
                        selected = selectedProjectId == null,
                        onClick = { selectedProjectId = null },
                        label = { Text("Toàn bộ các dự án (${projects.size} dự án)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Share code display box
            Surface(
                color = BlueprintSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BlueprintNavy.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "MÃ BẢNG THEO DÕI (ĐÃ LƯU):",
                        style = MaterialTheme.typography.labelSmall,
                        color = BlueprintNavy
                    )
                    Text(
                        text = savedShareCode.ifBlank { "Đang tạo mã lưu..." },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = BlueprintNavy,
                        modifier = Modifier.testTag("zalo_share_code_text")
                    )
                    if (savedPortableToken.isNotBlank()) {
                        Text(
                            text = "Mã gửi máy khác: ${savedPortableToken.take(28)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = BlueprintNavy.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary Zalo Share Button
            Button(
                onClick = {
                    onEnsureSaved(selectedProjectId) { code, token, title, list ->
                        savedShareCode = code
                        savedPortableToken = token
                        onShareMessageZalo(code, token, title, list)
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_zalo_message_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gửi trực tiếp qua Zalo (Chỉ xem)", style = MaterialTheme.typography.titleSmall)
            }

            // Send standalone Read-Only HTML table file via Zalo
            Button(
                onClick = {
                    onEnsureSaved(selectedProjectId) { code, token, title, list ->
                        savedShareCode = code
                        savedPortableToken = token
                        onShareHtmlFileZalo(code, title, list)
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_zalo_html_button")
            ) {
                Icon(Icons.Filled.Description, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gửi file Bảng Công Chỉ Xem (.html) qua Zalo", style = MaterialTheme.typography.titleSmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onEnsureSaved(selectedProjectId) { code, token, title, list ->
                            savedShareCode = code
                            savedPortableToken = token
                            onCopyShareMessage(code, token, title, list)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_zalo_share_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy tin & mã", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        onEnsureSaved(selectedProjectId) { code, token, _, _ ->
                            savedShareCode = code
                            savedPortableToken = token
                            onCopyPortableCodeOnly(code, token)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_portable_code_only_button")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy riêng mã", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            OutlinedButton(
                onClick = {
                    onEnsureSaved(selectedProjectId) { code, token, _, _ ->
                        savedShareCode = code
                        savedPortableToken = token
                        onPreviewReadOnly(code, token)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("preview_readonly_button")
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Xem thử giao diện Chỉ xem")
            }
        }
    }
}

@Composable
fun OpenSharedCodeDialog(
    onDismiss: () -> Unit,
    onOpenCode: (String) -> Unit
) {
    val context = LocalContext.current
    var rawInput by remember { mutableStateOf("") }
    var pasteHint by remember { mutableStateOf<String?>(null) }

    val detected = remember(rawInput) { ShareCodeCodec.extractShareInput(rawInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = BlueprintNavy)
                Text("Nhập mã chia sẻ (Chỉ xem)", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = BlueprintSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Hướng dẫn nhận & theo dõi từ Zalo:",
                            style = MaterialTheme.typography.labelLarge,
                            color = BlueprintNavy
                        )
                        Text(
                            text = "1. Copy tin nhắn chia sẻ từ Zalo (hoặc copy mã BCC1-... / BCC-XXXXXX)\n2. Bấm \"Dán từ bộ nhớ tạm\" bên dưới\n3. Bấm \"Theo dõi ngay\" — bảng sẽ tự động lưu lại để bạn xem bất cứ lúc nào (Chỉ xem, không sửa được).",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlueprintNavy.copy(alpha = 0.9f)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val clip = ZaloShareHelper.readClipboardText(context)
                        if (clip.isNullOrBlank()) {
                            pasteHint = "Bộ nhớ tạm đang trống — hãy Copy tin nhắn hoặc mã trên Zalo trước."
                        } else {
                            rawInput = clip
                            pasteHint = null
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("paste_clipboard_code_button")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, tint = ZaloBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dán mã từ bộ nhớ tạm (Zalo)", color = ZaloBlue, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = rawInput,
                    onValueChange = {
                        rawInput = it
                        pasteHint = null
                    },
                    label = { Text("Dán trọn tin nhắn Zalo hoặc nhập mã chia sẻ") },
                    placeholder = { Text("VD: BCC1-... hoặc BCC-7K4M9P") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_shared_code_input")
                )

                when (val found = detected) {
                    is ExtractedShareInput.EmbeddedSnapshot -> {
                        Surface(
                            color = EmeraldSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldBorder),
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
                                    text = "Đã nhận diện bảng: ${found.board.scopeTitle} (${found.board.shareCode}) — Sẵn sàng xem!",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    is ExtractedShareInput.ShortCode -> {
                        Surface(
                            color = EmeraldSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldBorder),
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
                                    text = "Đã nhận diện mã bảng: ${found.code}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    null -> {
                        if (pasteHint != null) {
                            Text(
                                text = pasteHint.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed
                            )
                        } else if (rawInput.trim().isNotEmpty()) {
                            Text(
                                text = "Chưa tìm thấy mã hợp lệ trong nội dung đã dán. Hãy copy trọn tin nhắn có dòng MÃ CHIA SẺ (BCC1-...) từ Zalo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenCode(rawInput.trim()) },
                enabled = detected != null,
                colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy),
                modifier = Modifier.testTag("confirm_open_shared_code_button")
            ) {
                Text("Theo dõi ngay")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportUtilitiesSheet(
    inProjectDetail: Boolean,
    onShareZalo: () -> Unit,
    onOpenLocalBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onCopyWeekSummary: () -> Unit,
    onClearWeekAttendance: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa trắng ngày công tuần này?") },
            text = { Text("Toàn bộ số công và tăng ca của các thợ/phụ trong tuần đang chọn sẽ được đặt lại về trống.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearWeekAttendance()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Xóa trắng") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Hủy") }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Xuất bảng công & Sao lưu",
                style = MaterialTheme.typography.titleLarge
            )

            Button(
                onClick = {
                    onDismiss()
                    onShareZalo()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Chia sẻ qua Zalo (Chỉ xem — Luôn lưu)")
            }

            Button(
                onClick = {
                    onDismiss()
                    onOpenLocalBackup()
                },
                colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Sao lưu & Khôi phục dữ liệu về máy (.json)")
            }

            if (inProjectDetail) {
                Button(
                    onClick = {
                        onDismiss()
                        onExportCsv()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Xuất file Excel (CSV) tuần này")
                }

                Button(
                    onClick = {
                        onDismiss()
                        onCopyWeekSummary()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Copy báo cáo lương tuần (dạng chữ)")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedButton(
                    onClick = { confirmClear = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Xóa trắng ngày công tuần này", color = DangerRed)
                }
            }
        }
    }
}
