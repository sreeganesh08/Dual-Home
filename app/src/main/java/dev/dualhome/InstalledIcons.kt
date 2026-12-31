package dev.dualhome

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalInstalledIcons = compositionLocalOf<Map<Shortcut, ImageBitmap>> { emptyMap() }

internal fun Shortcut.iconPackages(preferred: String? = null): List<String> {
    val candidates = when (this) {
        Shortcut.Phone -> listOf("com.samsung.android.dialer", "com.google.android.dialer", "com.android.dialer")
        Shortcut.Messages -> listOf("com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms")
        Shortcut.Chrome -> listOf("com.android.chrome")
        Shortcut.Camera -> listOf("com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera2")
        Shortcut.Feed -> listOf("com.instagram.android")
        Shortcut.Chats -> listOf("com.whatsapp")
        Shortcut.Gallery -> listOf("com.sec.android.gallery3d", "com.android.gallery3d")
        Shortcut.Weather -> listOf("com.sec.android.daemonapp", "com.google.android.apps.weather")
    }
    return candidates.sortedByDescending { it == preferred }
}

// Resolve launcher aliases before the application icon. Never retain or start the resolved intent.
internal fun installedIcon(context: Context, pkg: String): ImageBitmap? {
    val pm = context.packageManager
    val activityIcon = try {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        pm.queryIntentActivities(query, 0).firstOrNull { it.activityInfo.packageName == pkg }
            ?.loadIcon(pm)
    } catch (_: RuntimeException) { null }
    return try {
        (activityIcon ?: pm.getApplicationIcon(pkg)).toBitmap(192, 192).asImageBitmap()
    } catch (_: Exception) { null }
}

@Composable
internal fun WithInstalledIcons(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val icons by produceState<Map<Shortcut, ImageBitmap>>(emptyMap(), context) {
        if (context.layoutPrefs().getBoolean("installedIcons", true)) {
            value = withContext(Dispatchers.IO) {
                val dialer = try { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }
                    catch (_: RuntimeException) { null }
                val sms = try { Telephony.Sms.getDefaultSmsPackage(context) }
                    catch (_: RuntimeException) { null }
                buildMap {
                    for (item in Shortcut.entries) {
                        val preferred = when (item) {
                            Shortcut.Phone -> dialer
                            Shortcut.Messages -> sms
                            else -> null
                        }
                        item.iconPackages(preferred).firstNotNullOfOrNull { installedIcon(context, it) }
                            ?.let { put(item, it) }
                    }
                }
            }
        }
    }
    CompositionLocalProvider(LocalInstalledIcons provides icons, content = content)
}
