package dev.dualhome

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h850dp")
class SamsungHomeTest {
    @get:Rule val compose = createAndroidComposeRule<HomeActivity>()
    private val home get() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    private fun candidate() = ActivityInfo().apply {
        packageName = ONE_UI
        name = "example.SamsungHome"
        enabled = true
        exported = true
        applicationInfo = ApplicationInfo().apply {
            packageName = ONE_UI
            flags = ApplicationInfo.FLAG_SYSTEM
            enabled = true
        }
    }

    @Test fun onlyExportedSamsungSystemHomeIsEligible() {
        val rejected = listOf(candidate().apply { exported = false }, candidate().apply { enabled = false },
            candidate().apply { packageName = "other" }, candidate().apply { applicationInfo.flags = 0 })
        assertNull(samsungHomeIntent(rejected))
        val intent = samsungHomeIntent(rejected + candidate())!!
        assertEquals(ONE_UI, intent.component?.packageName)
        assertTrue(intent.hasCategory(Intent.CATEGORY_HOME))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun homeSessionCannotBeReplayedAfterLockOrQuickBounce() {
        val session = HomeForwarding()
        assertFalse(session.consume(home, 3000))
        session.started(100)
        assertTrue(session.consume(home, 3000))
        assertFalse(session.consume(home, 5000))
        session.started(100)
        session.clear()
        assertFalse(session.consume(home, 3000))
        session.started(100)
        assertFalse(session.consume(home, 150))
        session.started(100)
        assertFalse(session.consume(home.addCategory(Intent.CATEGORY_LAUNCHER), 3000))
    }

    private fun unlocked(mode: Mode, controls: Boolean = false): Intent? {
        val activity = compose.activity
        shadowOf(activity.packageManager).addResolveInfoForIntent(home.setPackage(ONE_UI),
            ResolveInfo().apply { activityInfo = candidate() })
        compose.runOnUiThread {
            activity.setContent {
                activity.Launcher { unlock ->
                    Button(onClick = { unlock(mode) }) { Text("Unlock") }
                }
            }
        }
        if (controls) compose.onNodeWithText("Dual Home controls").performClick()
        compose.onNodeWithText("Unlock").performClick()
        return shadowOf(activity).nextStartedActivity
    }

    @Test fun primaryLaunchesSamsungAndLocksBehindIt() {
        assertEquals(ONE_UI, unlocked(Mode.Primary)?.component?.packageName)
        compose.onNodeWithText("All apps").assertDoesNotExist()
        compose.onNodeWithText("Unlock").assertExists()
    }

    @Test fun controlsRemainReachableOnSamsung() {
        assertNull(unlocked(Mode.Primary, controls = true))
        compose.onNodeWithText("Updates").assertIsDisplayed()
        compose.onNodeWithText("Check real app support").performClick()
        compose.onNodeWithText("Real apps for lending").assertIsDisplayed()
        assertNull(shadowOf(compose.activity).nextStartedActivity)
        compose.onNodeWithText("Back to controls").performClick()
        compose.onNodeWithText("Updates").assertIsDisplayed()
    }

    @Test fun userSettingsIgnoresThirdPartyHandlers() {
        val activity = compose.activity
        val action = Intent("android.settings.USER_SETTINGS")
        val pm = shadowOf(activity.packageManager)
        pm.addResolveInfoForIntent(action, ResolveInfo().apply {
            isDefault = true
            activityInfo = candidate().apply { applicationInfo.flags = 0 }
        })
        assertNull(userSettings(activity))
        pm.addResolveInfoForIntent(action, ResolveInfo().apply {
            isDefault = true
            activityInfo = candidate().apply { name = "example.Users" }
        })
        assertEquals("example.Users", userSettings(activity)?.component?.className)
    }

    @Test fun secondaryAlwaysUsesLending() {
        assertEquals(LendingActivity::class.java.name, unlocked(Mode.Decoy, controls = true)?.component?.className)
        compose.onNodeWithText("Check real app support").assertDoesNotExist()
        compose.onNodeWithText("All apps").assertDoesNotExist()
    }
}
