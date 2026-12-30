package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.example.data.DayKey
import com.example.data.Project
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.data.calcWeekTotals
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.ui.components.AuthorFooterBar
import com.example.ui.components.TimesheetLedgerTable
import com.example.ui.components.WeekSummaryKpiRow
import com.example.ui.components.WorkerCardsList
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ZaloBlue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    project: Project,
    settings: UserSettings,
    isLandscapeForced: Boolean,
    onToggleLandscape: () -> Unit,
    onBack: () -> Unit,
    onSelectWeek: (String) -> Unit,
    onAddWeek: () -> Unit,
    onSetViewMode: (String) -> Unit,
    onAddWorker: () -> Unit,
    onEditWorker: (Worker) -> Unit,
    onEditCell: (Worker, DayKey) -> Unit,
    onShareZalo: () -> Unit,
    onOpenSharedCodeDialog: () -> Unit,
    onCopySummary: (WeekSheet) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExport: () -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    BackHandler(onBack = onBack)

    val activeWeek = project.weeks.firstOrNull { it.weekId == project.activeWeekId }
        ?: project.weeks.firstOrNull()
        ?: WeekSheet(weekId = "week-1", name = "TUẦN 1", workers = emptyList())

    val totals = calcWeekTotals(activeWeek, settings.hoursPerDay, settings.otMultiplier)
    val isTableMode = settings.viewMode != "cards"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeLayout = maxWidth > maxHeight

        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CrimsonPrimary,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button")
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
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "1 ngày = ${formatNumberVN(settings.hoursPerDay)} tiếng • TC ${formatNumberVN(settings.otMultiplier)}x • $APP_AUTHOR_NAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (!isLandscapeLayout && !isTableMode) {
                                    onSetViewMode("table")
                                }
                                onToggleLandscape()
                            },
                            modifier = Modifier.testTag("detail_toggle_landscape_icon")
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
                            onClick = onShareZalo,
                            modifier = Modifier.testTag("detail_share_zalo_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(id = R.string.cd_share_zalo)
                            )
                        }
                        IconButton(
                            onClick = onOpenSharedCodeDialog,
                            modifier = Modifier.testTag("detail_open_shared_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = stringResource(id = R.string.cd_open_shared)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("detail_settings_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(id = R.string.cd_settings)
                            )
                        }
                        IconButton(
                            onClick = onOpenExport,
                            modifier = Modifier.testTag("detail_export_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = stringResource(id = R.string.cd_export)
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
                if (isLandscapeLayout) {
                    // Compact single-row Landscape Control Strip for maximum payroll table height
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                project.weeks.forEach { w ->
                                    val selected = w.weekId == activeWeek.weekId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectWeek(w.weekId) },
                                        label = { Text(w.name, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CrimsonPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = onAddWeek,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = BlueprintNavy,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Tuần", color = BlueprintNavy, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(containerColor = BlueprintSoft),
                                    border = BorderStroke(1.dp, BlueprintNavy.copy(alpha = 0.3f)),
                                    modifier = Modifier.testTag("add_week_chip")
                                )

                                // Compact KPI Summary Pill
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
                                        if (totals.totalOtHours > 0.0) {
                                            Text(
                                                text = "TC: ${formatNumberVN(totals.totalOtHours)}h",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BlueprintNavy
                                            )
                                        }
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
                                    onClick = onAddWorker,
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("add_worker_button")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Thêm thợ", style = MaterialTheme.typography.labelLarge)
                                }

                                Button(
                                    onClick = onShareZalo,
                                    colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("detail_share_zalo_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share Zalo", style = MaterialTheme.typography.labelLarge)
                                }

                                FilterChip(
                                    selected = true,
                                    onClick = onToggleLandscape,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.StayCurrentPortrait,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Quay dọc", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BlueprintNavy,
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("detail_landscape_chip")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }

                    // Full-width Landscape Payroll Table body
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimesheetLedgerTable(
                            project = project,
                            week = activeWeek,
                            totals = totals,
                            hoursPerDay = settings.hoursPerDay,
                            otMultiplier = settings.otMultiplier,
                            readOnly = false,
                            isLandscape = true,
                            onCellClick = onEditCell,
                            onWorkerClick = onEditWorker
                        )
                        Text(
                            text = "Chế độ quay ngang dễ nhìn bảng lương • Chạm ô ngày để chấm công • Chạm tên thợ hoặc Lương/N để sửa • Tác giả: $APP_AUTHOR_NAME",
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
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                project.weeks.forEach { w ->
                                    val selected = w.weekId == activeWeek.weekId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectWeek(w.weekId) },
                                        label = { Text(w.name, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CrimsonPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = onAddWeek,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = BlueprintNavy,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            "Tuần mới",
                                            color = BlueprintNavy,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = BlueprintSoft
                                    ),
                                    border = BorderStroke(1.dp, BlueprintNavy.copy(alpha = 0.3f)),
                                    modifier = Modifier.testTag("add_week_chip")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }

                    // Main scrollable body
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WeekSummaryKpiRow(totals = totals)

                        // View mode + 1-tap Rotate Landscape chip
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = isTableMode,
                                onClick = { onSetViewMode("table") },
                                leadingIcon = {
                                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(stringResource(id = R.string.view_mode_table)) },
                                modifier = Modifier.testTag("view_mode_table_chip")
                            )
                            FilterChip(
                                selected = !isTableMode,
                                onClick = { onSetViewMode("cards") },
                                leadingIcon = {
                                    Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(stringResource(id = R.string.view_mode_cards)) },
                                modifier = Modifier.testTag("view_mode_cards_chip")
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (!isTableMode) onSetViewMode("table")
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
                                    Text(
                                        "Quay ngang bảng lương",
                                        color = BlueprintNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(containerColor = BlueprintSoft),
                                border = BorderStroke(1.dp, BlueprintNavy.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("detail_landscape_chip")
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onAddWorker,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("add_worker_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Thêm thợ/phụ")
                            }

                            Button(
                                onClick = onShareZalo,
                                colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("detail_share_zalo_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Zalo (Chỉ xem)")
                            }

                            OutlinedButton(
                                onClick = { onCopySummary(activeWeek) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("copy_week_summary_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy báo cáo")
                            }
                        }

                        if (isTableMode) {
                            TimesheetLedgerTable(
                                project = project,
                                week = activeWeek,
                                totals = totals,
                                hoursPerDay = settings.hoursPerDay,
                                otMultiplier = settings.otMultiplier,
                                readOnly = false,
                                isLandscape = false,
                                onCellClick = onEditCell,
                                onWorkerClick = onEditWorker
                            )
                        } else {
                            WorkerCardsList(
                                week = activeWeek,
                                hoursPerDay = settings.hoursPerDay,
                                otMultiplier = settings.otMultiplier,
                                readOnly = false,
                                onCellClick = onEditCell,
                                onWorkerClick = onEditWorker
                            )
                        }

                        Text(
                            text = "Mẹo: Bấm \"Quay ngang bảng lương\" để xem trọn 7 ngày và tổng lương trên 1 màn hình • Chạm ô ngày để chấm công.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
