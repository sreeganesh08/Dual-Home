package dev.dualhome

import android.content.*
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*

class HomeActivity : ComponentActivity() {
    private var epoch by mutableIntStateOf(0)

    private val forwarding = HomeForwarding()
    private var forwardOnResume = false
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            forwarding.clear()
            forwardOnResume = false
            epoch++
        }
    }

    private fun launchHome(): Boolean {
        forwarding.clear()
        if (!openSamsungHome()) return false
        forwarding.started(SystemClock.elapsedRealtime())
        epoch++
        return true
    }

    // Picker pauses lock the launcher as usual. Only a new primary session can review the result.
    private var pendingImage by mutableStateOf<Uri?>(null)
    private var desktopFile by mutableStateOf<Uri?>(null)
    private val desktopPicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) {
        desktopFile = it
        pendingImage = null
    }
    private val picker = registerForActivityResult(PickVisualMedia()) { uri -> pendingImage = uri }

    private var cameraPrompt = false

    internal fun requestCamera(launch: () -> Unit) {
        cameraPrompt = true
        try {
            launch()
        } catch (error: RuntimeException) {
            cameraPrompt = false
            throw error
        }
    }

    override fun onResume() {
        super.onResume()
        if (!LendingDnd(this).release()) {
            Toast.makeText(this, "Check Do Not Disturb. The lending rule may still be active.", Toast.LENGTH_LONG).show()
        }
        cameraPrompt = false
        if (forwardOnResume) {
            forwardOnResume = false
            launchHome()
        } else forwarding.clear()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun onStop() {
        // Leaving the app during a permission dialog must still lock the launcher.
        if (cameraPrompt) epoch++
        super.onStop()
    }

    override fun onPause() {
        if (!cameraPrompt) epoch++
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        forwardOnResume = forwarding.consume(intent, SystemClock.elapsedRealtime())
        epoch++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // Android composites the wallpaper behind transparent pixels in this window.
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 34) {
            window.attributes = window.attributes.apply { setWallpaperTouchEventsEnabled(false) }
        }
        enableEdgeToEdge()
        setContent {
            Launcher { unlock -> PinPad(unlock) }
        }
    }

    private fun lend(automatic: Boolean) {
        forwarding.clear()
        forwardOnResume = false
        // Consume the unlock before launching another task, even when launch fails.
        pendingImage = null
        desktopFile = null
        epoch++
        try {
            startActivity(Intent(this, LendingActivity::class.java)
                .putExtra(LendingActivity.AUTO, automatic)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } catch (_: RuntimeException) {
            Toast.makeText(this, "Lending unavailable. Keep your phone.", Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    internal fun Launcher(keypad: @Composable ((Mode) -> Unit) -> Unit) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            val session = epoch
            key(session) {
                var mode by remember { mutableStateOf(Mode.Locked) }
                var shortcut by remember { mutableStateOf<Shortcut?>(null) }
                val showWallpaper = usesHomeWallpaper(mode, shortcut)
                // Keep the effect in the same composition slot across shortcut transitions.
                // Conditionally removing it made Compose reuse the Window as Surface content.
                DisposableEffect(window, showWallpaper) {
                    if (showWallpaper) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    onDispose {
                        if (showWallpaper) window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = if (showWallpaper) Color.Transparent else MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    BackHandler(enabled = mode != Mode.Locked) { epoch++ }
                    when (mode) {
                        Mode.Locked -> {
                            var controls by remember { mutableStateOf(false) }
                            Column(Modifier.fillMaxSize().safeDrawingPadding(),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                FilterChip(selected = controls, onClick = { controls = !controls },
                                    label = { Text(if (controls) "Dual Home controls ✓" else "Dual Home controls") })
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    keypad { result ->
                                        if (session == epoch) {
                                            when (result) {
                                                Mode.Decoy -> lend(automatic = true)
                                                Mode.Primary -> {
                                                    if (controls || pendingImage != null || desktopFile != null ||
                                                        !launchHome()) mode = Mode.Primary
                                                }
                                                Mode.Locked -> Unit
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Mode.Primary -> {
                            Drawer(pendingImage, desktopFile, { desktopPicker.launch(arrayOf("*/*")) },
                                { pendingImage = null; desktopFile = null }, {
                                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                            }, { session == epoch && mode == Mode.Primary },
                                { lend(automatic = false) }, { mode = Mode.Decoy }) { epoch++ }
                        }
                        Mode.Decoy -> WithInstalledIcons { Decoy(shortcut, { shortcut = it }) { epoch++ } }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPad(unlock: (Mode) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val steps = listOf("Create primary PIN", "Confirm primary PIN", "Create second PIN",
        "Confirm second PIN", "Enter launcher PIN")
    var step by remember { mutableIntStateOf(if (Gate.configured(context)) 4 else 0) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        val entered = digits
        digits = ""
        status = ""
        when (step) {
            0 -> { first = entered; step++ }
            1 -> if (entered == first) step++ else { step = 0; status = "PINs differ. Try again." }
            2 -> if (entered == first) status = "Choose a different PIN"
                 else { second = entered; step++ }
            else -> {
                val setup = step == 3
                if (setup && second != entered) {
                    step = 2
                    status = "PINs differ. Try again."
                    return
                }
                busy = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            if (setup) Gate.submit(context, first, second)
                            else Gate.submit(context, entered, null)
                        }
                        if (setup) {
                            first = ""; second = ""; step = 4
                            status = "PINs saved"
                        } else if (result == Mode.Locked) status = "Incorrect PIN"
                        else unlock(result)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        status = if (e.message == "Cooldown") "Try again in 30 seconds"
                            else "Storage unavailable. Reopen the launcher."
                    } finally { busy = false }
                }
            }
        }
    }
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(steps[step], style = MaterialTheme.typography.headlineSmall)
        Text(if (step < 4) "Use six digits. Avoid your device PIN." else "Dual Home")
        Text("● ".repeat(digits.length) + "○ ".repeat(6 - digits.length),
            Modifier.padding(24.dp), style = MaterialTheme.typography.titleLarge)
        Text(if (busy) "Checking…" else status)
        for (row in listOf("123", "456", "789", "‹0✓")) {
            Row {
                for (c in row) {
                    FilledTonalButton(
                        enabled = !busy && (c != '✓' || digits.length == 6),
                        modifier = Modifier.padding(6.dp).size(68.dp),
                        contentPadding = PaddingValues(0.dp),
                        onClick = {
                            when (c) {
                                '‹' -> digits = digits.dropLast(1)
                                '✓' -> if (digits.length == 6 && !busy) submit()
                                else -> if (digits.length < 6) digits += c
                            }
                        }
                    ) { Text(c.toString(), style = MaterialTheme.typography.headlineSmall) }
                }
            }
        }
    }
}

@Composable
private fun Drawer(image: Uri?, desktop: Uri?, pickDesktop: () -> Unit, consume: () -> Unit, pick: () -> Unit, active: () -> Boolean, lend: () -> Unit, preview: () -> Unit, lock: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    if (desktop != null) {
        BackHandler { consume(); editing = false }
        WithInstalledIcons { DesktopReview(LocalContext.current, desktop) { consume(); editing = false } }
        return
    }
    LaunchedEffect(image) { if (image != null) editing = true }
    if (editing || image != null) {
        BackHandler { consume(); editing = false }
        LayoutEditor(image, consume, pick, pickDesktop) { consume(); editing = false }
        return
    }
    var checking by remember { mutableStateOf(false) }
    if (checking) {
        BackHandler { checking = false }
        RealAppsCheck(active, lock) { checking = false }
        return
    }
    var updating by remember { mutableStateOf(false) }
    if (updating) {
        BackHandler { updating = false }
        Updates(active) { updating = false }
        return
    }
    val context = LocalContext.current
    val pm = context.packageManager
    val intent = remember { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER) }
    val apps by produceState<List<Pair<String, ComponentName>>?>(null) {
        value = withContext(Dispatchers.IO) {
            pm.queryIntentActivities(intent, 0).filter { it.activityInfo.packageName != context.packageName }
                .map { it.loadLabel(pm).toString() to ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
                .sortedBy { it.first.lowercase() }
        }
    }
    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("All apps", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = { editing = true }) { Text("Layout") }
            TextButton(onClick = { updating = true }) { Text("Updates") }
            TextButton(onClick = lock) { Text("Lock") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(modifier = Modifier.weight(1f), onClick = { if (active()) lend() }) {
                Text("Lend phone")
            }
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { if (active()) preview() }) {
                Text("Unpinned decoy")
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val granted = remember { LendingDnd(context).granted }
            TextButton(onClick = {
                if (active()) {
                    lock()
                    try {
                        context.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    } catch (_: RuntimeException) {
                        Toast.makeText(context, "Search Settings for Do Not Disturb permission.", Toast.LENGTH_LONG).show()
                    }
                }
            }) {
                Text(if (granted) "Manage automatic DND access" else "Allow automatic DND for second PIN")
            }
        }
        TextButton(onClick = { if (active()) checking = true }) { Text("Check real app support") }
        if (apps == null) LinearProgressIndicator()
        LazyVerticalGrid(GridCells.Adaptive(84.dp)) {
            items(apps.orEmpty()) { (name, component) ->
                Column(Modifier.clickable {
                    try { context.startActivity(Intent.makeMainActivity(component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) }
                    catch (_: RuntimeException) { Toast.makeText(context, "App unavailable", Toast.LENGTH_SHORT).show() }
                }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val icon = remember(component) { runCatching {
                        pm.getActivityIcon(component).toBitmap(144, 144).asImageBitmap()
                    }.getOrNull() }
                    if (icon != null) Image(icon, null, Modifier.size(50.dp))
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
