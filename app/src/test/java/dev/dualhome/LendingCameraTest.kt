package dev.dualhome

import android.Manifest
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h850dp")
class LendingCameraTest {
    @get:Rule val compose = createAndroidComposeRule<LendingActivity>()

    @Test fun grantedPermissionOpensCameraInLendingActivity() {
        val activity = compose.activity
        shadowOf(activity.application).grantPermissions(Manifest.permission.CAMERA)
        compose.runOnUiThread {
            activity.setContent { MaterialTheme { LendingHome {} } }
        }
        compose.onNodeWithText("Camera").performClick()
        compose.onNodeWithContentDescription("Take photo").assertIsDisplayed()
        compose.onNodeWithText("Gallery").performClick()
        compose.onNodeWithText("Camera photos are deleted when lending ends.").assertExists()
        compose.onNodeWithText("‹  Home").performClick()
        compose.onNodeWithText("Camera").assertIsDisplayed()
    }
}
