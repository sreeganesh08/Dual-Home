package dev.dualhome

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.UserManager
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Optional OEM Settings screen. Even a working activity doesn't prove guest creation is allowed.
internal fun userSettings(context: Context): Intent? = runCatching {
    val intent = Intent("android.settings.USER_SETTINGS")
    val target = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        .map { it.activityInfo }.firstOrNull {
            it.exported && it.enabled && it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                (it.permission == null || context.checkSelfPermission(it.permission) == PackageManager.PERMISSION_GRANTED)
        } ?: return null
    intent.setClassName(target.packageName, target.name)
}.getOrNull()

@Composable
internal fun RealAppsCheck(active: () -> Boolean, lock: () -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { userSettings(context) }
    val multiple = remember { runCatching { UserManager.supportsMultipleUsers() }.getOrNull() }
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = back) { Text("Back to controls") }
        Text("Real apps for lending", style = MaterialTheme.typography.headlineMedium)
        ShizukuCheck(active)
        Text(when (multiple) {
            true -> "Android reports support for multiple users. Check whether you can add a Guest or another user."
            false -> "Android reports multiple users are disabled. Keep using pinned lending unless you can switch to a separate user."
            null -> "Multiple user support unknown. Check Settings before lending."
        })
        Text("Only you should do this setup. The second PIN still opens pinned Dual Home. This check does not switch users or protect an unlocked phone.")
        if (settings != null) {
            Button(onClick = {
                if (active()) {
                    lock()
                    try { context.startActivity(settings) }
                    catch (_: RuntimeException) {
                        Toast.makeText(context, "Search Settings for Multiple users.", Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text("Open Android user settings") }
        } else {
            Text("No user settings shortcut found. Search Settings for “Multiple users”. Dual Messenger and Secure Folder are separate features.")
        }
        Text("Before handing over", style = MaterialTheme.typography.titleLarge)
        Text("1. Secure the owner account with a device PIN. Switch manually to a fresh Guest or dedicated user. Leave calls and SMS sharing off.")
        Text("2. Install apps there from the store if available. Use separate accounts and a separate WhatsApp number. Never sign in with your personal account.")
        Text("3. Check notifications, Recents, files, keyboard clipboard and Settings. Verify switching back requires your device PIN. If any check fails, keep the phone.")
        Text("Outside Dual Home, its timer and automatic DND do not apply. End the guest session and erase guest data when finished.")
    }
}
