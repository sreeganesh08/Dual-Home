package dev.dualhome

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CameraRollTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun savesPersistAndStaySeparateFromOtherPictures() {
        val dir = File(folder.root, "decoy")
        val roll = CameraRoll(dir)
        File(folder.root, "other.jpg").writeText("outside")
        val pending = roll.pending().apply { writeText("in progress") }
        assertTrue(roll.photos().isEmpty())
        val saved = roll.finish(pending)
        assertEquals(listOf(saved), CameraRoll(dir).photos())
        assertTrue(saved.delete())
        assertTrue(roll.photos().isEmpty())
    }

    @Test fun emptyCaptureCannotBePublished() {
        val roll = CameraRoll(folder.root)
        val empty = roll.pending().apply { createNewFile() }
        assertThrows(IllegalStateException::class.java) { roll.finish(empty) }
        assertTrue(roll.photos().isEmpty())
    }

    @Test fun newestFirstWithoutDiscardingOlderPictures() {
        val roll = CameraRoll(folder.root)
        val captures = (1..26).map { n ->
            val saved = roll.finish(roll.pending().apply { writeText("photo $n") })
            assertTrue(saved.setLastModified(n * 10000L))
            saved
        }
        assertEquals(captures.reversed(), roll.photos())
    }
}
