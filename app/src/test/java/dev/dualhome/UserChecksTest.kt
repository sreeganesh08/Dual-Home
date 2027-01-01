package dev.dualhome

import org.junit.Assert.*
import org.junit.Test

class UserChecksTest {
    @Test fun disabledInterfaceIsSeparateFromCapacity() {
        val report = capabilities(intArrayOf(4, 0, 1, 1, 3))
        assertTrue(report.contains("Maximum users — 4"))
        assertTrue(report.contains("interface is disabled"))
        assertTrue(report.contains("type quota available — yes"))
    }

    @Test fun limitsAndTypeRestrictionsAreDistinct() {
        assertTrue(capabilities(intArrayOf(1, 1, 1, 0, 0)).contains("single-user limit"))
        assertTrue(capabilities(intArrayOf(4, 1, 0, 0, 0)).contains("type is disabled"))
        assertTrue(capabilities(intArrayOf(4, 1, 1, 1, 0)).contains("no capacity"))
        assertTrue(capabilities(intArrayOf(4, 1, 1, 1, 3)).contains("unverified"))
    }

    @Test fun missingOrUnexpectedResponsesStayUnknown() {
        for (result in listOf(null, intArrayOf(1), intArrayOf(-1, -1, 5, -1, -1))) {
            val report = capabilities(result)
            assertEquals(5, report.lines().count { it.endsWith("unknown") })
            assertFalse(report.contains("disabled"))
        }
    }
}
