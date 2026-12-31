package dev.dualhome

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.service.notification.Condition
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LendingDndTest {
    private val available = LendingChecks(true, NotificationManager.INTERRUPTION_FILTER_ALL,
        ActivityManager.LOCK_TASK_MODE_NONE)
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    @Test fun onlySecondaryWhenOffAndAllowed() {
        assertTrue(available.shouldStartDnd(true, true))
        assertFalse(available.shouldStartDnd(false, true))
        assertFalse(available.shouldStartDnd(true, false))
        assertFalse(available.copy(secure = false).shouldStartDnd(true, true))
        assertFalse(available.copy(task = ActivityManager.LOCK_TASK_MODE_PINNED).shouldStartDnd(true, true))
        for (filter in listOf(0, NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            NotificationManager.INTERRUPTION_FILTER_ALARMS, NotificationManager.INTERRUPTION_FILTER_NONE)) {
            assertFalse(available.copy(filter = filter).shouldStartDnd(true, true))
        }
    }

    @Test fun signalsOnlyOwnedRuleAndReusesItAcrossSessions() {
        shadowOf(manager).setNotificationPolicyAccessGranted(true)
        val events = mutableListOf<Pair<String, Int>>()
        val dnd = LendingDnd(context) { id, state -> events.add(id to state.state) }
        assertTrue(dnd.start(true, available))
        val id = events.single().first
        assertEquals("Dual Home lending", manager.getAutomaticZenRule(id).name)
        assertTrue(dnd.release())
        assertTrue(dnd.release())
        assertTrue(dnd.start(true, available))
        assertTrue(LendingDnd(context) { key, state -> events.add(key to state.state) }.release())
        assertEquals(List(2) { listOf(id to Condition.STATE_TRUE, id to Condition.STATE_FALSE) }.flatten(), events)
    }

    @Test fun manualDndDoesNotGetTurnedOff() {
        shadowOf(manager).setNotificationPolicyAccessGranted(true)
        val dnd = LendingDnd(context) { _, _ -> fail("Must not signal any rule") }
        assertFalse(dnd.start(true, available.copy(filter = NotificationManager.INTERRUPTION_FILTER_PRIORITY)))
        assertTrue(dnd.release())
        assertTrue(manager.automaticZenRules.isEmpty())
    }

    @Test fun retryAfterFailedCleanup() {
        shadowOf(manager).setNotificationPolicyAccessGranted(true)
        val dnd = LendingDnd(context) { _, state ->
            if (state.state == Condition.STATE_FALSE) throw SecurityException()
        }
        assertTrue(dnd.start(true, available))
        assertFalse(dnd.release())
        var cleaned = false
        assertTrue(LendingDnd(context) { _, state -> cleaned = state.state == Condition.STATE_FALSE }.release())
        assertTrue(cleaned)
    }

}
