package dev.dualhome

import java.io.File
import java.util.UUID

/** Holds only images taken inside the decoy. Never query MediaStore. */
internal class CameraRoll(private val directory: File, val temporary: Boolean = false) {
    companion object {
        fun lending(cache: File): CameraRoll {
            val root = cache.resolve("lending-camera")
            // Only one active lending task exists. Clean up after a previous process death.
            root.listFiles()?.forEach { it.deleteRecursively() }
            return CameraRoll(root.resolve(UUID.randomUUID().toString()), temporary = true)
        }
    }

    private var closed = false

    @Synchronized fun endLending() {
        check(temporary)
        closed = true
        directory.deleteRecursively()
    }

    @Synchronized fun pending(): File {
        check(!closed)
        check(directory.isDirectory || directory.mkdirs())
        return File(directory, "${UUID.randomUUID()}.pending")
    }

    @Synchronized fun finish(temp: File): File {
        check(!closed)
        require(temp.parentFile == directory && temp.extension == "pending")
        val picture = File(directory, "${temp.nameWithoutExtension}.jpg")
        check(temp.length() > 0 && temp.renameTo(picture))
        return picture
    }

    @Synchronized fun photos(): List<File> = if (closed) emptyList() else directory.listFiles().orEmpty()
        .filter { it.extension == "jpg" && it.isFile }
        .sortedByDescending { it.lastModified() }
}
