package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.APP_AUTHOR_NAME
import com.example.data.DayKey
import com.example.data.FollowedBoardsStore
import com.example.data.LocalTimesheetDataSource
import com.example.data.Project
import com.example.data.TimesheetRepository
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.ui.AppDestination
import com.example.ui.TimesheetViewModel
import com.example.ui.WorkspaceLoadState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.CellAttendanceSheet
import com.example.ui.components.ExportUtilitiesSheet
import com.example.ui.components.LocalBackupRestoreSheet
import com.example.ui.components.OpenSharedCodeDialog
import com.example.ui.components.ProjectEditorDialog
import com.example.ui.components.SettingsDialog
import com.example.ui.components.WorkerEditorDialog
import com.example.ui.components.ZaloShareReadOnlySheet
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReadOnlyViewerScreen
import com.example.ui.theme.BangChamCongTheme
import com.example.util.ZaloShareHelper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            true
        } else {
            FirebaseApp.initializeApp(appContext) != null
        }
    } catch (_: Throwable) {
        false
    }
}

class MainActivity : ComponentActivity() {

    private var deepLinkShareCode by mutableStateOf<String?>(null)
    private var isLandscapeForced by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkShareCode = extractShareCodeFromIntent(intent)

        setContent {
            BangChamCongTheme {
                AppContent(
                    incomingShareCode = deepLinkShareCode,
                    onConsumeShareCode = { deepLinkShareCode = null },
                    isLandscapeForced = isLandscapeForced,
                    onToggleLandscape = { togglePayrollOrientation() },
                    onResetOrientation = { resetOrientationToAuto() }
                )
            }
        }
    }

    private fun togglePayrollOrientation() {
        val currentlyLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (currentlyLandscape || isLandscapeForced) {
            isLandscapeForced = false
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
        } else {
            isLandscapeForced = true
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun resetOrientationToAuto() {
        if (isLandscapeForced || requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            isLandscapeForced = false
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val code = extractShareCodeFromIntent(intent)
        if (!code.isNullOrBlank()) {
            deepLinkShareCode = code
        }
    }

    private fun extractShareCodeFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val raw = data.getQueryParameter("code")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return if (raw.startsWith("BCC1-")) raw else raw.uppercase()
    }
}

@Composable
private fun AppContent(
    incomingShareCode: String?,
    onConsumeShareCode: () -> Unit,
    isLandscapeForced: Boolean,
    onToggleLandscape: () -> Unit,
    onResetOrientation: () -> Unit
) {
    val context = LocalContext.current
    val firebaseReady = remember(context) { isFirebaseInitialized(context) }

    if (!firebaseReady) {
        // Standalone APK build without google-services.json: open immediately with persistent local storage
        key(LocalTimesheetDataSource.LOCAL_USER_ID) {
            AuthenticatedTimesheetApp(
                currentUserId = LocalTimesheetDataSource.LOCAL_USER_ID,
                currentUserDisplayName = APP_AUTHOR_NAME,
                isCloudMode = false,
                incomingShareCode = incomingShareCode,
                onConsumeShareCode = onConsumeShareCode,
                isLandscapeForced = isLandscapeForced,
                onToggleLandscape = onToggleLandscape,
                onResetOrientation = onResetOrientation
            )
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            pendingShareCode = incomingShareCode,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: APP_AUTHOR_NAME
        key(uid) {
            AuthenticatedTimesheetApp(
                currentUserId = uid,
                currentUserDisplayName = displayName,
                isCloudMode = true,
                incomingShareCode = incomingShareCode,
                onConsumeShareCode = onConsumeShareCode,
                isLandscapeForced = isLandscapeForced,
                onToggleLandscape = onToggleLandscape,
                onResetOrientation = onResetOrientation
            )
        }
    }
}

@Composable
private fun AuthenticatedTimesheetApp(
    currentUserId: String,
    currentUserDisplayName: String,
    isCloudMode: Boolean,
    incomingShareCode: String?,
    onConsumeShareCode: () -> Unit,
    isLandscapeForced: Boolean,
    onToggleLandscape: () -> Unit,
    onResetOrientation: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context, isCloudMode) {
        if (isCloudMode) runCatching { CredentialManager.create(context) }.getOrNull() else null
    }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: TimesheetViewModel = viewModel(
        key = "${if (isCloudMode) "cloud" else "local"}_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isCloudMode) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    TimesheetRepository(db)
                } else {
                    LocalTimesheetDataSource(app.applicationContext)
                }
                TimesheetViewModel(
                    repository = dataSource,
                    followedStore = FollowedBoardsStore(app.applicationContext),
                    currentUserId = currentUserId,
                    currentUserDisplayName = currentUserDisplayName,
                    isCloudMode = isCloudMode,
                    initialShareCode = incomingShareCode
                )
            }
        }
    )

    LaunchedEffect(incomingShareCode) {
        if (!incomingShareCode.isNullOrBlank()) {
            viewModel.openReadOnlyBoard(incomingShareCode)
            onConsumeShareCode()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val sharedBoardState by viewModel.sharedBoardState.collectAsStateWithLifecycle()
    val followedBoards by viewModel.followedBoards.collectAsStateWithLifecycle()
    val isSavingShare by viewModel.isSavingShare.collectAsStateWithLifecycle()

    // Dialog / Sheet States
    var showProjectDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<Project?>(null) }

    var showWorkerDialog by remember { mutableStateOf(false) }
    var editingWorker by remember { mutableStateOf<Worker?>(null) }

    var editingCell by remember { mutableStateOf<Pair<Worker, DayKey>?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showZaloShareSheet by remember { mutableStateOf(false) }
    var showOpenSharedCodeDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showLocalBackupSheet by remember { mutableStateOf(false) }

    val snackbarHost: @Composable () -> Unit = { SnackbarHost(hostState = snackbarHostState) }

    LaunchedEffect(destination) {
        if (destination is AppDestination.ProjectsList) {
            onResetOrientation()
        }
    }

    if (showOpenSharedCodeDialog) {
        OpenSharedCodeDialog(
            onDismiss = { showOpenSharedCodeDialog = false },
            onOpenCode = { code ->
                showOpenSharedCodeDialog = false
                viewModel.openReadOnlyBoard(code)
            }
        )
    }

    // If user is in Read-Only Zalo Viewer mode, render it immediately even while owner workspace loads
    val currentDest = destination
    if (currentDest is AppDestination.ReadOnlyViewer) {
        ReadOnlyViewerScreen(
            shareCode = currentDest.shareCode,
            boardState = sharedBoardState,
            isLandscapeForced = isLandscapeForced,
            onToggleLandscape = onToggleLandscape,
            onBack = {
                onResetOrientation()
                viewModel.navigateToProjects()
            },
            onRefresh = { viewModel.refreshSharedBoard(currentDest.shareCode) },
            onOpenNewCodeDialog = { showOpenSharedCodeDialog = true },
            onExportCsv = { proj, week, boardSettings ->
                ZaloShareHelper.exportWeekCsvAndShare(context, proj, week, boardSettings)
                scope.launch { snackbarHostState.showSnackbar("Đã tạo file Excel (CSV)!") }
            },
            snackbarHost = snackbarHost
        )
        return
    }

    when (val ws = workspaceState) {
        WorkspaceLoadState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Đang tải dữ liệu Bảng chấm công…")
                }
            }
        }

        is WorkspaceLoadState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Không tải được dữ liệu",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = ws.message,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (isCloudMode && credentialManager != null) {
                        Button(
                            onClick = {
                                signOutUser(credentialManager, scope)
                            }
                        ) {
                            Text("Đăng xuất & Đăng nhập lại")
                        }
                    }
                }
            }
        }

        is WorkspaceLoadState.Ready -> {
            val activeDetailProject = (currentDest as? AppDestination.ProjectDetail)?.let { detail ->
                ws.projects.firstOrNull { it.id == detail.projectId }
            }

            if (activeDetailProject != null) {
                ProjectDetailScreen(
                    project = activeDetailProject,
                    settings = ws.settings,
                    isLandscapeForced = isLandscapeForced,
                    onToggleLandscape = onToggleLandscape,
                    onBack = {
                        onResetOrientation()
                        viewModel.navigateToProjects()
                    },
                    onSelectWeek = { weekId -> viewModel.selectWeek(activeDetailProject, weekId) },
                    onAddWeek = { viewModel.addNewWeek(activeDetailProject) },
                    onSetViewMode = { mode -> viewModel.setViewMode(mode) },
                    onAddWorker = {
                        editingWorker = null
                        showWorkerDialog = true
                    },
                    onEditWorker = { worker ->
                        editingWorker = worker
                        showWorkerDialog = true
                    },
                    onEditCell = { worker, day ->
                        editingCell = worker to day
                    },
                    onShareZalo = { showZaloShareSheet = true },
                    onOpenSharedCodeDialog = { showOpenSharedCodeDialog = true },
                    onCopySummary = { week ->
                        val text = ZaloShareHelper.buildWeekTextSummary(activeDetailProject, week, ws.settings)
                        ZaloShareHelper.copyToClipboard(context, "Báo cáo lương", text)
                        scope.launch { snackbarHostState.showSnackbar("Đã copy báo cáo! Dán vào Zalo ngay.") }
                    },
                    onOpenSettings = { showSettingsDialog = true },
                    onOpenExport = { showExportSheet = true },
                    snackbarHost = snackbarHost
                )
            } else {
                ProjectsScreen(
                    settings = ws.settings,
                    projects = ws.projects,
                    followedBoards = followedBoards,
                    isCloudMode = isCloudMode,
                    onProjectClick = { proj -> viewModel.openProject(proj.id) },
                    onAddProject = {
                        editingProject = null
                        showProjectDialog = true
                    },
                    onEditProject = { proj ->
                        editingProject = proj
                        showProjectDialog = true
                    },
                    onOpenZaloShare = { showZaloShareSheet = true },
                    onOpenSharedCodeDialog = { showOpenSharedCodeDialog = true },
                    onOpenLocalBackup = { showLocalBackupSheet = true },
                    onFollowedBoardClick = { board -> viewModel.openFollowedBoard(board) },
                    onRemoveFollowedBoard = { code -> viewModel.removeFollowedBoard(code) },
                    onOpenSettings = { showSettingsDialog = true },
                    snackbarHost = snackbarHost
                )
            }

            // --- Dialogs & Bottom Sheets ---
            if (showProjectDialog) {
                ProjectEditorDialog(
                    editingProject = editingProject,
                    canDelete = ws.projects.size > 1,
                    onDismiss = { showProjectDialog = false },
                    onSave = { name, note ->
                        val target = editingProject
                        if (target == null) {
                            viewModel.createProject(name, note)
                        } else {
                            viewModel.updateProjectMeta(target, name, note)
                        }
                        showProjectDialog = false
                    },
                    onDelete = editingProject?.let { target ->
                        {
                            viewModel.deleteProject(target)
                            showProjectDialog = false
                        }
                    }
                )
            }

            if (showWorkerDialog && activeDetailProject != null) {
                WorkerEditorDialog(
                    editingWorker = editingWorker,
                    onDismiss = { showWorkerDialog = false },
                    onSave = { name, role, wage ->
                        viewModel.saveWorker(
                            project = activeDetailProject,
                            editingWorkerId = editingWorker?.workerId,
                            name = name,
                            role = role,
                            wage = wage
                        )
                        showWorkerDialog = false
                    },
                    onDelete = editingWorker?.let { w ->
                        {
                            viewModel.deleteWorker(activeDetailProject, w.workerId)
                            showWorkerDialog = false
                        }
                    }
                )
            }

            val cellTarget = editingCell
            if (cellTarget != null && activeDetailProject != null) {
                CellAttendanceSheet(
                    worker = cellTarget.first,
                    dayKey = cellTarget.second,
                    hoursPerDay = ws.settings.hoursPerDay,
                    otMultiplier = ws.settings.otMultiplier,
                    onDismiss = { editingCell = null },
                    onSave = { base, ot ->
                        viewModel.saveAttendanceCell(
                            project = activeDetailProject,
                            workerId = cellTarget.first.workerId,
                            dayKey = cellTarget.second,
                            base = base,
                            ot = ot
                        )
                        editingCell = null
                    }
                )
            }

            if (showSettingsDialog) {
                val currentWeek = activeDetailProject?.let { proj ->
                    proj.weeks.firstOrNull { it.weekId == proj.activeWeekId } ?: proj.weeks.firstOrNull()
                }
                SettingsDialog(
                    settings = ws.settings,
                    activeWeekName = currentWeek?.name,
                    canDeleteWeek = (activeDetailProject?.weeks?.size ?: 0) > 1,
                    showSignOut = isCloudMode && credentialManager != null,
                    onDismiss = { showSettingsDialog = false },
                    onSave = { hpd, mult, newWeekName ->
                        viewModel.saveSettings(
                            hoursPerDay = hpd,
                            otMultiplier = mult,
                            projectIdForWeekRename = activeDetailProject?.id,
                            newWeekName = newWeekName
                        )
                        showSettingsDialog = false
                    },
                    onOpenLocalBackup = { showLocalBackupSheet = true },
                    onDeleteWeek = activeDetailProject?.let { proj ->
                        {
                            viewModel.deleteActiveWeek(proj)
                            showSettingsDialog = false
                        }
                    },
                    onSignOut = {
                        showSettingsDialog = false
                        if (isCloudMode && credentialManager != null) {
                            signOutUser(credentialManager, scope)
                        }
                    }
                )
            }

            if (showZaloShareSheet) {
                ZaloShareReadOnlySheet(
                    projects = ws.projects,
                    settings = ws.settings,
                    initialProjectId = activeDetailProject?.id,
                    isCloudMode = isCloudMode,
                    isSaving = isSavingShare,
                    onEnsureSaved = { scopeProjId, onDone ->
                        viewModel.publishAndSaveForZalo(scopeProjId) { code, token, title, list, _ ->
                            onDone(code, token, title, list)
                        }
                    },
                    onShareMessageZalo = { code, token, title, list ->
                        val msg = ZaloShareHelper.buildZaloReadOnlyShareMessage(title, code, token, ws.settings, list)
                        ZaloShareHelper.shareTextToZalo(context, msg)
                        showZaloShareSheet = false
                    },
                    onShareHtmlFileZalo = { code, title, list ->
                        ZaloShareHelper.shareReadOnlyHtmlViaZalo(context, title, code, ws.settings, list)
                        showZaloShareSheet = false
                    },
                    onCopyShareMessage = { code, token, title, list ->
                        val msg = ZaloShareHelper.buildZaloReadOnlyShareMessage(title, code, token, ws.settings, list)
                        ZaloShareHelper.copyToClipboard(context, "Bảng chấm công chỉ xem", msg)
                        scope.launch { snackbarHostState.showSnackbar("Đã lưu & copy trọn tin nhắn + mã chia sẻ ($code)!") }
                    },
                    onCopyPortableCodeOnly = { code, token ->
                        ZaloShareHelper.copyToClipboard(context, "Mã chia sẻ Bảng chấm công", token)
                        scope.launch { snackbarHostState.showSnackbar("Đã copy mã chia sẻ ($code)! Gửi qua Zalo để người khác dán vào app.") }
                    },
                    onPreviewReadOnly = { code, token ->
                        showZaloShareSheet = false
                        viewModel.openReadOnlyBoard(token.ifBlank { code })
                    },
                    onDismiss = { showZaloShareSheet = false }
                )
            }

            if (showExportSheet) {
                val currentWeek: WeekSheet? = activeDetailProject?.let { proj ->
                    proj.weeks.firstOrNull { it.weekId == proj.activeWeekId } ?: proj.weeks.firstOrNull()
                }
                ExportUtilitiesSheet(
                    inProjectDetail = activeDetailProject != null && currentWeek != null,
                    onShareZalo = { showZaloShareSheet = true },
                    onOpenLocalBackup = { showLocalBackupSheet = true },
                    onExportCsv = {
                        if (activeDetailProject != null && currentWeek != null) {
                            ZaloShareHelper.exportWeekCsvAndShare(context, activeDetailProject, currentWeek, ws.settings)
                            scope.launch { snackbarHostState.showSnackbar("Đã xuất file Excel (CSV)!") }
                        }
                    },
                    onCopyWeekSummary = {
                        if (activeDetailProject != null && currentWeek != null) {
                            val text = ZaloShareHelper.buildWeekTextSummary(activeDetailProject, currentWeek, ws.settings)
                            ZaloShareHelper.copyToClipboard(context, "Báo cáo lương tuần", text)
                            scope.launch { snackbarHostState.showSnackbar("Đã copy báo cáo lương tuần!") }
                        }
                    },
                    onClearWeekAttendance = {
                        if (activeDetailProject != null) {
                            viewModel.clearActiveWeekAttendance(activeDetailProject)
                        }
                    },
                    onDismiss = { showExportSheet = false }
                )
            }

            if (showLocalBackupSheet) {
                LocalBackupRestoreSheet(
                    projects = ws.projects,
                    followedBoards = followedBoards,
                    onBuildBackupJson = { viewModel.buildCurrentBackupJson() },
                    onRestorePayload = { payload, replaceExisting ->
                        viewModel.restoreFromBackupPayload(payload, replaceExisting)
                    },
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    onDismiss = { showLocalBackupSheet = false }
                )
            }
        }
    }
}
