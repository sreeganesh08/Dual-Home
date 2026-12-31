package dev.dualhome

import androidx.activity.compose.setContent
import androidx.compose.material3.*
import android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h850dp")
class ShortcutTest {
    @get:Rule val compose = createAndroidComposeRule<HomeActivity>()

    // Substitute only PIN entry. Keep the actual activity window and Compose hierarchy.
    private fun showLauncher(mode: Mode) {
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                activity.Launcher { unlock ->
                    Button(onClick = { unlock(mode) }) { Text("Test unlock") }
                }
            }
        }
        compose.onNodeWithText("Test unlock").performClick()
    }

    private fun showUnpinnedDecoy() {
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Unpinned decoy").performClick()
    }

    @Test fun secondaryPinStartsLendingAndLeavesLauncherLocked() {
        showLauncher(Mode.Decoy)
        val intent = org.robolectric.Shadows.shadowOf(compose.activity).nextStartedActivity
        assertEquals(LendingActivity::class.java.name, intent.component?.className)
        assertEquals(true, intent.getBooleanExtra(LendingActivity.AUTO, false))
        compose.onNodeWithText("Test unlock").assertExists()
        compose.onNodeWithText("All apps").assertDoesNotExist()
        compose.onNodeWithText("WhatsApp").assertDoesNotExist()
        checkWallpaper(false)
    }

    @Test fun primaryCanStillRequestGuidedLending() {
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Lend phone").performClick()
        val intent = org.robolectric.Shadows.shadowOf(compose.activity).nextStartedActivity
        assertEquals(LendingActivity::class.java.name, intent.component?.className)
        assertEquals(false, intent.getBooleanExtra(LendingActivity.AUTO, true))
        compose.onNodeWithText("Test unlock").assertExists()
    }

    // Exported in Chromium from editor/studio.js with Instagram and WhatsApp grouped.
    private val desktop = """{"format":"dualhome-1","size":16,"items":[{"apps":["Feed","Chats"],"x":15.5,"y":10.3,"dock":false},{"apps":["Gallery"],"x":38.5,"y":57,"dock":false},{"apps":["Messages"],"x":61.5,"y":57,"dock":false},{"apps":["Weather"],"x":84.5,"y":10.3,"dock":false},{"apps":["Phone"],"x":19,"y":88.8,"dock":true},{"apps":["Chrome"],"x":50,"y":88.8,"dock":true},{"apps":["Camera"],"x":81,"y":88.8,"dock":true}]}"""

    @Test fun rejectInvalidDesktopLayouts() {
        assertEquals(7, DesktopLayout.parse(desktop)?.items?.size)
        for (bad in listOf("{}", desktop.replace("Chats", "Phone"), desktop.replace("Phone", "Unknown"),
            desktop.replace("15.5", "-2"), desktop.replace("38.5", "61.5"), desktop.repeat(30))) {
            assertEquals(null, DesktopLayout.parse(bad))
        }
    }

    @Test fun importDesktopAndLaunchFolder() {
        val activity = compose.activity
        val uri = android.net.Uri.parse("content://files/layout.json")
        org.robolectric.Shadows.shadowOf(activity.contentResolver).registerInputStream(uri, desktop.byteInputStream())
        compose.runOnUiThread { activity.setContent { MaterialTheme { DesktopReview(activity, uri) {} } } }
        compose.waitUntil(10000) { compose.onAllNodesWithText("Folder").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(null, DesktopLayout.load(activity))
        compose.onNodeWithText("Save").performClick()
        assertEquals(DesktopLayout.parse(desktop), DesktopLayout.load(activity))
        showUnpinnedDecoy()
        checkWallpaper(true)
        compose.onNodeWithContentDescription("Folder").performClick()
        compose.onNodeWithText("WhatsApp").performClick()
        checkWallpaper(false)
        compose.onNodeWithText("‹  Home").performClick()
        compose.onNodeWithContentDescription("Camera").assertIsDisplayed()
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Test unlock").assertExists()
    }

    @Test fun installedIconStillOpensDecoy() {
        val pm = org.robolectric.Shadows.shadowOf(compose.activity.packageManager)
        pm.setApplicationIcon("com.whatsapp", android.graphics.drawable.ColorDrawable(android.graphics.Color.GREEN))
        showUnpinnedDecoy()
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("installed-Chats", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("WhatsApp").performClick()
        compose.onNodeWithText("‹  Home").assertIsDisplayed()
        assertEquals(null, org.robolectric.Shadows.shadowOf(compose.activity).nextStartedActivity)
    }

    @Test fun iconPreferences() {
        assertEquals("com.samsung.android.messaging", Shortcut.Messages.iconPackages("com.samsung.android.messaging").first())
        assertEquals("com.google.android.apps.messaging", Shortcut.Messages.iconPackages("other.app").first())
        assertEquals("com.sec.android.gallery3d", Shortcut.Gallery.iconPackages().first())
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Layout").performClick()
        compose.onNodeWithContentDescription("Use installed app icons").assertIsOn().performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(false, compose.activity.layoutPrefs().getBoolean("installedIcons", true))
    }

    @Test fun editAndSaveLayout() {
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Layout").performClick()
        compose.onNodeWithText("Import desktop layout").assertIsDisplayed()
        compose.onNodeWithText("Import screenshot").assertIsDisplayed()
        compose.onNodeWithContentDescription("Columns 5").performClick()
        compose.onNodeWithContentDescription("Dock 1").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Row 1 column 5").performScrollTo().performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.onNodeWithText("All apps").assertExists()
        assertEquals(Shortcut.Phone, HomeGrid.load(compose.activity).cells[4])
        compose.onNodeWithText("Lock").performClick()
        showUnpinnedDecoy()
        compose.onNodeWithText("Layout").assertDoesNotExist()
        compose.onNodeWithText("Phone").assertIsDisplayed().performClick()
        compose.onNodeWithText("‹  Home").assertIsDisplayed()
    }

    @Test fun primaryDrawerRemainsOpaque() {
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Updates").assertIsDisplayed()
        checkWallpaper(false)
        compose.onNodeWithText("Lock").performClick()
        compose.onNodeWithText("Test unlock").assertExists()
    }

    private fun checkWallpaper(expected: Boolean) {
        val window = compose.activity.window
        compose.runOnIdle { assertEquals(expected, (window.attributes.flags and FLAG_SHOW_WALLPAPER) != 0) }
    }

    @Test fun openAllShortcutsAndReturnHome() {
        showUnpinnedDecoy()
        compose.onNodeWithText("Updates").assertDoesNotExist()
        for (item in Shortcut.entries) {
            checkWallpaper(true)
            compose.onNodeWithText(item.title).performTouchInput { click() }
            checkWallpaper(false)
            compose.onNodeWithText("‹  Home").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Lock launcher").assertExists()
        }
        compose.onNodeWithContentDescription("Lock launcher").performClick()
        compose.onNodeWithText("Test unlock").assertExists()
        checkWallpaper(false)
    }
}
