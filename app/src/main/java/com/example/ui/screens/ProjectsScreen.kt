package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.APP_AUTHOR_NAME
import com.example.data.APP_VERSION_NAME
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.UserSettings
import com.example.data.calcProjectTotals
import com.example.data.formatMoneyVN
import com.example.data.formatNumberVN
import com.example.data.formatTimestampVN
import com.example.ui.components.AuthorFooterBar
import com.example.ui.theme.BlueprintBorder
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.BlueprintSoft
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ZaloBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    settings: UserSettings,
    projects: List<Project>,
    followedBoards: List<SharedBoard>,
    isCloudMode: Boolean,
    onProjectClick: (Project) -> Unit,
    onAddProject: () -> Unit,
    onEditProject: (Project) -> Unit,
    onOpenZaloShare: () -> Unit,
    onOpenSharedCodeDialog: () -> Unit,
    onOpenLocalBackup: () -> Unit,
    onFollowedBoardClick: (SharedBoard) -> Unit,
    onRemoveFollowedBoard: (String) -> Unit,
    onOpenSettings: () -> Unit,
    snackbarHost: @Composable () -> Unit
) {
    var boardToUnfollow by remember { mutableStateOf<SharedBoard?>(null) }

    boardToUnfollow?.let { target ->
        AlertDialog(
            onDismissRequest = { boardToUnfollow = null },
            title = { Text("Bỏ theo dõi bảng chấm công?") },
            text = { Text("Xóa \"${target.scopeTitle}\" (${target.shareCode}) khỏi danh sách Đang theo dõi trên máy bạn?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveFollowedBoard(target.shareCode)
                        boardToUnfollow = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Bỏ theo dõi") }
            },
            dismissButton = {
                TextButton(onClick = { boardToUnfollow = null }) { Text("Hủy") }
            }
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CrimsonPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "v$APP_VERSION_NAME • $APP_AUTHOR_NAME • 1 ngày = ${formatNumberVN(settings.hoursPerDay)} tiếng",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenZaloShare,
                        modifier = Modifier.testTag("top_share_zalo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(id = R.string.cd_share_zalo)
                        )
                    }
                    IconButton(
                        onClick = onOpenSharedCodeDialog,
                        modifier = Modifier.testTag("top_open_shared_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = stringResource(id = R.string.cd_open_shared)
                        )
                    }
                    IconButton(
                        onClick = onOpenLocalBackup,
                        modifier = Modifier.testTag("top_local_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Backup,
                            contentDescription = stringResource(id = R.string.cd_local_backup)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("top_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(id = R.string.cd_settings)
                        )
                    }
                }
            )
        },
        bottomBar = { AuthorFooterBar() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddProject,
                containerColor = CrimsonPrimary,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(id = R.string.action_add_project)) },
                modifier = Modifier.testTag("fab_add_project")
            )
        },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 310.dp),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ProjectsHeroCard(
                    isCloudMode = isCloudMode,
                    onShareZalo = onOpenZaloShare,
                    onOpenSharedCode = onOpenSharedCodeDialog,
                    onOpenLocalBackup = onOpenLocalBackup
                )
            }

            if (followedBoards.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = BlueprintNavy,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Bảng đang theo dõi (Chỉ xem • ${followedBoards.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = BlueprintNavy
                            )
                        }
                        TextButton(onClick = onOpenSharedCodeDialog) {
                            Text("+ Nhập mã", color = BlueprintNavy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                itemsIndexed(followedBoards, key = { _, b -> "followed_${b.shareCode}" }) { idx, board ->
                    FollowedBoardCardItem(
                        index = idx,
                        board = board,
                        onClick = { onFollowedBoardClick(board) },
                        onRemove = { boardToUnfollow = board }
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Công trình của tôi (${projects.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            if (projects.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Chưa có dự án công trình nào",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Nhấn \"Thêm công trình\" để tạo bảng chấm công tuần đầu tiên.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(projects, key = { _, p -> p.id }) { idx, project ->
                    ProjectCardItem(
                        index = idx,
                        project = project,
                        settings = settings,
                        onClick = { onProjectClick(project) },
                        onEdit = { onEditProject(project) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectsHeroCard(
    isCloudMode: Boolean,
    onShareZalo: () -> Unit,
    onOpenSharedCode: () -> Unit,
    onOpenLocalBackup: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = EmeraldSoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isCloudMode) "Tự động lưu trực tuyến • v$APP_VERSION_NAME" else "Tự động lưu trên máy • v$APP_VERSION_NAME",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = stringResource(id = R.string.projects_header_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(id = R.string.projects_header_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onShareZalo,
                    colors = ButtonDefaults.buttonColors(containerColor = ZaloBlue),
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hero_share_zalo_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Zalo (Chỉ xem)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onOpenSharedCode,
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("hero_open_shared_button")
                ) {
                    Icon(
                        Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = BlueprintNavy,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nhập mã chia sẻ", color = BlueprintNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            OutlinedButton(
                onClick = onOpenLocalBackup,
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("hero_local_backup_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Backup,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sao lưu & Khôi phục dữ liệu về máy (.json)",
                    color = EmeraldSuccess,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProjectCardItem(
    index: Int,
    project: Project,
    settings: UserSettings,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    val totals = calcProjectTotals(project, settings.hoursPerDay, settings.otMultiplier)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("project_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "DỰ ÁN #${index + 1} • ${totals.weeksCount} TUẦN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CrimsonPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (project.shareCode.isNotBlank()) {
                            Surface(
                                color = BlueprintSoft,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "Zalo: ${project.shareCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BlueprintNavy,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (project.note.isNotBlank()) {
                        Text(
                            text = project.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("edit_project_button_$index")
                ) {
                    Text("Sửa", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProjectMiniStat(
                    label = "Tổng công",
                    value = if (totals.totalCong > 0.0) formatNumberVN(totals.totalCong) else "0",
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProjectMiniStat(
                    label = "Tăng ca",
                    value = if (totals.totalOtHours > 0.0) "${formatNumberVN(totals.totalOtHours)}h" else "—",
                    color = BlueprintNavy,
                    modifier = Modifier.weight(1f)
                )
                ProjectMiniStat(
                    label = "Tổng lương",
                    value = if (totals.anyWage && totals.totalMoney > 0.0) formatMoneyVN(totals.totalMoney) else "—",
                    color = CrimsonPrimary,
                    modifier = Modifier.weight(1.25f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mở bảng lương theo tuần",
                    style = MaterialTheme.typography.labelLarge,
                    color = BlueprintNavy
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Vào dự án",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlueprintNavy
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = BlueprintNavy,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FollowedBoardCardItem(
    index: Int,
    board: SharedBoard,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val totalCong = board.projects.sumOf { calcProjectTotals(it, board.hoursPerDay, board.otMultiplier).totalCong }
    val totalMoney = board.projects.sumOf { calcProjectTotals(it, board.hoursPerDay, board.otMultiplier).totalMoney }
    val anyWage = board.projects.any { calcProjectTotals(it, board.hoursPerDay, board.otMultiplier).anyWage }
    val weeksTotal = board.projects.sumOf { it.weeks.size }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlueprintSoft),
        border = BorderStroke(1.dp, BlueprintBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("followed_board_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = BlueprintNavy,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "CHỈ XEM • ${board.shareCode}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = board.scopeTitle.ifBlank { "Bảng chấm công chia sẻ" },
                        style = MaterialTheme.typography.titleMedium,
                        color = BlueprintNavy,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Chia sẻ bởi: ${board.ownerName} • $weeksTotal tuần • Cập nhật ${formatTimestampVN(board.updatedAt ?: board.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlueprintNavy.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_followed_board_$index")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Bỏ theo dõi",
                        tint = BlueprintNavy
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProjectMiniStat(
                    label = "Tổng công",
                    value = if (totalCong > 0.0) formatNumberVN(totalCong) else "0",
                    color = BlueprintNavy,
                    modifier = Modifier.weight(1f)
                )
                ProjectMiniStat(
                    label = "Tổng lương",
                    value = if (anyWage && totalMoney > 0.0) formatMoneyVN(totalMoney) else "—",
                    color = CrimsonPrimary,
                    modifier = Modifier.weight(1.25f)
                )
            }
        }
    }
}
