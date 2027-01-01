package dev.dualhome

import org.junit.Assert.*
import org.junit.Test

class ShizukuCheckTest {
    @Test fun neverQueriesWithoutShellAndConsent() {
        fun check(uid: Int, granted: Boolean, denied: Boolean = false, api: Int = 13) =
            shellProbe(api, uid, granted, denied) { throw AssertionError("Unexpected permission check") }
        assertTrue(check(2000, false).requestable)
        assertFalse(check(2000, false, true).requestable)
        assertFalse(check(0, true).requestable)
        assertFalse(check(1000, true).requestable)
        assertFalse(check(2000, true, api = 10).requestable)
    }

    @Test fun checksOnlyRelevantPermissionsAndNeverPromisesSwitching() {
        val reads = mutableListOf<String>()
        val report = shellProbe(13, 2000, true, false) { reads.add(it); 0 }
        assertEquals(listOf("CREATE_USERS", "MANAGE_USERS", "INTERACT_ACROSS_USERS_FULL")
            .map { "android.permission.$it" }, reads)
        assertTrue(report.status.contains("unverified"))
    }

    @Test fun distinguishesDeniedAndUnavailable() {
        val denied = shellProbe(13, 2000, true, false) { -1 }
        assertTrue(denied.status.contains("lacks both"))
        val failed = shellProbe(13, 2000, true, false) { throw SecurityException() }
        assertTrue(failed.status.contains("Incomplete"))
        assertTrue(failed.status.contains("unknown"))
    }
}
