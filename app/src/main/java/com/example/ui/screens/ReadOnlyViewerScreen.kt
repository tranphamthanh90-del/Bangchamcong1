package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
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
import com.example.data.formatTimestampVN
import com.example.ui.SharedBoardUiState
import com.example.ui.components.AuthorFooterBar
import com.example.ui.components.TimesheetLedgerTable
import com.example.ui.components.WeekSummaryKpiRow
import com.example.ui.components.WorkerCardsList
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadOnlyViewerScreen(
    shareCode: String,
    boardState: SharedBoardUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExportCsv: (Project, WeekSheet, UserSettings) -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    BackHandler(onBack = onBack)

    var viewMode by remember { mutableStateOf("table") }
    var selectedProjectId by remember(shareCode) { mutableStateOf<String?>(null) }
    var selectedWeekByProject by remember(shareCode) { mutableStateOf<Map<String, String>>(emptyMap()) }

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
        bottomBar = { AuthorFooterBar() },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Permanent Strictly Read-Only Banner
            Surface(
                color = BlueprintSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = BlueprintNavy,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.readonly_banner_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = BlueprintNavy
                            )
                            val subText = when (boardState) {
                                is SharedBoardUiState.Found ->
                                    "Tự động đồng bộ trực tuyến • Cập nhật: ${formatTimestampVN(boardState.board.updatedAt ?: boardState.board.createdAt)}"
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
                                    text = "Vui lòng kiểm tra lại mã chia sẻ Zalo từ chủ bảng công.",
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onBack,
                                    colors = ButtonDefaults.buttonColors(containerColor = BlueprintNavy)
                                ) {
                                    Text("Quay lại")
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

                        // Project Switcher (only if multiple projects were shared)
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

                        // Week Selector Bar (NO "+ Tuần mới" button in Read-Only mode!)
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                }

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
