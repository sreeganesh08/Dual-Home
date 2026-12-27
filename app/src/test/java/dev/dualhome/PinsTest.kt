package dev.dualhome

import org.junit.Assert.*
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class PinsTest {
    private val pins = Pins {
        Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(ByteArray(32) { 7 }, "HmacSHA256"))
        }.doFinal(it)
    }

    @Test fun routing() {
        val record = pins.enroll("012345", "234567")
        assertEquals(Mode.Primary, pins.check("012345", record))
        assertEquals(Mode.Decoy, pins.check("234567", record))
        assertEquals(Mode.Locked, pins.check("000000", record))
        assertEquals(Mode.Locked, pins.check("012345", record.copyOf(79)))
        assertEquals(Mode.Locked, pins.check("12345", record))
        record.copyInto(record, 48, 16, 48)
        assertEquals(Mode.Locked, pins.check("012345", record))
    }

    @Test fun rejectInvalidSetup() {
        for (value in listOf("123456", "12345", "abcdef", "1234567")) {
            assertThrows(IllegalArgumentException::class.java) { pins.enroll("123456", value) }
        }
    }
}
