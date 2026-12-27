package dev.dualhome

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class Mode { Locked, Primary, Decoy }

class Pins(private val sign: (ByteArray) -> ByteArray) {
    private val format = Regex("[0-9]{6}")
    private fun verifier(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 600_000, 256)
        return try {
            sign(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        } finally {
            spec.clearPassword()
        }
    }

    fun enroll(primary: String, decoy: String): ByteArray {
        require(primary.matches(format) && decoy.matches(format) && primary != decoy)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return salt + verifier(primary, salt) + verifier(decoy, salt)
    }

    fun check(pin: String, record: ByteArray): Mode {
        if (!pin.matches(format) || record.size != 80) return Mode.Locked
        val candidate = verifier(pin, record.copyOfRange(0, 16))
        val primary = MessageDigest.isEqual(candidate, record.copyOfRange(16, 48))
        val decoy = MessageDigest.isEqual(candidate, record.copyOfRange(48, 80))
        return when {
            primary && !decoy -> Mode.Primary
            decoy && !primary -> Mode.Decoy
            else -> Mode.Locked
        }
    }
}
