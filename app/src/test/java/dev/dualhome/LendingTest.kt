package dev.dualhome

import android.app.ActivityManager
import android.app.NotificationManager
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h850dp")
class LendingTest {
    @get:Rule val compose = createAndroidComposeRule<HomeActivity>()
    private val pinned = LendingChecks(true, NotificationManager.INTERRUPTION_FILTER_PRIORITY,
        ActivityManager.LOCK_TASK_MODE_PINNED)
    private val free = pinned.copy(task = ActivityManager.LOCK_TASK_MODE_NONE)

    @Test fun autoRequestRequiresReviewedSecondaryUnlockAndLiveChecks() {
        assertTrue(free.canAutoRequest(true, true, true))
        assertFalse(free.canAutoRequest(false, true, true))
        assertFalse(free.canAutoRequest(true, false, true))
        assertFalse(free.canAutoRequest(true, true, false))
        assertFalse(pinned.canAutoRequest(true, true, true))
        assertFalse(free.copy(secure = false).canAutoRequest(true, true, true))
        assertFalse(free.copy(filter = NotificationManager.INTERRUPTION_FILTER_ALL).canAutoRequest(true, true, true))
        assertEquals(LendingPhase.Ended, LendingPhase.Ended.checked(free, 1, 10))
    }

    @Test fun mustWaitForPinningAndExplicitReview() {
        val waiting = LendingPhase.Waiting
        assertEquals(waiting, waiting.checked(free, 1, 10))
        assertEquals(LendingPhase.Ended, waiting.checked(free, 10, 10))
        assertEquals(LendingPhase.Review, waiting.checked(pinned, 1, 10))
        assertEquals(LendingPhase.Review, LendingPhase.Review.checked(pinned, 1, 10))
        assertEquals(LendingPhase.Ended, LendingPhase.Setup.checked(pinned, 1, 10))
    }

    @Test fun lossOfProtectionOrExpiryEndsSession() {
        for (phase in listOf(LendingPhase.Active, LendingPhase.Review)) {
            for (bad in listOf(free, pinned.copy(secure = false), pinned.copy(filter = 0),
                pinned.copy(filter = NotificationManager.INTERRUPTION_FILTER_ALL),
                pinned.copy(task = ActivityManager.LOCK_TASK_MODE_LOCKED))) {
                assertEquals(LendingPhase.Ended, phase.checked(bad, 2, 10))
            }
            assertEquals(LendingPhase.Ended, phase.checked(pinned, 10, 10))
        }
        assertEquals(LendingPhase.Ended, LendingPhase.Ended.checked(pinned, 3, 10))
    }

    @Test fun setupExplainsMissingDnd() {
        val activity = compose.activity
        var requested = false
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme { LendingPanel(LendingPhase.Setup, free.copy(filter = 1), {}, { requested = true }, {}) }
            }
        }
        compose.onNodeWithText("Request screen pinning").assertIsNotEnabled()
        compose.onNodeWithText("Turn on Do Not Disturb", substring = true).assertExists()
        assertFalse(requested)
    }

    @Test fun firstTestCanRequestPinningBeforeVerifyingUnpin() {
        val activity = compose.activity
        var requests = 0
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme { LendingPanel(LendingPhase.Setup, free, {}, { requests++ }, {}) }
            }
        }
        compose.onNodeWithText("Request screen pinning").assertIsEnabled().performClick()
        assertEquals(1, requests)
    }

    @Test fun reviewStillRequiresExplicitVerification() {
        val activity = compose.activity
        var started = false
        compose.runOnUiThread {
            activity.setContent {
                MaterialTheme { LendingPanel(LendingPhase.Review, pinned, {}, {}, { started = true }) }
            }
        }
        val start = compose.onNodeWithText("Start lending for 15 minutes")
        start.assertIsNotEnabled()
        compose.onNodeWithText("I tested unpinning", substring = true).performScrollTo().performClick()
        start.performScrollTo().assertIsEnabled().performClick()
        assertTrue(started)
    }

    @Test fun explainEachPrerequisite() {
        assertNull(free.pinBlocker())
        assertNotNull(free.copy(task = -1).pinBlocker())
        assertNotNull(pinned.pinBlocker())
        assertNotNull(free.copy(secure = false).pinBlocker())
        assertNotNull(free.copy(filter = 0).pinBlocker())
    }

    @Test fun lendingExcludesPriorPhotosPermissionRequestsAndDrawer() {
        val activity = compose.activity
        val roll = CameraRoll(activity.noBackupFilesDir.resolve("decoy-photos"))
        val photo = roll.finish(roll.pending().apply { writeBytes(byteArrayOf(1)) })
        compose.runOnUiThread { activity.setContent { MaterialTheme { LendingHome {} } } }
        compose.onNodeWithText("Lend phone").assertDoesNotExist()
        compose.onNodeWithText("Updates").assertDoesNotExist()
        compose.onNodeWithText("Camera").performClick()
        compose.onNodeWithText("Camera permission needed").assertIsDisplayed()
        compose.onNodeWithText("Allow camera").assertDoesNotExist()
        compose.onNodeWithText("‹  Home").performClick()
        compose.onNodeWithText("Gallery").performClick()
        compose.onNodeWithText("Camera photos are deleted when lending ends.").assertExists()
        compose.onNodeWithText("Pictures").assertExists()
        compose.onNodeWithText("Camera  •  1").assertDoesNotExist()
        assertTrue(photo.exists())
    }
}
