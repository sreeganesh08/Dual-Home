package dev.dualhome

import java.io.File
import java.util.UUID

/** Holds only images taken inside the decoy. Never query MediaStore. */
internal class CameraRoll(private val directory: File) {
    fun pending(): File {
        check(directory.isDirectory || directory.mkdirs())
        return File(directory, "${UUID.randomUUID()}.pending")
    }

    fun finish(temp: File): File {
        require(temp.parentFile == directory && temp.extension == "pending")
        val picture = File(directory, "${temp.nameWithoutExtension}.jpg")
        check(temp.length() > 0 && temp.renameTo(picture))
        return picture
    }

    fun photos(): List<File> = directory.listFiles().orEmpty()
        .filter { it.extension == "jpg" && it.isFile }
        .sortedByDescending { it.lastModified() }
}
