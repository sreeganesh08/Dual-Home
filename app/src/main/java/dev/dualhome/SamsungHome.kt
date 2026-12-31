package dev.dualhome

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.os.PowerManager

internal const val ONE_UI = "com.sec.android.app.launcher"

internal fun samsungHomeIntent(candidates: List<ActivityInfo>): Intent? {
    val home = candidates.firstOrNull {
        it.packageName == ONE_UI && it.enabled && it.exported && it.applicationInfo?.enabled == true &&
            it.applicationInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    } ?: return null
    return Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .setComponent(ComponentName(ONE_UI, home.name))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
}

internal fun Context.openSamsungHome(): Boolean = try {
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(ONE_UI)
    val target = samsungHomeIntent(packageManager.queryIntentActivities(query, 0).mapNotNull { it.activityInfo })
    if (target == null || !getSystemService(PowerManager::class.java).isInteractive ||
        getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
        getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
        false
    } else {
        startActivity(target)
        true
    }
} catch (_: RuntimeException) { false }

// A Home press may repeat the explicit launch, never unlock the controls drawer.
// Consume before dispatch and stop on quick bounces from another launcher.
internal class HomeForwarding {
    private var launchedAt: Long? = null
    fun started(now: Long) { launchedAt = now }
    fun clear() { launchedAt = null }
    fun consume(intent: Intent, now: Long): Boolean {
        val last = launchedAt ?: return false
        clear()
        return now - last >= 1000L && intent.action == Intent.ACTION_MAIN &&
            intent.hasCategory(Intent.CATEGORY_HOME) && !intent.hasCategory(Intent.CATEGORY_LAUNCHER)
    }
}
