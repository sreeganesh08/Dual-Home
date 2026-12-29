package dev.dualhome

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException

private const val SIGNATURES = PackageManager.GET_SIGNING_CERTIFICATES

private fun PackageInfo.identity() = Identity(packageName, versionName.orEmpty(), longVersionCode,
    signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty())

private suspend fun fetchApk(
    context: Context, installed: Identity, release: Release, progress: (Long) -> Unit
): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    // Old verified packages are disposable after an upgrade.
    dir.listFiles()?.filter { it.name.matches(Regex("[a-f0-9]{64}[.]apk")) }?.forEach { it.delete() }
    val temp = File.createTempFile("download-", ".apk", dir)
    val job = coroutineContext.job
    try {
        temp.outputStream().use { stream ->
            release.download(stream) {
                job.ensureActive()
                progress(it)
            }
        }
        job.ensureActive()
        val archive = context.packageManager.getPackageArchiveInfo(temp.absolutePath, SIGNATURES)
        require(archive != null && release.accepts(installed, archive.identity()))
        job.ensureActive()
        val target = File(dir, "${release.hash}.apk")
        if (!temp.renameTo(target)) throw IOException("Unable to store APK")
        target
    } finally {
        temp.delete()
    }
}

// Composed only from the primary drawer. Leaving this screen cancels its work.
@Composable
internal fun Updates(active: () -> Boolean, back: () -> Unit) {
    val activity = LocalActivity.current as HomeActivity
    val context = activity.applicationContext
    val pm = context.packageManager
    val installed = remember { pm.getPackageInfo(context.packageName, SIGNATURES).identity() }
    val scope = rememberCoroutineScope()
    var checks by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(true) }
    var release by remember { mutableStateOf<Release?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var received by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    fun foreground() = active() && activity.lifecycle.currentState == Lifecycle.State.RESUMED
    LaunchedEffect(checks) {
        checking = true
        error = null
        release = null
        try {
            release = withContext(Dispatchers.IO) { Release.latest() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Could not check GitHub. Check your connection and try again."
        } finally {
            checking = false
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = back) { Text("‹  All apps") }
        Text("Dual Home updates", style = MaterialTheme.typography.headlineMedium)
        Text("Installed  ${installed.version}")
        val latest = release
        if (checking) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Checking GitHub…")
        } else if (latest != null) {
            val newer = latest.code > installed.code
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (newer) "Version ${latest.version} available" else "You're up to date",
                        style = MaterialTheme.typography.titleLarge)
                    Text("Latest on GitHub  ${latest.version}  •  ${latest.bytes / 1_000_000} MB")
                    Text(latest.notes)
                }
            }
            if (newer && downloading) {
                LinearProgressIndicator(progress = { received.toFloat() / latest.bytes }, modifier = Modifier.fillMaxWidth())
                Text(if (received == latest.bytes) "Verifying update…" else "Downloading  ${received * 100 / latest.bytes}%")
            } else if (newer && !pm.canRequestPackageInstalls()) {
                Text("Android requires permission to install from Dual Home. After returning, enter your primary PIN and reopen Updates.")
                Button(onClick = {
                    if (foreground()) try {
                        activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")))
                    } catch (_: RuntimeException) {
                        error = "Install access is unavailable. Your device policy may restrict app installation."
                    }
                }) { Text("Open Android settings") }
            } else if (newer) {
                Text("Android will ask you to confirm installation. Stay on this screen until the download finishes.")
                Button(onClick = {
                    if (!foreground() || downloading) return@Button
                    downloading = true
                    received = 0L
                    error = null
                    scope.launch {
                        try {
                            val apk = fetchApk(context, installed, latest) { received = it }
                            ensureActive()
                            if (!foreground()) return@launch
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
                            activity.startActivity(Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: IllegalArgumentException) {
                            error = "Update verification failed. Installation blocked."
                        } catch (_: IOException) {
                            error = "Download failed. Check your connection and storage, then retry."
                        } catch (_: Exception) {
                            error = "Could not open the installer. Android or Samsung Auto Blocker may restrict installation."
                        } finally {
                            downloading = false
                        }
                    }
                }) { Text("Download & install") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!checking && !downloading) OutlinedButton(onClick = { checks++ }) { Text("Check again") }
        Text("Checks run only while Updates is open. Future builds may be prereleases.",
            style = MaterialTheme.typography.bodySmall)
    }
}
