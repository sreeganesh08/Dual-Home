package dev.dualhome

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Observer

@Composable
internal fun Camera(roll: CameraRoll, home: () -> Unit, gallery: () -> Unit) {
    val activity = LocalActivity.current as ComponentActivity
    val permission = Manifest.permission.CAMERA
    var allowed by remember {
        mutableStateOf(activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by remember { mutableStateOf(false) }
    val prompt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        denied = !it
    }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = home, enabled = !busy) { Text("‹  Home") }
            TextButton(onClick = gallery, enabled = !busy) { Text("Gallery") }
        }
        if (!allowed) {
            Spacer(Modifier.weight(1f))
            Text("Take photos", style = MaterialTheme.typography.headlineMedium)
            if (roll.temporary || activity !is HomeActivity) {
                Text("Camera permission needed", Modifier.padding(16.dp))
                Text("The owner can enable Camera before lending from Primary PIN → Unpinned decoy → Camera → Allow camera.")
            } else {
                Text("Photos stay in the unpinned Gallery after locking.", Modifier.padding(16.dp))
                if (denied) Text("If Android stops asking, allow Camera in Settings → Apps → Dual Home → Permissions.")
                Button(onClick = { activity.requestCamera { prompt.launch(permission) } }) { Text("Allow camera") }
            }
            Spacer(Modifier.weight(1f))
            return@Column
        }

        val view = remember { PreviewView(activity).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        } }
        var front by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        var canSwitch by remember { mutableStateOf(false) }
        var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
        var capture by remember { mutableStateOf<ImageCapture?>(null) }
        var failure by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }
        var zoom by remember { mutableFloatStateOf(1f) }
        val executor = activity.mainExecutor
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().weight(1f))
        DisposableEffect(front, attempt) {
            var active = true
            var bound: ProcessCameraProvider? = null
            var observed: androidx.camera.core.Camera? = null
            val preview = Preview.Builder().build()
            val photo = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
            val observer = Observer<CameraState> { state ->
                if (active) {
                    failure = state.error != null
                    capture = if (state.type == CameraState.Type.OPEN && !failure) photo else null
                }
            }
            failure = false
            status = ""
            zoom = 1f
            val future = ProcessCameraProvider.getInstance(activity)
            future.addListener({
                if (active) try {
                    val provider = future.get()
                    val rear = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val selfie = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    canSwitch = rear && selfie
                    val selector = if (front || !rear) CameraSelector.DEFAULT_FRONT_CAMERA
                        else CameraSelector.DEFAULT_BACK_CAMERA
                    preview.setSurfaceProvider(view.surfaceProvider)
                    bound = provider
                    val device = provider.bindToLifecycle(activity, selector, preview, photo)
                    observed = device
                    camera = device
                    device.cameraInfo.cameraState.observe(activity, observer)
                } catch (_: Exception) {
                    failure = true
                }
            }, executor)
            onDispose {
                active = false
                observed?.cameraInfo?.cameraState?.removeObserver(observer)
                bound?.unbind(preview, photo)
                capture = null
                camera = null
            }
        }
        val maxZoom = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f
        if (failure) {
            Text("Camera unavailable. Check camera access or close other camera apps.")
            TextButton(onClick = { attempt++ }) { Text("Retry") }
        } else {
            Text(when {
                busy -> "Saving…"
                capture == null -> "Opening camera…"
                status.isNotEmpty() -> status
                roll.temporary -> "Photos are deleted when lending ends"
                else -> "Photos stay in Dual Home Gallery"
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (ratio in listOf(1f, 2f, 3f).filter { it <= maxZoom }) {
                FilterChip(selected = zoom == ratio, enabled = capture != null && !busy, onClick = {
                    camera?.cameraControl?.setZoomRatio(ratio)
                    zoom = ratio
                }, label = { Text("${ratio.toInt()}×") })
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(72.dp).semantics { contentDescription = "Take photo" }
                .clip(CircleShape).clickable(enabled = capture != null && !busy) {
                    val image = capture ?: return@clickable
                    if (busy) return@clickable
                    busy = true
                    val temp = runCatching { roll.pending() }.getOrNull()
                    if (temp == null) {
                        status = "Storage unavailable"
                        busy = false
                        return@clickable
                    }
                    image.targetRotation = view.display.rotation
                    val output = ImageCapture.OutputFileOptions.Builder(temp).build()
                    image.takePicture(output, executor, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                            status = if (runCatching { roll.finish(temp) }.isSuccess) {
                                if (roll.temporary) "Saved until lending ends" else "Saved to Gallery"
                            } else {
                                temp.delete()
                                "Could not save photo"
                            }
                            busy = false
                        }
                        override fun onError(exception: ImageCaptureException) {
                            temp.delete()
                            status = "Capture failed. Try again."
                            busy = false
                        }
                    })
                }.border(3.dp, Color.White, CircleShape).padding(7.dp)
                .background(if (capture == null || busy) Color.Gray else Color.White, CircleShape))
            if (canSwitch) TextButton(onClick = { front = !front }, enabled = !busy,
                modifier = Modifier.align(Alignment.CenterEnd)) { Text("Flip") }
        }
    }
}
