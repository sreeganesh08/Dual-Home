package dev.dualhome

import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal data class LendingChecks(val secure: Boolean, val filter: Int, val task: Int) {
    val quiet get() = filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
        filter == NotificationManager.INTERRUPTION_FILTER_ALARMS ||
        filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
    val ready get() = secure && quiet
    val pinned get() = task == ActivityManager.LOCK_TASK_MODE_PINNED
    val free get() = task == ActivityManager.LOCK_TASK_MODE_NONE
}

internal enum class LendingPhase { Setup, Waiting, Review, Active, Ended }

internal fun LendingPhase.checked(checks: LendingChecks, now: Long, deadline: Long): LendingPhase {
    return when (this) {
        LendingPhase.Setup -> if (checks.pinned) LendingPhase.Ended else this
        LendingPhase.Waiting -> when {
            !checks.ready || now >= deadline -> LendingPhase.Ended
            checks.pinned -> LendingPhase.Review
            else -> this
        }
        LendingPhase.Review, LendingPhase.Active ->
            if (!checks.ready || !checks.pinned || now >= deadline) LendingPhase.Ended else this
        LendingPhase.Ended -> this
    }
}

internal fun LendingChecks.canAutoRequest(secondary: Boolean, reviewed: Boolean, focused: Boolean) =
    secondary && reviewed && focused && ready && free

// Separate task with no launcher, picker, external app or primary PIN navigation.
// The Android unpin gesture remains available. Never call stopLockTask on a borrower's behalf.
class LendingActivity : ComponentActivity() {
    companion object { internal const val AUTO = "dev.dualhome.autoLend" }
    private val prefs by lazy { getSharedPreferences("lending", MODE_PRIVATE) }
    private var autoRequest = false
    private var phase by mutableStateOf(LendingPhase.Setup)
    private var deadline = 0L

    private fun readChecks(): LendingChecks = try {
        LendingChecks(getSystemService(KeyguardManager::class.java).isDeviceSecure,
            getSystemService(NotificationManager::class.java).currentInterruptionFilter,
            getSystemService(ActivityManager::class.java).lockTaskModeState)
    } catch (_: RuntimeException) { LendingChecks(false, 0, -1) }

    private fun requestPin(automatic: Boolean) {
        val live = readChecks()
        if (phase != LendingPhase.Setup || !hasWindowFocus() || !live.ready || !live.free) return
        autoRequest = automatic
        deadline = SystemClock.elapsedRealtime() + 60_000
        phase = LendingPhase.Waiting
        try { startLockTask() }
        catch (_: RuntimeException) { phase = LendingPhase.Ended }
    }

    private fun begin() {
        val now = SystemClock.elapsedRealtime()
        if (phase == LendingPhase.Review && hasWindowFocus() &&
            phase.checked(readChecks(), now, deadline) == LendingPhase.Review) {
            deadline = now + 15 * 60_000
            phase = LendingPhase.Active
            if (!autoRequest) prefs.edit().putBoolean("reviewed", true).apply()
        } else phase = LendingPhase.Ended
    }

    override fun onPause() {
        if (phase == LendingPhase.Active || phase == LendingPhase.Review) phase = LendingPhase.Ended
        super.onPause()
    }

    override fun onStop() {
        phase = LendingPhase.Ended
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState != null) phase = LendingPhase.Ended
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var checks by remember { mutableStateOf(readChecks()) }
                LaunchedEffect(Unit) {
                    val secondary = intent.getBooleanExtra(AUTO, false)
                    val reviewed = prefs.getBoolean("reviewed", false)
                    while (true) {
                        checks = readChecks()
                        phase = phase.checked(checks, SystemClock.elapsedRealtime(), deadline)
                        if (phase == LendingPhase.Setup &&
                            checks.canAutoRequest(secondary, reviewed, hasWindowFocus())) {
                            requestPin(automatic = true)
                        }
                        // The system dialog can still own focus after pinning is reported.
                        if (phase == LendingPhase.Review && autoRequest && hasWindowFocus()) begin()
                        delay(400)
                    }
                }
                fun leave() {
                    if (phase != LendingPhase.Active && readChecks().free) {
                        phase = LendingPhase.Ended
                        finishAndRemoveTask()
                    } else phase = LendingPhase.Ended
                }
                BackHandler { leave() }
                Surface(Modifier.fillMaxSize()) {
                    when (phase) {
                        LendingPhase.Active -> LendingHome { phase = LendingPhase.Ended }
                        else -> LendingPanel(phase, checks, ::leave, { requestPin(automatic = false) }, ::begin)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LendingHome(end: () -> Unit) {
    var shortcut by remember { mutableStateOf<Shortcut?>(null) }
    val background = if (shortcut == null) Brush.verticalGradient(
        listOf(Color(0xff26345b), Color(0xff605490), Color(0xff242a51)))
    else Brush.verticalGradient(List(2) { MaterialTheme.colorScheme.surface })
    Box(Modifier.fillMaxSize().background(background)) {
        Decoy(shortcut, { shortcut = it }, lending = true, lock = end)
    }
}

@Composable
internal fun LendingPanel(phase: LendingPhase, checks: LendingChecks, leave: () -> Unit,
    request: () -> Unit, begin: () -> Unit) {
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when (phase) {
            LendingPhase.Setup -> {
                Text("Before lending", style = MaterialTheme.typography.headlineMedium)
                Text("Keep the phone until you see the decoy home. After your first review, the second PIN requests pinning automatically when ready. Android still asks for confirmation.")
                Text(if (checks.secure) "Device lock set" else "Set a device PIN, pattern or password first.")
                Text(if (checks.quiet) "Do Not Disturb is on" else "Turn on Do Not Disturb in Quick Settings.")
                Text("In Do Not Disturb, hide notifications and check calls, people, apps and alarm exceptions. Lock Secure Folder separately.")
                Text("In Samsung Settings, search for Pin app. Enable it and require the screen lock before unpinning. Test this once yourself. Dual Home cannot verify that setting.")
                var confirmed by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirmed, { confirmed = it })
                    Text("I checked notification exceptions and verified that unpinning requires my device lock.")
                }
                if (!checks.free) Text("Android task state unavailable or already restricted.")
                Button(onClick = request, enabled = confirmed && checks.ready && checks.free) {
                    Text("Request screen pinning")
                }
            }
            LendingPhase.Waiting -> {
                Text("Waiting for Android", style = MaterialTheme.typography.headlineSmall)
                Text("Accept the system pinning prompt. If no prompt appears or you declined, cancel and check Pin app in Settings. Keep the phone.")
            }
            LendingPhase.Review -> {
                Text("Android confirmed pinning", style = MaterialTheme.typography.headlineSmall)
                Text("Try Recents, Home and swiping down now. If you can open another app, see private alerts or reach Settings, keep the phone.")
                Text("Calls and system alerts may still appear. The camera, saved photos and personal wallpaper are excluded. The session ends after 15 minutes or on interruption.")
                Button(onClick = begin) { Text("Start lending for 15 minutes") }
            }
            LendingPhase.Ended -> {
                Text("Session closed", style = MaterialTheme.typography.headlineMedium)
                Text("Return the phone to its owner. Android controls unpinning. Do Not Disturb stays under your control.")
            }
            LendingPhase.Active -> Unit
        }
        if (checks.pinned) Text("To unpin, swipe up and hold, or hold Back and Recents together with button navigation. Follow Samsung’s instructions.")
        if (checks.free || phase == LendingPhase.Waiting) {
            TextButton(onClick = leave) { Text(if (phase == LendingPhase.Ended) "Close" else "Cancel") }
        }
    }
}
