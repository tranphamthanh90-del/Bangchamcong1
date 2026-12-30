package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.APP_AUTHOR_NAME
import com.example.data.Project
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.calcWeekTotals
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.data.formatTimestampVN
import com.example.ui.SharedBoardUiState
import com.example.ui.components.AuthorFooterBar
import com.example.ui.components.TimesheetLedgerTable
import com.example.ui.components.WeekSummaryKpiRow
import com.example.ui.components.WorkerCardsList
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReadOnlyViewerScreen(
    shareCode: String,
    boardState: SharedBoardUiState,
    isLandscapeForced: Boolean,
    onToggleLandscape: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenNewCodeDialog: () -> Unit,
    onExportCsv: (Project, WeekSheet, UserSettings) -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    BackHandler(onBack = onBack)

    var viewMode by remember { mutableStateOf("table") }
    var selectedProjectId by remember(shareCode) { mutableStateOf<String?>(null) }
    var selectedWeekByProject by remember(shareCode) { mutableStateOf<Map<String, String>>(emptyMap()) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeLayout = maxWidth > maxHeight

        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = BlueprintNavy,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("readonly_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(id = R.string.cd_back)
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Bảng chấm công (Chỉ xem)",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Mã: $shareCode • Không có quyền chỉnh sửa",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (!isLandscapeLayout) viewMode = "table"
                                onToggleLandscape()
                            },
                            modifier = Modifier.testTag("readonly_toggle_landscape_icon")
                        ) {
                            Icon(
                                imageVector = if (isLandscapeLayout || isLandscapeForced) {
                                    Icons.Filled.StayCurrentPortrait
                                } else {
                                    Icons.Filled.StayCurrentLandscape
                                },
                                contentDescription = stringResource(
                                    id = if (isLandscapeLayout || isLandscapeForced) {
                                        R.string.cd_rotate_portrait
                                    } else {
                                        R.string.cd_rotate_landscape
                                    }
                                )
                            )
                        }
                        IconButton(
                            onClick = onOpenNewCodeDialog,
                            modifier = Modifier.testTag("readonly_enter_new_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = "Nhập mã chia sẻ mới"
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("readonly_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(id = R.string.cd_refresh)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isLandscapeLayout) {
                    AuthorFooterBar()
                }
            },
            snackbarHost = snackbarHost,
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            ) {
                // Permanent Strictly Read-Only Banner (compact in landscape)
                Surface(
                    color = BlueprintSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 14.dp,
                                    vertical = if (isLandscapeLayout) 5.dp else 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = BlueprintNavy,
                                modifier = Modifier.size(if (isLandscapeLayout) 16.dp else 20.dp)
                            )
                            if (isLandscapeLayout) {
                                val updatedLabel = if (boardState is SharedBoardUiState.Found) {
                                    " • Cập nhật: ${formatTimestampVN(boardState.board.updatedAt ?: boardState.board.createdAt)}"
                                } else ""
                                Text(
                                    text = "CHỈ XEM THEO DÕI (Không thể sửa)$updatedLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BlueprintNavy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(id = R.string.readonly_banner_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BlueprintNavy
                                    )
                                    val subText = when (boardState) {
                                        is SharedBoardUiState.Found ->
                                            "Tự động lưu theo dõi • Cập nhật: ${formatTimestampVN(boardState.board.updatedAt ?: boardState.board.createdAt)}"
                                        is SharedBoardUiState.Loading -> "Đang tải dữ liệu đã lưu..."
                                        else -> stringResource(id = R.string.readonly_banner_sub)
                                    }
                                    Text(
                                        text = subText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BlueprintNavy.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BlueprintBorder)
                    }
                }

                when (boardState) {
                    SharedBoardUiState.Idle, SharedBoardUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = BlueprintNavy)
                                Text("Đang tải bảng chấm công chỉ xem ($shareCode)...")
                            }
                        }
                    }

                    is SharedBoardUiState.NotFound -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Không tìm thấy mã: ${boardState.shareCode}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BlueprintNavy
                                    )
                                    Text(
                                        text = "Nếu bạn nhận bảng công từ một điện thoại khác qua Zalo, hãy nhờ người gửi bấm \"Share Zalo\" rồi bạn copy trọn tin nhắn chứa mã BCC1-... và dán vào mục \"Nhập mã chia sẻ\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onOpenNewCodeDialog,
                                            colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy)
                                        ) {
                                            Text("Nhập mã khác")
                                        }
                                        Button(
                                            onClick = onBack,
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                        ) {
                                            Text("Quay lại")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is SharedBoardUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Không tải được dữ liệu",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = boardState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy)
                                ) {
                                    Text("Thử tải lại")
                                }
                            }
                        }
                    }

                    is SharedBoardUiState.Found -> {
                        val board = boardState.board
                        val projects = board.projects
                        if (projects.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Bảng công được chia sẻ chưa có dự án nào.")
                            }
                        } else {
                            val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.first()
                            val activeWeekId = selectedWeekByProject[activeProject.id]
                                ?: activeProject.activeWeekId.ifBlank { activeProject.weeks.firstOrNull()?.weekId.orEmpty() }
                            val activeWeek = activeProject.weeks.firstOrNull { it.weekId == activeWeekId }
                                ?: activeProject.weeks.firstOrNull()
                                ?: WeekSheet(weekId = "week-1", name = "TUẦN 1")

                            val boardSettings = UserSettings(
                                hoursPerDay = board.hoursPerDay,
                                otMultiplier = board.otMultiplier,
                                viewMode = viewMode
                            )
                            val totals = calcWeekTotals(activeWeek, board.hoursPerDay, board.otMultiplier)

                            if (isLandscapeLayout) {
                                // Compact Landscape Control Strip (Project + Week + KPI + Excel + Portrait toggle)
                                Surface(color = MaterialTheme.colorScheme.surface) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (projects.size > 1) {
                                            projects.forEach { proj ->
                                                FilterChip(
                                                    selected = proj.id == activeProject.id,
                                                    onClick = { selectedProjectId = proj.id },
                                                    label = { Text(proj.name, fontWeight = FontWeight.Bold) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BlueprintNavy,
                                                        selectedLabelColor = Color.White
                                                    )
                                                )
                                            }
                                        }
                                        activeProject.weeks.forEach { w ->
                                            FilterChip(
                                                selected = w.weekId == activeWeek.weekId,
                                                onClick = {
                                                    selectedWeekByProject = selectedWeekByProject + (activeProject.id to w.weekId)
                                                },
                                                label = { Text(w.name, fontWeight = FontWeight.Bold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BlueprintNavy,
                                                    selectedLabelColor = Color.White
                                                )
                                            )
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Công: ${if (totals.totalCong > 0.0) formatNumberVN(totals.totalCong) else "0"}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                                Text(
                                                    text = "Lương: ${if (totals.anyWage && totals.totalMoney > 0.0) formatMoneyVN(totals.totalMoney) else "—"}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CrimsonPrimary
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = { onExportCsv(activeProject, activeWeek, boardSettings) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("readonly_export_csv_button")
                                        ) {
                                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Excel", style = MaterialTheme.typography.labelLarge)
                                        }
                                        FilterChip(
                                            selected = true,
                                            onClick = onToggleLandscape,
                                            leadingIcon = {
                                                Icon(Icons.Filled.StayCurrentPortrait, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Quay dọc", fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = BlueprintNavy,
                                                selectedLabelColor = Color.White,
                                                selectedLeadingIconColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("readonly_landscape_chip")
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TimesheetLedgerTable(
                                        project = activeProject,
                                        week = activeWeek,
                                        totals = totals,
                                        hoursPerDay = board.hoursPerDay,
                                        otMultiplier = board.otMultiplier,
                                        readOnly = true,
                                        isLandscape = true,
                                        onCellClick = { _, _ -> /* Strictly Read-Only */ },
                                        onWorkerClick = { /* Strictly Read-Only */ }
                                    )
                                    Text(
                                        text = "Chế độ chỉ xem (Quay ngang) • Chia sẻ bởi ${board.ownerName} • Tác giả: $APP_AUTHOR_NAME",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                    )
                                }
                            } else {
                                // Portrait Layout
                                if (projects.size > 1) {
                                    Surface(color = MaterialTheme.colorScheme.surface) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            projects.forEach { proj ->
                                                FilterChip(
                                                    selected = proj.id == activeProject.id,
                                                    onClick = { selectedProjectId = proj.id },
                                                    label = { Text(proj.name, fontWeight = FontWeight.Bold) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BlueprintNavy,
                                                        selectedLabelColor = Color.White
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }

                                Surface(color = MaterialTheme.colorScheme.surface) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        activeProject.weeks.forEach { w ->
                                            FilterChip(
                                                selected = w.weekId == activeWeek.weekId,
                                                onClick = {
                                                    selectedWeekByProject = selectedWeekByProject + (activeProject.id to w.weekId)
                                                },
                                                label = { Text(w.name, fontWeight = FontWeight.Bold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BlueprintNavy,
                                                    selectedLabelColor = Color.White
                                                )
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    WeekSummaryKpiRow(totals = totals)

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = viewMode == "table",
                                            onClick = { viewMode = "table" },
                                            leadingIcon = {
                                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Dạng bảng") }
                                        )
                                        FilterChip(
                                            selected = viewMode == "cards",
                                            onClick = { viewMode = "cards" },
                                            leadingIcon = {
                                                Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Dạng thẻ") }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                viewMode = "table"
                                                onToggleLandscape()
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.ScreenRotation,
                                                    contentDescription = null,
                                                    tint = BlueprintNavy,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text("Quay ngang bảng lương", color = BlueprintNavy, fontWeight = FontWeight.Bold)
                                            },
                                            colors = FilterChipDefaults.filterChipColors(containerColor = BlueprintSoft),
                                            border = BorderStroke(1.dp, BlueprintNavy.copy(alpha = 0.35f)),
                                            modifier = Modifier.testTag("readonly_landscape_chip")
                                        )
                                        Button(
                                            onClick = { onExportCsv(activeProject, activeWeek, boardSettings) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("readonly_export_csv_button")
                                        ) {
                                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Tải Excel")
                                        }
                                    }

                                    if (viewMode == "table") {
                                        TimesheetLedgerTable(
                                            project = activeProject,
                                            week = activeWeek,
                                            totals = totals,
                                            hoursPerDay = board.hoursPerDay,
                                            otMultiplier = board.otMultiplier,
                                            readOnly = true,
                                            isLandscape = false,
                                            onCellClick = { _, _ -> /* Strictly Read-Only */ },
                                            onWorkerClick = { /* Strictly Read-Only */ }
                                        )
                                    } else {
                                        WorkerCardsList(
                                            week = activeWeek,
                                            hoursPerDay = board.hoursPerDay,
                                            otMultiplier = board.otMultiplier,
                                            readOnly = true,
                                            onCellClick = { _, _ -> /* Strictly Read-Only */ },
                                            onWorkerClick = { /* Strictly Read-Only */ }
                                        )
                                    }

                                    Text(
                                        text = "Chế độ chỉ xem theo dõi • Chia sẻ bởi ${board.ownerName} • Tác giả ứng dụng: $APP_AUTHOR_NAME",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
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
