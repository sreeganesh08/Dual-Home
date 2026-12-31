package dev.dualhome

import android.graphics.ImageDecoder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun SavedPhoto(file: File, full: Boolean, modifier: Modifier) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file, full) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                    val limit = if (full) 1600 else 320
                    val size = info.size
                    val scale = maxOf(size.width, size.height).toFloat() / limit
                    if (scale > 1f) decoder.setTargetSize(
                        (size.width / scale).toInt().coerceAtLeast(1),
                        (size.height / scale).toInt().coerceAtLeast(1))
                }
            }.getOrNull()
        }
    }
    val loaded = bitmap
    if (loaded == null) Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    else Image(loaded.asImageBitmap(), "Camera photo", modifier,
        contentScale = if (full) ContentScale.Fit else ContentScale.Crop)
}

@Composable
internal fun Gallery(roll: CameraRoll, home: () -> Unit) {
    val samples = listOf(R.drawable.lake, R.drawable.dog, R.drawable.city)
    var files by remember { mutableStateOf(emptyList<File>()) }
    LaunchedEffect(roll) { files = withContext(Dispatchers.IO) { roll.photos() } }
    var selected by remember { mutableStateOf<File?>(null) }
    var example by remember { mutableIntStateOf(-1) }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val photo = selected
    val viewing = photo != null || example >= 0
    fun back() {
        if (!viewing) home()
        selected = null
        example = -1
        failed = false
    }
    BackHandler(enabled = viewing) { back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { back() }) { Text(if (viewing) "‹  Gallery" else "‹  Home") }
            if (photo != null) TextButton(onClick = { confirm = true }) { Text("Delete") }
        }
        val large = Modifier.fillMaxWidth().weight(1f)
        if (photo != null) {
            SavedPhoto(photo, true, large)
            if (failed) Text("Could not delete this photo.")
            if (confirm) AlertDialog(onDismissRequest = { confirm = false },
                title = { Text("Delete this photo permanently?") },
                confirmButton = {
                    TextButton(onClick = {
                        confirm = false
                        if (photo.delete()) {
                            files = files - photo
                            back()
                        } else failed = true
                    }) { Text("Delete") }
                }, dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
        } else if (example >= 0) {
            if (example < samples.size) Photo(Shot(samples[example]), "Picture", large)
            else Landscape(example - samples.size, large)
        } else {
            Text("Gallery", style = MaterialTheme.typography.headlineLarge)
            if (roll.temporary) Text("Camera photos are deleted when lending ends.")
            val tile = Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp))
            LazyVerticalGrid(GridCells.Fixed(3), state = grid, horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (files.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { Text("Camera  •  ${files.size}") }
                    items(files, key = { it.name }) { file ->
                        SavedPhoto(file, false, tile.clickable { selected = file })
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Text("Pictures") }
                items(samples.size) { i -> Photo(Shot(samples[i]), "Picture", tile.clickable { example = i }) }
                item(span = { GridItemSpan(maxLineSpan) }) { Text("Wallpapers") }
                items(6) { i -> Landscape(i, tile.clickable { example = samples.size + i }) }
            }
        }
    }
}
