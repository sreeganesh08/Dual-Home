package dev.dualhome

import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.security.MessageDigest
import java.util.Properties
import javax.net.ssl.HttpsURLConnection

private const val ROOT = "https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads"
private const val MAX_APK = 128L * 1024 * 1024

internal data class Release(
    val version: String, val code: Long, val bytes: Long, val hash: String, val notes: String
) {
    init {
        require(version.matches(Regex("""[0-9]{1,5}(\.[0-9]{1,5}){1,2}""")))
        require(code in 1..Int.MAX_VALUE.toLong() && bytes in 1..MAX_APK)
        require(hash.matches(Regex("[0-9a-f]{64}")))
        require(notes.length in 1..1500)
    }

    // Only the version can vary. Never accept an arbitrary download URL from metadata.
    val apkUrl get() = "$ROOT/v$version/DualHome-$version.apk"

    fun accepts(installed: Identity, candidate: Identity): Boolean =
        code > installed.code && candidate.code == code && candidate.version == version &&
            candidate.packageName == installed.packageName && installed.signers.isNotEmpty() &&
            candidate.signers == installed.signers

    fun copyVerified(input: InputStream, output: OutputStream, progress: (Long) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var count = 0L
        while (true) {
            val n = input.read(buffer)
            if (n == -1) break
            count += n
            require(count <= bytes)
            digest.update(buffer, 0, n)
            output.write(buffer, 0, n)
            progress(count)
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        require(count == bytes && actual == hash)
    }

    companion object {
        fun parse(text: String): Release {
            require(text.length <= 8192)
            val data = Properties().apply { load(text.reader()) }
            fun field(name: String) = requireNotNull(data.getProperty(name)).trim()
            return Release(field("version"), field("code").toLong(), field("bytes").toLong(),
                field("sha256"), field("notes"))
        }

        fun latest() = fetch("$ROOT/latest.properties") { input ->
            val buffer = ByteArray(8193)
            var size = 0
            while (size < buffer.size) {
                val n = input.read(buffer, size, buffer.size - size)
                if (n < 0) break
                size += n
            }
            require(size <= 8192)
            parse(String(buffer, 0, size, Charsets.UTF_8))
        }
    }

    fun download(output: OutputStream, progress: (Long) -> Unit) =
        fetch(apkUrl) { copyVerified(it, output, progress) }
}

internal data class Identity(val packageName: String, val version: String, val code: Long, val signers: Set<String>)

private fun <T> fetch(url: String, read: (InputStream) -> T): T {
    val connection = URL(url).openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.useCaches = false
        connection.setRequestProperty("Accept-Encoding", "identity")
        if (connection.responseCode != 200) throw java.io.IOException("HTTP ${connection.responseCode}")
        return connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}
