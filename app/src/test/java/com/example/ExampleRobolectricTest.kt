package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.APP_AUTHOR_NAME
import com.example.data.APP_VERSION_NAME
import com.example.data.LocalTimesheetDataSource
import com.example.data.UserSettings
import com.google.firebase.FirebaseApp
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
    assertEquals("1.2", APP_VERSION_NAME)
  }

  @Test
  fun `main activity launches without crash even without firebase`() {
    // Ensure launch succeeds cleanly whether Firebase is initialized or absent
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Bảng chấm công", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText(APP_AUTHOR_NAME, substring = true).assertIsDisplayed()
  }

  @Test
  fun `local data source persists projects and read only zalo board`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localStore = LocalTimesheetDataSource(context)
    localStore.ensureInitialWorkspace(LocalTimesheetDataSource.LOCAL_USER_ID)

    val projects = localStore.observeProjects(LocalTimesheetDataSource.LOCAL_USER_ID).first()
    assertTrue("Expected starter project", projects.isNotEmpty())

    val shareResult = localStore.publishSharedBoard(
      userId = LocalTimesheetDataSource.LOCAL_USER_ID,
      ownerName = APP_AUTHOR_NAME,
      scopeType = "project",
      scopeTitle = projects.first().name,
      existingShareCode = null,
      settings = UserSettings(userId = LocalTimesheetDataSource.LOCAL_USER_ID),
      projectsToPublish = listOf(projects.first())
    )
    assertTrue("Expected share board publish to succeed", shareResult.isSuccess)
    val code = shareResult.getOrThrow()

    // Reload from disk in a fresh instance to verify durability
    val reloadedStore = LocalTimesheetDataSource(context)
    val board = reloadedStore.getSharedBoardOnce(code).getOrNull()
    assertNotNull("Expected saved read-only Zalo board to persist on disk", board)
    assertTrue("Shared board must always be read-only", board!!.readOnly)
  }
}
