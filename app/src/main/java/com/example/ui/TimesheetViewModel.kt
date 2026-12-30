package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.APP_AUTHOR_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.FollowedBoardsStore
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.TimesheetDataSource
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.data.emptyDaysMap
import com.example.util.BackupPayload
import com.example.util.ExtractedShareInput
import com.example.util.LocalBackupManager
import com.example.util.ShareCodeCodec
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppDestination {
    data object ProjectsList : AppDestination
    data class ProjectDetail(val projectId: String) : AppDestination
    data class ReadOnlyViewer(val shareCode: String) : AppDestination
}

sealed interface WorkspaceLoadState {
    data object Loading : WorkspaceLoadState
    data class Ready(
        val settings: UserSettings,
        val projects: List<Project>
    ) : WorkspaceLoadState
    data class Error(val message: String) : WorkspaceLoadState
}

sealed interface SharedBoardUiState {
    data object Idle : SharedBoardUiState
    data object Loading : SharedBoardUiState
    data class Found(val board: SharedBoard) : SharedBoardUiState
    data class NotFound(val shareCode: String) : SharedBoardUiState
    data class Error(val message: String) : SharedBoardUiState
}

class TimesheetViewModel(
    private val repository: TimesheetDataSource,
    private val followedStore: FollowedBoardsStore,
    val currentUserId: String,
    private val currentUserDisplayName: String,
    private val isCloudMode: Boolean = false,
    initialShareCode: String? = null
) : ViewModel() {

    private val _destination = MutableStateFlow<AppDestination>(AppDestination.ProjectsList)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    val followedBoards: StateFlow<List<SharedBoard>> = followedStore.followedBoards

    private val _sharedBoardState = MutableStateFlow<SharedBoardUiState>(SharedBoardUiState.Idle)
    val sharedBoardState: StateFlow<SharedBoardUiState> = _sharedBoardState.asStateFlow()

    private val _isSavingShare = MutableStateFlow(false)
    val isSavingShare: StateFlow<Boolean> = _isSavingShare.asStateFlow()

    private val _lastSavedShareCode = MutableStateFlow<String?>(null)
    val lastSavedShareCode: StateFlow<String?> = _lastSavedShareCode.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var sharedBoardObserverJob: Job? = null

    val workspaceState: StateFlow<WorkspaceLoadState> = combine(
        repository.observeSettings(currentUserId),
        repository.observeProjects(currentUserId)
    ) { settings, projects ->
        WorkspaceLoadState.Ready(settings = settings, projects = projects) as WorkspaceLoadState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing workspace", rootError)
            emit(WorkspaceLoadState.Error(rootError.message ?: "Không tải được dữ liệu bảng công."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = WorkspaceLoadState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureInitialWorkspace(currentUserId)
        }
        if (!initialShareCode.isNullOrBlank()) {
            openReadOnlyBoard(initialShareCode)
        }
    }

    fun openProject(projectId: String) {
        _destination.value = AppDestination.ProjectDetail(projectId)
    }

    fun navigateToProjects() {
        sharedBoardObserverJob?.cancel()
        sharedBoardObserverJob = null
        _sharedBoardState.value = SharedBoardUiState.Idle
        _destination.value = AppDestination.ProjectsList
    }

    fun openFollowedBoard(board: SharedBoard) {
        val code = board.shareCode.trim().uppercase()
        _destination.value = AppDestination.ReadOnlyViewer(code)
        _sharedBoardState.value = SharedBoardUiState.Found(board.copy(readOnly = true))

        if (isCloudMode) {
            observeLiveBoardInBackground(code, fallbackBoard = board)
        }
    }

    fun removeFollowedBoard(shareCode: String) {
        viewModelScope.launch {
            followedStore.removeFollowedBoard(shareCode)
            emitToast("Đã bỏ theo dõi bảng ($shareCode)")
        }
    }

    fun openReadOnlyBoard(rawInput: String) {
        val extracted = ShareCodeCodec.extractShareInput(rawInput)
        if (extracted == null) {
            emitToast("Mã chia sẻ không hợp lệ. Hãy dán trọn tin nhắn Zalo hoặc mã BCC1-... / BCC-XXXXXX.")
            return
        }

        when (extracted) {
            is ExtractedShareInput.EmbeddedSnapshot -> {
                val board = extracted.board.copy(readOnly = true)
                _destination.value = AppDestination.ReadOnlyViewer(board.shareCode)
                _sharedBoardState.value = SharedBoardUiState.Found(board)
                viewModelScope.launch {
                    followedStore.saveFollowedBoard(board)
                    emitToast("Đã lưu vào mục Đang theo dõi (Chỉ xem): ${board.scopeTitle}")
                }
                if (isCloudMode) {
                    observeLiveBoardInBackground(board.shareCode, fallbackBoard = board)
                }
            }

            is ExtractedShareInput.ShortCode -> {
                val code = extracted.code
                val cached = followedStore.getBoard(code)
                _destination.value = AppDestination.ReadOnlyViewer(code)
                _sharedBoardState.value = if (cached != null) {
                    SharedBoardUiState.Found(cached.copy(readOnly = true))
                } else {
                    SharedBoardUiState.Loading
                }
                observeLiveBoardInBackground(code, fallbackBoard = cached)
            }
        }
    }

    private fun observeLiveBoardInBackground(code: String, fallbackBoard: SharedBoard?) {
        sharedBoardObserverJob?.cancel()
        sharedBoardObserverJob = viewModelScope.launch {
            repository.observeSharedBoard(code)
                .map { board ->
                    if (board != null) {
                        followedStore.saveFollowedBoard(board)
                        SharedBoardUiState.Found(board.copy(readOnly = true))
                    } else if (fallbackBoard != null) {
                        SharedBoardUiState.Found(fallbackBoard.copy(readOnly = true))
                    } else {
                        SharedBoardUiState.NotFound(code)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing shared board $code", rootError)
                    if (fallbackBoard != null) {
                        emit(SharedBoardUiState.Found(fallbackBoard.copy(readOnly = true)))
                    } else {
                        emit(SharedBoardUiState.Error(rootError.message ?: "Không tải được bảng công chỉ xem."))
                    }
                }
                .collect { state ->
                    _sharedBoardState.value = state
                }
        }
    }

    fun refreshSharedBoard(code: String) {
        viewModelScope.launch {
            val result = repository.getSharedBoardOnce(code)
            result.onSuccess { board ->
                if (board != null) {
                    followedStore.saveFollowedBoard(board)
                    _sharedBoardState.value = SharedBoardUiState.Found(board.copy(readOnly = true))
                    emitToast("Đã cập nhật số liệu mới nhất!")
                } else {
                    val saved = followedStore.getBoard(code)
                    if (saved != null) {
                        _sharedBoardState.value = SharedBoardUiState.Found(saved.copy(readOnly = true))
                        emitToast("Đang hiển thị bản chỉ xem đã lưu. Để cập nhật mới từ máy khác, hãy dán mã chia sẻ mới nhất từ Zalo.")
                    } else {
                        _sharedBoardState.value = SharedBoardUiState.NotFound(code)
                    }
                }
            }.onFailure {
                emitToast("Không thể làm mới: ${it.localizedMessage ?: "Kiểm tra kết nối mạng"}")
            }
        }
    }

    fun setViewMode(mode: String) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready ?: return
        viewModelScope.launch {
            repository.saveSettings(
                userId = currentUserId,
                hoursPerDay = ready.settings.hoursPerDay,
                otMultiplier = ready.settings.otMultiplier,
                viewMode = mode,
                allProjectsShareCode = ready.settings.allProjectsShareCode.ifBlank { null }
            )
        }
    }

    fun saveSettings(
        hoursPerDay: Double,
        otMultiplier: Double,
        projectIdForWeekRename: String? = null,
        newWeekName: String? = null
    ) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready ?: return
        viewModelScope.launch {
            val res = repository.saveSettings(
                userId = currentUserId,
                hoursPerDay = hoursPerDay,
                otMultiplier = otMultiplier,
                viewMode = ready.settings.viewMode,
                allProjectsShareCode = ready.settings.allProjectsShareCode.ifBlank { null }
            )
            if (res.isFailure) {
                emitToast("Không lưu được cài đặt.")
                return@launch
            }
            val updatedSettings = ready.settings.copy(
                hoursPerDay = hoursPerDay.coerceIn(1.0, 24.0),
                otMultiplier = otMultiplier.coerceIn(0.5, 5.0)
            )
            var updatedProjects = ready.projects
            if (projectIdForWeekRename != null && !newWeekName.isNullOrBlank()) {
                val targetProj = ready.projects.firstOrNull { it.id == projectIdForWeekRename }
                if (targetProj != null) {
                    val activeId = targetProj.activeWeekId.ifBlank { targetProj.weeks.firstOrNull()?.weekId.orEmpty() }
                    val renamed = targetProj.copy(
                        weeks = targetProj.weeks.map { w ->
                            if (w.weekId == activeId) w.copy(name = newWeekName.trim().take(80)) else w
                        }
                    )
                    repository.updateProject(currentUserId, renamed)
                    updatedProjects = ready.projects.map { if (it.id == renamed.id) renamed else it }
                }
            }
            syncActiveSharedBoards(updatedSettings, updatedProjects, changedProject = null)
            emitToast("Đã lưu cài đặt!")
        }
    }

    fun createProject(name: String, note: String) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready
        viewModelScope.launch {
            val result = repository.createProject(currentUserId, name, note)
            result.onSuccess {
                emitToast("Đã thêm công trình ${name.trim()}")
                if (ready != null && ready.settings.allProjectsShareCode.isNotBlank()) {
                    // Wait for listener or let next publish sync all-projects code
                }
            }.onFailure {
                emitToast(it.localizedMessage ?: "Không thêm được công trình.")
            }
        }
    }

    fun updateProjectMeta(project: Project, newName: String, newNote: String) {
        val updated = project.copy(name = newName.trim().take(120), note = newNote.trim().take(300))
        persistProjectAndSyncShares(updated, "Đã cập nhật công trình!")
    }

    fun deleteProject(project: Project) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready ?: return
        if (ready.projects.size <= 1) {
            emitToast("Cần giữ lại ít nhất 1 công trình!")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteProject(currentUserId, project)
            result.onSuccess {
                if (_destination.value == AppDestination.ProjectDetail(project.id)) {
                    _destination.value = AppDestination.ProjectsList
                }
                val remaining = ready.projects.filter { it.id != project.id }
                syncActiveSharedBoards(ready.settings, remaining, changedProject = null)
                emitToast("Đã xóa ${project.name}")
            }.onFailure {
                emitToast("Không xóa được công trình.")
            }
        }
    }

    fun selectWeek(project: Project, weekId: String) {
        val updated = project.copy(activeWeekId = weekId)
        viewModelScope.launch {
            repository.updateProject(currentUserId, updated)
        }
    }

    fun addNewWeek(project: Project) {
        val currentWeek = project.weeks.firstOrNull { it.weekId == project.activeWeekId }
            ?: project.weeks.lastOrNull()
        val nextNum = project.weeks.size + 1
        val ts = System.currentTimeMillis()
        val newWeekId = "week-$ts"
        val carriedWorkers = currentWeek?.workers?.mapIndexed { idx, w ->
            Worker(
                workerId = "w-$ts-$idx",
                name = w.name,
                role = w.role,
                wage = w.wage,
                days = emptyDaysMap()
            )
        } ?: emptyList()

        val newWeek = WeekSheet(
            weekId = newWeekId,
            name = "TUẦN $nextNum",
            workers = carriedWorkers
        )
        val updated = project.copy(
            activeWeekId = newWeekId,
            weeks = project.weeks + newWeek
        )
        persistProjectAndSyncShares(updated, "Đã tạo ${newWeek.name}")
    }

    fun deleteActiveWeek(project: Project) {
        if (project.weeks.size <= 1) {
            emitToast("Mỗi công trình phải giữ lại ít nhất 1 tuần!")
            return
        }
        val activeId = project.activeWeekId.ifBlank { project.weeks.first().weekId }
        val removedName = project.weeks.firstOrNull { it.weekId == activeId }?.name.orEmpty()
        val remaining = project.weeks.filter { it.weekId != activeId }
        val updated = project.copy(
            activeWeekId = remaining.first().weekId,
            weeks = remaining
        )
        persistProjectAndSyncShares(updated, "Đã xóa $removedName")
    }

    fun clearActiveWeekAttendance(project: Project) {
        val activeId = project.activeWeekId.ifBlank { project.weeks.firstOrNull()?.weekId.orEmpty() }
        val updated = project.copy(
            weeks = project.weeks.map { week ->
                if (week.weekId == activeId) {
                    week.copy(workers = week.workers.map { it.copy(days = emptyDaysMap()) })
                } else {
                    week
                }
            }
        )
        persistProjectAndSyncShares(updated, "Đã xóa trắng ngày công tuần này!")
    }

    fun saveWorker(
        project: Project,
        editingWorkerId: String?,
        name: String,
        role: String,
        wage: Long?
    ) {
        val cleanName = name.trim().take(100)
        if (cleanName.isEmpty()) {
            emitToast("Vui lòng nhập họ tên!")
            return
        }
        val safeRole = if (role == "phụ") "phụ" else "thợ"
        val safeWage = wage?.takeIf { it > 0L }
        val activeId = project.activeWeekId.ifBlank { project.weeks.firstOrNull()?.weekId.orEmpty() }

        val updated = project.copy(
            weeks = project.weeks.map { week ->
                if (week.weekId != activeId) {
                    week
                } else if (editingWorkerId != null) {
                    week.copy(
                        workers = week.workers.map { w ->
                            if (w.workerId == editingWorkerId) {
                                w.copy(name = cleanName, role = safeRole, wage = safeWage)
                            } else {
                                w
                            }
                        }
                    )
                } else {
                    val newWorker = Worker(
                        workerId = "w-${System.currentTimeMillis()}",
                        name = cleanName,
                        role = safeRole,
                        wage = safeWage,
                        days = emptyDaysMap()
                    )
                    week.copy(workers = week.workers + newWorker)
                }
            }
        )
        val msg = if (editingWorkerId != null) "Đã cập nhật $cleanName" else "Đã thêm $cleanName"
        persistProjectAndSyncShares(updated, msg)
    }

    fun deleteWorker(project: Project, workerId: String) {
        val activeId = project.activeWeekId.ifBlank { project.weeks.firstOrNull()?.weekId.orEmpty() }
        val updated = project.copy(
            weeks = project.weeks.map { week ->
                if (week.weekId == activeId) {
                    week.copy(workers = week.workers.filter { it.workerId != workerId })
                } else {
                    week
                }
            }
        )
        persistProjectAndSyncShares(updated, "Đã xóa nhân sự khỏi tuần!")
    }

    fun saveAttendanceCell(
        project: Project,
        workerId: String,
        dayKey: DayKey,
        base: Double,
        ot: Double
    ) {
        val safeCell = DayCell(
            base = base.coerceIn(0.0, 3.0),
            ot = ot.coerceIn(0.0, 24.0)
        )
        val activeId = project.activeWeekId.ifBlank { project.weeks.firstOrNull()?.weekId.orEmpty() }
        val updated = project.copy(
            weeks = project.weeks.map { week ->
                if (week.weekId != activeId) {
                    week
                } else {
                    week.copy(
                        workers = week.workers.map { worker ->
                            if (worker.workerId != workerId) {
                                worker
                            } else {
                                val nextDays = worker.days.toMutableMap()
                                nextDays[dayKey.key] = safeCell
                                worker.copy(days = nextDays)
                            }
                        }
                    )
                }
            }
        )
        persistProjectAndSyncShares(updated, "Đã lưu chấm công!")
    }

    /**
     * Always saves the selected scope as a persistent Read-Only snapshot in Firestore
     * before returning the shareCode to share via Zalo.
     */
    fun publishAndSaveForZalo(
        scopeProjectId: String?, // null means ALL projects
        onPublished: (shareCode: String, portableToken: String, scopeTitle: String, projects: List<Project>, settings: UserSettings) -> Unit
    ) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready ?: return
        val targetProjects = if (scopeProjectId != null) {
            ready.projects.filter { it.id == scopeProjectId }
        } else {
            ready.projects
        }
        if (targetProjects.isEmpty()) {
            emitToast("Không có dữ liệu dự án để chia sẻ.")
            return
        }

        val scopeType = if (scopeProjectId != null && targetProjects.size == 1) "project" else "all"
        val scopeTitle = if (scopeType == "project") {
            targetProjects.first().name
        } else {
            "Tất cả dự án công trình (${targetProjects.size} dự án)"
        }
        val existingCode = if (scopeType == "project") {
            targetProjects.first().shareCode.ifBlank { null }
        } else {
            ready.settings.allProjectsShareCode.ifBlank { null }
        }

        viewModelScope.launch {
            _isSavingShare.value = true
            val ownerLabel = currentUserDisplayName.ifBlank { APP_AUTHOR_NAME }
            val result = repository.publishSharedBoard(
                userId = currentUserId,
                ownerName = ownerLabel,
                scopeType = scopeType,
                scopeTitle = scopeTitle,
                existingShareCode = existingCode,
                settings = ready.settings,
                projectsToPublish = targetProjects
            )
            _isSavingShare.value = false
            result.onSuccess { code ->
                _lastSavedShareCode.value = code
                val portableToken = ShareCodeCodec.encodeSnapshotToken(
                    shareCode = code,
                    ownerName = ownerLabel,
                    scopeType = scopeType,
                    scopeTitle = scopeTitle,
                    settings = ready.settings,
                    projects = targetProjects
                )
                onPublished(code, portableToken, scopeTitle, targetProjects, ready.settings)
            }.onFailure {
                emitToast("Lỗi lưu dữ liệu chia sẻ Zalo: ${it.localizedMessage ?: "Thử lại"}")
            }
        }
    }

    private fun persistProjectAndSyncShares(updatedProject: Project, successToast: String) {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready
        viewModelScope.launch {
            val result = repository.updateProject(currentUserId, updatedProject)
            result.onSuccess {
                emitToast(successToast)
                if (ready != null) {
                    val allProjects = ready.projects.map { if (it.id == updatedProject.id) updatedProject else it }
                    syncActiveSharedBoards(ready.settings, allProjects, changedProject = updatedProject)
                }
            }.onFailure {
                emitToast("Không lưu được thay đổi: ${it.localizedMessage ?: "Thử lại"}")
            }
        }
    }

    /**
     * Automatically keeps any previously shared Zalo Read-Only boards updated in Firestore
     * whenever the owner edits projects, workers, attendance, or calculation rules.
     */
    private suspend fun syncActiveSharedBoards(
        settings: UserSettings,
        allProjects: List<Project>,
        changedProject: Project?
    ) {
        val ownerLabel = currentUserDisplayName.ifBlank { APP_AUTHOR_NAME }
        if (changedProject != null && changedProject.shareCode.isNotBlank()) {
            repository.publishSharedBoard(
                userId = currentUserId,
                ownerName = ownerLabel,
                scopeType = "project",
                scopeTitle = changedProject.name,
                existingShareCode = changedProject.shareCode,
                settings = settings,
                projectsToPublish = listOf(changedProject)
            )
        } else if (changedProject == null) {
            allProjects.filter { it.shareCode.isNotBlank() }.forEach { proj ->
                repository.publishSharedBoard(
                    userId = currentUserId,
                    ownerName = ownerLabel,
                    scopeType = "project",
                    scopeTitle = proj.name,
                    existingShareCode = proj.shareCode,
                    settings = settings,
                    projectsToPublish = listOf(proj)
                )
            }
        }

        if (settings.allProjectsShareCode.isNotBlank() && allProjects.isNotEmpty()) {
            repository.publishSharedBoard(
                userId = currentUserId,
                ownerName = ownerLabel,
                scopeType = "all",
                scopeTitle = "Tất cả dự án công trình (${allProjects.size} dự án)",
                existingShareCode = settings.allProjectsShareCode,
                settings = settings,
                projectsToPublish = allProjects
            )
        }
    }

    fun buildCurrentBackupJson(): String? {
        val ready = workspaceState.value as? WorkspaceLoadState.Ready ?: return null
        return LocalBackupManager.serializeBackup(
            settings = ready.settings,
            projects = ready.projects,
            followedBoards = followedBoards.value
        )
    }

    fun restoreFromBackupPayload(payload: BackupPayload, replaceExisting: Boolean) {
        viewModelScope.launch {
            val result = repository.restoreWorkspace(
                userId = currentUserId,
                settings = payload.settings,
                projects = payload.projects,
                replaceExisting = replaceExisting
            )
            result.onSuccess { count ->
                payload.followedBoards.forEach { board ->
                    followedStore.saveFollowedBoard(board)
                }
                if (replaceExisting) {
                    _destination.value = AppDestination.ProjectsList
                }
                val modeLabel = if (replaceExisting) "Đã khôi phục toàn bộ" else "Đã gộp thêm"
                val followedPart = if (payload.followedBoards.isNotEmpty()) {
                    " và ${payload.followedBoards.size} bảng đang theo dõi"
                } else ""
                emitToast("$modeLabel $count công trình$followedPart từ bản sao lưu!")
            }.onFailure { err ->
                emitToast("Khôi phục thất bại: ${err.localizedMessage ?: "Thử lại"}")
            }
        }
    }

    private fun emitToast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    private companion object {
        const val TAG = "TimesheetVM"
    }
}
