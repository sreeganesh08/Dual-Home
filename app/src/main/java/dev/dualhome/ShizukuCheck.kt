package dev.dualhome

import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import android.os.PersistableBundle
import android.widget.Toast
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.UserManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val REQUEST = 310
private const val MANAGER = "moe.shizuku.privileged.api"

internal data class Probe(val status: String, val requestable: Boolean = false, val authorized: Boolean = false)

internal fun shellProbe(version: Int, uid: Int, authorized: Boolean, denied: Boolean,
                        permission: (String) -> Int): Probe {
    if (version < 11) return Probe("Update Shizuku and restart its service.")
    if (uid != 2000) return Probe(if (uid == 0) "Root service detected. Restart Shizuku via wireless debugging for a non-root check."
        else "Unknown service identity. Start Shizuku via wireless debugging.")
    val service = "Shizuku API $version • ADB shell"
    if (!authorized) return if (denied)
        Probe("$service\nAccess denied. Review Dual Home in Shizuku’s Authorized applications.")
    else Probe("$service\nDual Home needs permission for the shell checks.", true)

    val results = listOf("CREATE_USERS", "MANAGE_USERS", "INTERACT_ACROSS_USERS_FULL").map {
        runCatching { permission("android.permission.$it") == PERMISSION_GRANTED }.getOrNull()
    }
    val summary = when {
        null in results -> "Incomplete check. Verify Shizuku access and refresh."
        results[0] == false && results[1] == false -> "Shell lacks both user creation permissions."
        results[1] == false && results[2] == false -> "No user management or full cross-user permission detected."
        else -> "Potential permissions available. Creation and switching remain unverified."
    }
    return Probe(buildString {
        appendLine("$service • Authorized")
        listOf("Create users", "Manage users", "Full cross-user access").forEachIndexed { index, label ->
            appendLine("$label — " + when (results[index]) {
                true -> "granted"
                false -> "denied"
                null -> "unknown"
            })
        }
        append(summary)
    }, authorized = true)
}

private fun checkService(context: Context): Probe = try {
    when {
        !Shizuku.pingBinder() -> {
            val installed = runCatching { context.packageManager.getApplicationInfo(MANAGER, 0) }.isSuccess
            Probe(if (installed) "Service unavailable. Start Shizuku via wireless debugging, then refresh."
                else "Shizuku not detected. Install Shizuku and start it via wireless debugging.")
        }
        Shizuku.isPreV11() -> Probe("Update Shizuku and restart its service.")
        else -> {
            val authorized = Shizuku.checkSelfPermission() == PERMISSION_GRANTED
            shellProbe(Shizuku.getVersion(), Shizuku.getUid(), authorized,
                !authorized && Shizuku.shouldShowRequestPermissionRationale(), Shizuku::checkRemotePermission)
        }
    }
} catch (_: Exception) {
    Probe("Could not read Shizuku status. Restart its service and refresh.")
}

@Composable
internal fun ShizukuCheck(active: () -> Boolean) {
    val context = LocalContext.current.applicationContext
    var revision by remember { mutableIntStateOf(0) }
    var probe by remember { mutableStateOf<Probe?>(null) }
    var policy by remember { mutableStateOf("") }
    DisposableEffect(Unit) {
        val connected = Shizuku.OnBinderReceivedListener { revision++ }
        val disconnected = Shizuku.OnBinderDeadListener { revision++ }
        val result = Shizuku.OnRequestPermissionResultListener { code, _ -> if (code == REQUEST) revision++ }
        Shizuku.addBinderReceivedListener(connected)
        Shizuku.addBinderDeadListener(disconnected)
        Shizuku.addRequestPermissionResultListener(result)
        onDispose {
            Shizuku.removeBinderReceivedListener(connected)
            Shizuku.removeBinderDeadListener(disconnected)
            Shizuku.removeRequestPermissionResultListener(result)
        }
    }
    LaunchedEffect(revision) {
        probe = null
        policy = ""
        val (report, restrictions) = withContext(Dispatchers.IO) {
            fun restriction(key: String) = when (runCatching {
                context.getSystemService(UserManager::class.java)?.hasUserRestriction(key)
            }.getOrNull()) {
                true -> "blocked"
                false -> "no restriction reported"
                null -> "unknown"
            }
            val service = checkService(context)
            val extended = if (service.authorized) capabilities(readUserChecks(context))
                else "Extended checks require an authorized Shizuku ADB service."
            val support = runCatching { UserManager.supportsMultipleUsers() }.getOrNull()
            val settings = if (userSettings(context) != null) "available" else "not found"
            val switcher = runCatching {
                android.provider.Settings.Global.getInt(context.contentResolver, "user_switcher_enabled")
            }.getOrNull()
            service to ("Android multi-user support — " + when (support) {
                true -> "enabled"
                false -> "disabled"
                null -> "unknown"
            } + "\nUser settings shortcut — $settings\nUser switcher setting enabled — " +
                flagText(switcher) + "\n" + extended + "\n\nCurrent user policy\nAdd user — " + restriction(UserManager.DISALLOW_ADD_USER) +
                "\nSwitch user — " + restriction(UserManager.DISALLOW_USER_SWITCH))
        }
        policy = restrictions
        probe = report
    }
    Text("Shizuku compatibility", style = MaterialTheme.typography.titleLarge)
    val current = probe
    if (current != null && policy.isNotEmpty()) {
        Button(onClick = {
            if (active() && current == probe && policy.isNotEmpty()) {
                val copied = runCatching {
                    val clip = ClipData.newPlainText("Dual Home diagnostics",
                        "Dual Home 3.2 • Android API ${android.os.Build.VERSION.SDK_INT}\n${current.status}\n$policy")
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                    requireNotNull(context.getSystemService(ClipboardManager::class.java)).setPrimaryClip(clip)
                }.isSuccess
                Toast.makeText(context, if (copied) "Results copied" else "Clipboard unavailable",
                    Toast.LENGTH_SHORT).show()
            }
        }) { Text("Copy diagnostic results") }
    }
    Text(current?.status ?: "Checking service…")
    if (probe?.requestable == true) {
        Text("Shizuku grants broad shell access. This check only reads permissions and user configuration. You may need to re-enter your primary PIN after the prompt.")
        Button(onClick = {
            if (active()) {
                try {
                    if (Shizuku.pingBinder() && Shizuku.getUid() == 2000) Shizuku.requestPermission(REQUEST)
                    else revision++
                } catch (_: Exception) {
                    probe = Probe("Permission request failed. Check Shizuku and refresh.")
                }
            }
        }) { Text("Request Shizuku access") }
    }
    if (policy.isNotEmpty()) Text(policy)
    OutlinedButton(onClick = { revision++ }, enabled = probe != null) { Text("Refresh checks") }
    Text("No users are created or switched. Revoke access in Shizuku after testing. A permission grant alone cannot confirm Samsung supports a second user.")
    HorizontalDivider()
}
