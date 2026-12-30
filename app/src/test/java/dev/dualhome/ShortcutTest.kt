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

    @Test fun editAndSaveLayout() {
        showLauncher(Mode.Primary)
        compose.onNodeWithText("Layout").performClick()
        compose.onNodeWithText("Import screenshot").assertIsDisplayed()
        compose.onNodeWithContentDescription("Columns 5").performClick()
        compose.onNodeWithContentDescription("Dock 1").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Row 1 column 5").performScrollTo().performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.onNodeWithText("All apps").assertExists()
        assertEquals(Shortcut.Phone, HomeGrid.load(compose.activity).cells[4])
        compose.onNodeWithText("Lock").performClick()
        showLauncher(Mode.Decoy)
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
        showLauncher(Mode.Decoy)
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
