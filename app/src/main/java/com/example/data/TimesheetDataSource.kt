package com.example.data

import kotlinx.coroutines.flow.Flow

interface TimesheetDataSource {
    fun observeSettings(userId: String): Flow<UserSettings>
    fun observeProjects(userId: String): Flow<List<Project>>
    fun observeSharedBoard(shareCode: String): Flow<SharedBoard?>
    suspend fun getSharedBoardOnce(shareCode: String): Result<SharedBoard?>
    suspend fun ensureInitialWorkspace(userId: String): Result<Unit>
    suspend fun saveSettings(
        userId: String,
        hoursPerDay: Double,
        otMultiplier: Double,
        viewMode: String,
        allProjectsShareCode: String? = null
    ): Result<Unit>
    suspend fun createProject(
        userId: String,
        name: String,
        note: String
    ): Result<String>
    suspend fun updateProject(
        userId: String,
        project: Project
    ): Result<Unit>
    suspend fun deleteProject(
        userId: String,
        project: Project
    ): Result<Unit>
    suspend fun publishSharedBoard(
        userId: String,
        ownerName: String,
        scopeType: String,
        scopeTitle: String,
        existingShareCode: String?,
        settings: UserSettings,
        projectsToPublish: List<Project>
    ): Result<String>
    suspend fun restoreWorkspace(
        userId: String,
        settings: UserSettings,
        projects: List<Project>,
        replaceExisting: Boolean
    ): Result<Int>
}
