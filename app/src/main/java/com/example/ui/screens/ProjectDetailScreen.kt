package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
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
import com.example.data.formatNumberVN
import com.example.ui.components.AuthorFooterBar
import com.example.ui.components.TimesheetLedgerTable
import com.example.ui.components.WeekSummaryKpiRow
import com.example.ui.components.WorkerCardsList
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ZaloBlue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    project: Project,
    settings: UserSettings,
    onBack: () -> Unit,
    onSelectWeek: (String) -> Unit,
    onAddWeek: () -> Unit,
    onSetViewMode: (String) -> Unit,
    onAddWorker: () -> Unit,
    onEditWorker: (Worker) -> Unit,
    onEditCell: (Worker, DayKey) -> Unit,
    onShareZalo: () -> Unit,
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
                        onClick = onShareZalo,
                        modifier = Modifier.testTag("detail_share_zalo_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(id = R.string.cd_share_zalo)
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
        bottomBar = { AuthorFooterBar() },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Week Selector Bar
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

                // View mode + Primary actions toolbar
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
                    text = "Mẹo: Chạm vào ô ngày để chấm công & nhập tăng ca • Chạm vào tên thợ hoặc ô Lương/ngày để cập nhật lương.",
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
