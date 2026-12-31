package dev.dualhome

import android.app.AlarmManager
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.*
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.service.notification.Condition
import androidx.annotation.RequiresApi

internal fun LendingChecks.shouldStartDnd(secondary: Boolean, granted: Boolean) =
    secondary && granted && secure && free && filter == NotificationManager.INTERRUPTION_FILTER_ALL

// Own one automatic rule. Never set the global interruption filter or edit another rule.
internal class LendingDnd(context: Context, private val sendState: ((String, Condition) -> Unit)? = null) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("lending", Context.MODE_PRIVATE)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val condition = Uri.parse("condition://dev.dualhome/lending")
    private val pending get() = prefs.getString("pendingDnd", null)
    val granted get() = Build.VERSION.SDK_INT >= 29 && try {
        notifications.isNotificationPolicyAccessGranted
    } catch (_: RuntimeException) { false }

    private fun cleanupIntent() = PendingIntent.getBroadcast(app, 0,
        Intent(app, DndCleanup::class.java), PendingIntent.FLAG_IMMUTABLE)

    @RequiresApi(29)
    private fun signal(id: String, state: Int) {
        val update = Condition(condition, "Dual Home lending", state)
        if (sendState != null) sendState.invoke(id, update)
        else notifications.setAutomaticZenRuleState(id, update)
    }

    fun start(secondary: Boolean, checks: LendingChecks): Boolean {
        if (Build.VERSION.SDK_INT < 29 || !checks.shouldStartDnd(secondary, granted) || pending != null) return false
        return try {
            val id = prefs.getString("ruleId", null)?.also { existing ->
                val rule = notifications.getAutomaticZenRule(existing)
                // Respect rules the owner disabled or removed in Settings.
                if (rule == null || !rule.isEnabled || rule.conditionId != condition) return false
            } ?: notifications.addAutomaticZenRule(AutomaticZenRule(
                "Dual Home lending", null, ComponentName(app, HomeActivity::class.java), condition,
                null, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true))
            if (id.isNullOrBlank()) return false
            // Save recovery state before enabling. The alarm is a best-effort process-death fallback.
            if (!prefs.edit().putString("ruleId", id).putString("pendingDnd", id).commit()) return false
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 20 * 60_000L, cleanupIntent())
            signal(id, Condition.STATE_TRUE)
            true
        } catch (_: RuntimeException) {
            release()
            false
        }
    }

    fun release(): Boolean {
        val id = pending ?: return true
        if (Build.VERSION.SDK_INT < 29 || !granted) return false
        return try {
            if (notifications.getAutomaticZenRule(id)?.conditionId == condition) {
                signal(id, Condition.STATE_FALSE)
            }
            alarms.cancel(cleanupIntent())
            prefs.edit().remove("pendingDnd").commit()
        } catch (_: RuntimeException) { false }
    }
}

class DndCleanup : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LendingDnd(context).release()
    }
}
