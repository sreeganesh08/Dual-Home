package dev.dualhome

import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    private val installed = Identity("dev.dualhome", "2.2", 4, setOf("key"))
    private val next = installed.copy(version = "2.3", code = 5)
    private val text = """
        version=2.3
        code=5
        bytes=3
        sha256=ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad
        notes=Primary drawer updates
    """.trimIndent()
    private val release = Release.parse(text)

    @Test fun acceptsOnlyMatchingNewerPackageAndSigner() {
        assertTrue(release.accepts(installed, next))
        assertFalse(release.accepts(next, next))
        assertFalse(release.accepts(next.copy(code = 6), next))
        assertFalse(release.accepts(installed, next.copy(packageName = "other")))
        assertFalse(release.accepts(installed, next.copy(version = "2.4")))
        assertFalse(release.accepts(installed, next.copy(code = 6)))
        assertFalse(release.accepts(installed, next.copy(signers = setOf("other"))))
        assertFalse(release.accepts(installed.copy(signers = emptySet()), next.copy(signers = emptySet())))
    }

    @Test fun rejectsBadMetadataAndFixesOrigin() {
        assertEquals("https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads/v2.3/DualHome-2.3.apk",
            Release.parse(text + "\nurl=https://other.example").apkUrl)
        for (bad in listOf("", text.replace("2.3", "../2"), text.replace("bytes=3","bytes=150000000"),
            text.replace("code=5","code=0"), text.replace("ba7816","zzzzzz"), text.repeat(100))) {
            assertThrows(IllegalArgumentException::class.java) { Release.parse(bad) }
        }
    }

    @Test fun verifiesExactBytes() {
        val out = ByteArrayOutputStream()
        release.copyVerified("abc".byteInputStream(), out) { assertEquals(3L, it) }
        assertEquals("abc", out.toString())
        for (bad in listOf("ab", "abd", "abcd")) {
            assertThrows(IllegalArgumentException::class.java) {
                release.copyVerified(bad.byteInputStream(), ByteArrayOutputStream()) {}
            }
        }
    }
}
