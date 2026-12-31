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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

internal fun LendingChecks.pinBlocker(): String? = when {
    task < 0 -> "Couldn’t read Android’s pinning status. Close this screen and try again."
    !free -> "Another task is already restricted. End that session first."
    !secure -> "Set a device PIN, pattern or password in Android Settings first."
    filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> "Android hasn’t reported Do Not Disturb status. Check Quick Settings."
    !quiet -> "Turn on Do Not Disturb in Quick Settings. You can also grant automatic DND access in the primary drawer."
    else -> null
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
    private val dnd by lazy { LendingDnd(this) }
    private var dndStarted = false
    private var releasedRule by mutableStateOf(false)
    private var dndWarning by mutableStateOf(false)
    private var setupLimit = 0L
    private var autoRequest = false
    private var notice by mutableStateOf<String?>(null)
    private var phase by mutableStateOf(LendingPhase.Setup)
    private var deadline = 0L

    private fun readChecks(): LendingChecks = try {
        LendingChecks(getSystemService(KeyguardManager::class.java).isDeviceSecure,
            getSystemService(NotificationManager::class.java).currentInterruptionFilter,
            getSystemService(ActivityManager::class.java).lockTaskModeState)
    } catch (_: RuntimeException) { LendingChecks(false, 0, -1) }

    private fun requestPin(automatic: Boolean) {
        val live = readChecks()
        if (phase != LendingPhase.Setup) return
        notice = live.pinBlocker() ?: if (!hasWindowFocus()) {
            "Close any panels or overlays and tap Request screen pinning again."
        } else null
        if (notice != null) return
        autoRequest = automatic
        deadline = SystemClock.elapsedRealtime() + 60_000
        phase = LendingPhase.Waiting
        try { startLockTask() }
        catch (error: RuntimeException) {
            notice = "Android rejected screen pinning (${error.javaClass.simpleName}). Keep the phone and check device restrictions."
            endSession()
        }
    }

    private fun begin() {
        val now = SystemClock.elapsedRealtime()
        if (phase == LendingPhase.Review && hasWindowFocus() &&
            phase.checked(readChecks(), now, deadline) == LendingPhase.Review) {
            deadline = now + 15 * 60_000
            phase = LendingPhase.Active
            if (!autoRequest) prefs.edit().putBoolean("reviewed", true).apply()
        } else endSession()
    }

    private fun endSession() {
        phase = LendingPhase.Ended
        if (dndStarted) {
            dndWarning = !dnd.release()
            dndStarted = dndWarning
            releasedRule = !dndWarning
        }
    }

    override fun onPause() {
        if (phase == LendingPhase.Active || phase == LendingPhase.Review) endSession()
        super.onPause()
    }

    override fun onStop() {
        endSession()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val secondary = intent.getBooleanExtra(AUTO, false)
        dndWarning = !dnd.release()
        if (savedInstanceState != null) endSession()
        else if (secondary && !dndWarning) {
            dndStarted = dnd.start(secondary, readChecks())
            setupLimit = SystemClock.elapsedRealtime() + 3 * 60_000L
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var checks by remember { mutableStateOf(readChecks()) }
                LaunchedEffect(Unit) {
                    val reviewed = prefs.getBoolean("reviewed", false)
                    while (true) {
                        checks = readChecks()
                        val now = SystemClock.elapsedRealtime()
                        val next = phase.checked(checks, now, deadline)
                        if (phase != LendingPhase.Ended && (next == LendingPhase.Ended ||
                                (dndStarted && phase == LendingPhase.Setup && now >= setupLimit))) {
                            notice = when {
                                !checks.secure || !checks.quiet -> "The device lock or Do Not Disturb check failed."
                                phase == LendingPhase.Waiting -> "Pinning was never confirmed. Android may have declined the request or shown no prompt."
                                phase == LendingPhase.Setup || now >= deadline -> "Time expired."
                                else -> "Screen pinning ended."
                            }
                            endSession()
                        } else phase = next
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
                        endSession()
                        finishAndRemoveTask()
                    } else endSession()
                }
                BackHandler { leave() }
                Surface(Modifier.fillMaxSize()) {
                    when (phase) {
                        LendingPhase.Active -> LendingHome { endSession() }
                        else -> LendingPanel(phase, checks, ::leave, { requestPin(automatic = false) }, ::begin, dndWarning, notice, releasedRule)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LendingHome(end: () -> Unit) {
    val context = LocalContext.current
    val roll = remember { CameraRoll.lending(context.cacheDir) }
    DisposableEffect(roll) { onDispose { roll.endLending() } }
    var shortcut by remember { mutableStateOf<Shortcut?>(null) }
    val background = if (shortcut == null) Brush.verticalGradient(
        listOf(Color(0xff26345b), Color(0xff605490), Color(0xff242a51)))
    else Brush.verticalGradient(List(2) { MaterialTheme.colorScheme.surface })
    Box(Modifier.fillMaxSize().background(background)) {
        Decoy(shortcut, { shortcut = it }, sessionRoll = roll, lock = end)
    }
}

@Composable
internal fun LendingPanel(phase: LendingPhase, checks: LendingChecks, leave: () -> Unit,
    request: () -> Unit, begin: () -> Unit, dndWarning: Boolean = false, notice: String? = null, releasedRule: Boolean = false) {
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (dndWarning) Text("Check Do Not Disturb manually. Android could not confirm cleanup of the lending rule.")
        when (phase) {
            LendingPhase.Setup -> {
                Text("Before lending", style = MaterialTheme.typography.headlineMedium)
                Text("Keep the phone with you. You can test pinning here even if Settings has no Pin app switch.")
                Text(if (checks.secure) "✓ Device lock set" else "Device lock required")
                Text(if (checks.quiet) "✓ Do Not Disturb is on" else "Do Not Disturb required")
                val blocker = checks.pinBlocker()
                (blocker ?: notice)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = request, enabled = blocker == null) {
                    Text("Request screen pinning")
                }
                Text("Android should show a confirmation prompt. If this is your first test, try unpinning before you lend the phone.")
            }
            LendingPhase.Waiting -> {
                Text("Waiting for Android", style = MaterialTheme.typography.headlineSmall)
                Text("Accept Android’s pinning prompt. If no prompt appears, tap Cancel. Look under Settings → Security and privacy → More security settings for pinning options. Some devices or policies may restrict pinning. Keep the phone.")
            }
            LendingPhase.Review -> {
                Text("Android confirmed pinning", style = MaterialTheme.typography.headlineSmall)
                Text("Try Recents, Home and swiping down now. If you can open another app, see private alerts or reach Settings, keep the phone.")
                Text("Calls and system alerts may still appear. Camera photos are temporary. Earlier photos and personal wallpaper are excluded. The session ends after 15 minutes or on interruption.")
                Text("First test? Unpin now using the gesture below. If your device requires authentication, return here for a new session. If it doesn’t, keep your phone.")
                Text("Check Do Not Disturb exceptions and lock Secure Folder separately.")
                var verified by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().toggleable(verified, role = Role.Checkbox, onValueChange = { verified = it }),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(verified, null)
                    Text("I tested unpinning and it required my device lock. I checked notification exceptions.", Modifier.padding(12.dp))
                }
                Button(onClick = begin, enabled = verified && checks.ready && checks.pinned) {
                    Text("Start lending for 15 minutes")
                }
            }
            LendingPhase.Ended -> {
                Text("Session closed", style = MaterialTheme.typography.headlineMedium)
                notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text("Return the phone to its owner. Android controls unpinning.")
                if (!dndWarning) Text(when {
                    checks.filter == NotificationManager.INTERRUPTION_FILTER_ALL -> "Do Not Disturb is off."
                    !checks.quiet -> "Check Do Not Disturb after unpinning."
                    releasedRule -> "Dual Home requested DND off. If it stays on, check other modes and schedules."
                    else -> "Do Not Disturb is still on. Dual Home left your existing settings unchanged."
                })
            }
            LendingPhase.Active -> Unit
        }
        if (checks.pinned) Text("To unpin, swipe up and hold, or hold Back and Recents together with button navigation. Follow Samsung’s instructions.")
        if (checks.free || phase == LendingPhase.Waiting) {
            TextButton(onClick = leave) { Text(if (phase == LendingPhase.Ended) "Close" else "Cancel") }
        }
    }
}
