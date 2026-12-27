package dev.dualhome

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

object Gate {
    private const val alias = "home-pins-v1"

    private fun pins(create: Boolean): Pins {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = store.getKey(alias, null) as? SecretKey ?: run {
            check(create)
            KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN).build())
            }.generateKey()
        }
        return Pins { Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(it) }
    }

    private fun file(context: Context) = File(context.noBackupFilesDir, "pins.v1")
    fun configured(context: Context) = file(context).exists()

    @Synchronized
    fun submit(context: Context, primary: String, decoy: String?): Mode {
        val record = file(context)
        if (decoy != null) {
            check(!record.exists())
            val temp = File(context.noBackupFilesDir, "pins.tmp")
            temp.writeBytes(pins(true).enroll(primary, decoy))
            check(temp.renameTo(record))
            return Mode.Locked
        }
        val state = context.getSharedPreferences("attempts", Context.MODE_PRIVATE)
        check(System.currentTimeMillis() >= state.getLong("until", 0)) { "Cooldown" }
        val mode = pins(false).check(primary, record.readBytes())
        val count = if (mode == Mode.Locked) state.getInt("tries", 0) + 1 else 0
        val until = if (count >= 5) System.currentTimeMillis() + 30_000 else 0L
        check(state.edit().putInt("tries", count).putLong("until", until).commit())
        return mode
    }
}
