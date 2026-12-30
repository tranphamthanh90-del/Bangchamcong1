package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.APP_AUTHOR_NAME
import com.example.data.APP_VERSION_NAME
import com.example.data.DayCell
import com.example.data.DayKey
import com.example.data.FollowedBoardsStore
import com.example.data.LocalTimesheetDataSource
import com.example.data.Project
import com.example.data.SharedBoard
import com.example.data.UserSettings
import com.example.data.WeekSheet
import com.example.data.Worker
import com.example.util.ExtractedShareInput
import com.example.util.LocalBackupManager
import com.example.util.ShareCodeCodec
import com.example.util.ZaloShareHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Bảng chấm công", appName)
    assertEquals("1.4", APP_VERSION_NAME)
    assertTrue(context.getString(R.string.cd_local_backup).contains("Sao lưu"))
    assertTrue(context.getString(R.string.cd_rotate_landscape).contains("Quay ngang"))
  }

  @Test
  fun `main activity launches cleanly in v1_4`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Bảng chấm công", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText(APP_AUTHOR_NAME, substring = true).assertIsDisplayed()
  }

  @Test
  fun `cross device zalo share code encodes decodes and persists in followed store`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val worker = Worker(
      workerId = "w-1",
      name = "Nguyễn Văn A",
      role = "thợ",
      wage = 600_000L,
      days = mapOf(
        DayKey.T2.key to DayCell(base = 1.0, ot = 2.0),
        DayKey.T3.key to DayCell(base = 1.0, ot = 0.0)
      )
    )
    val project = Project(
      id = "proj-test",
      name = "Công trình Tân Phú",
      note = "Nhà phố 3 tầng",
      activeWeekId = "week-1",
      weeks = listOf(WeekSheet(weekId = "week-1", name = "TUẦN 1", workers = listOf(worker)))
    )
    val settings = UserSettings(hoursPerDay = 8.0, otMultiplier = 1.5)

    // 1. Sender encodes cross-device portable share code & Zalo message
    val token = ShareCodeCodec.encodeSnapshotToken(
      shareCode = "BCC-2UARV9",
      ownerName = APP_AUTHOR_NAME,
      scopeType = "project",
      scopeTitle = project.name,
      settings = settings,
      projects = listOf(project)
    )
    assertTrue("Expected BCC1- prefix", token.startsWith(ShareCodeCodec.TOKEN_PREFIX))

    val zaloMessage = ZaloShareHelper.buildZaloReadOnlyShareMessage(
      scopeTitle = project.name,
      shareCode = "BCC-2UARV9",
      portableToken = token,
      settings = settings,
      projects = listOf(project)
    )

    // 2. Recipient pastes the ENTIRE Zalo message into OpenSharedCodeDialog
    val extracted = ShareCodeCodec.extractShareInput(zaloMessage)
    assertTrue("Expected embedded snapshot extraction", extracted is ExtractedShareInput.EmbeddedSnapshot)
    val decodedBoard = (extracted as ExtractedShareInput.EmbeddedSnapshot).board
    assertEquals("BCC-2UARV9", decodedBoard.shareCode)
    assertEquals("Công trình Tân Phú", decodedBoard.scopeTitle)
    assertTrue("Shared board must be strictly read-only", decodedBoard.readOnly)
    assertEquals(1, decodedBoard.projects.size)
    assertEquals(600_000L, decodedBoard.projects.first().weeks.first().workers.first().wage)
    assertEquals(2.0, decodedBoard.projects.first().weeks.first().workers.first().days[DayKey.T2.key]!!.ot, 0.001)

    // 3. Recipient saves into FollowedBoardsStore and reloads from disk
    val followedStore = FollowedBoardsStore(context)
    followedStore.saveFollowedBoard(decodedBoard)
    val reloadedStore = FollowedBoardsStore(context)
    val saved = reloadedStore.getBoard("BCC-2UARV9")
    assertNotNull("Expected followed board to persist on disk", saved)
    assertEquals("Công trình Tân Phú", saved!!.scopeTitle)
    assertTrue(saved.readOnly)
  }

  @Test
  fun `local backup serializes parses saves snapshot and restores workspace`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val worker = Worker(
      workerId = "w-bk-1",
      name = "Trần Văn B",
      role = "thợ",
      wage = 550_000L,
      days = mapOf(DayKey.T4.key to DayCell(base = 1.0, ot = 3.0))
    )
    val backupProject = Project(
      id = "proj-backup-1",
      name = "Công trình Bình Chánh",
      note = "Biệt thự sân vườn",
      activeWeekId = "week-bk-1",
      weeks = listOf(WeekSheet(weekId = "week-bk-1", name = "TUẦN 1", workers = listOf(worker)))
    )
    val backupSettings = UserSettings(hoursPerDay = 9.0, otMultiplier = 1.5)
    val followed = SharedBoard(
      shareCode = "BCC-FOLLOW1",
      ownerName = APP_AUTHOR_NAME,
      scopeTitle = "Công trình theo dõi",
      projects = listOf(backupProject),
      readOnly = true
    )

    // 1. Serialize & save internal snapshot
    val json = LocalBackupManager.serializeBackup(
      settings = backupSettings,
      projects = listOf(backupProject),
      followedBoards = listOf(followed)
    )
    val savedFile = LocalBackupManager.saveInternalSnapshot(context, "test_backup.json", json).getOrThrow()
    assertTrue(savedFile.exists())

    // 2. List & parse backup
    val entries = LocalBackupManager.listInternalBackups(context)
    assertTrue(entries.any { it.fileName == "test_backup.json" })
    val loadedJson = LocalBackupManager.readInternalBackup(savedFile.absolutePath).getOrThrow()
    val payload = LocalBackupManager.parseBackup(loadedJson).getOrThrow()
    assertEquals(1, payload.projects.size)
    assertEquals("Công trình Bình Chánh", payload.projects.first().name)
    assertEquals(9.0, payload.settings.hoursPerDay, 0.001)
    assertEquals(1, payload.followedBoards.size)
    assertTrue(payload.followedBoards.first().readOnly)

    // 3. Restore into LocalTimesheetDataSource (replace mode)
    val localStore = LocalTimesheetDataSource(context)
    localStore.ensureInitialWorkspace(LocalTimesheetDataSource.LOCAL_USER_ID)
    val restoreCount = localStore.restoreWorkspace(
      userId = LocalTimesheetDataSource.LOCAL_USER_ID,
      settings = payload.settings,
      projects = payload.projects,
      replaceExisting = true
    ).getOrThrow()
    assertEquals(1, restoreCount)

    val projectsAfter = localStore.observeProjects(LocalTimesheetDataSource.LOCAL_USER_ID).first()
    assertEquals(1, projectsAfter.size)
    assertEquals("Công trình Bình Chánh", projectsAfter.first().name)
    assertEquals(550_000L, projectsAfter.first().weeks.first().workers.first().wage)
    val settingsAfter = localStore.observeSettings(LocalTimesheetDataSource.LOCAL_USER_ID).first()
    assertEquals(9.0, settingsAfter.hoursPerDay, 0.001)
  }
}
