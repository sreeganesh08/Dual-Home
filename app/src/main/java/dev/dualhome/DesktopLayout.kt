package dev.dualhome

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import kotlin.math.abs

internal data class Place(val apps: List<Shortcut>, val x: Float, val y: Float, val dock: Boolean)
internal data class DesktopLayout(val size: Float, val items: List<Place>) {
    companion object {
        fun parse(raw: String): DesktopLayout? = try {
            require(raw.length <= 8192 && raw.count { it == '[' || it == '{' } <= 20)
            val root = JSONObject(raw)
            require(root.length() == 3 && root.getString("format") == "dualhome-1")
            val size = (root.get("size") as Number).toFloat()
            val array = root.getJSONArray("items")
            require(size in 12f..18f && array.length() in 1..8)
            val items = List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val ids = obj.getJSONArray("apps")
                require(obj.length() == 4 && ids.length() in 1..4)
                val x = (obj.get("x") as Number).toFloat()
                val y = (obj.get("y") as Number).toFloat()
                require(x in 10f..90f && y in 10f..89f)
                Place(List(ids.length()) { Shortcut.valueOf(ids.getString(it)) }, x, y, obj.get("dock") as Boolean)
            }
            val all = items.flatMap { it.apps }
            require(all.size == Shortcut.entries.size && all.containsAll(Shortcut.entries))
            for (a in items) for (b in items) if (a !== b) {
                require(abs(a.x-b.x) + .001f >= size ||
                    abs(a.y-b.y) * 2.16f + .001f >= size + if (a.dock && b.dock) 0f else 5f)
            }
            DesktopLayout(size, items)
        } catch (_: Exception) { null }

        fun load(context: Context) = context.layoutPrefs().getString("desktop", null)?.let { parse(it) }
    }
}

private fun readDesktop(context: Context, file: Uri): String? = try {
    require(file.scheme == "content")
    context.contentResolver.openInputStream(file)?.use { input ->
        val buffer = ByteArray(8193)
        var n = 0
        while (n < buffer.size) {
            val count = input.read(buffer, n, buffer.size - n)
            if (count < 0) break
            require(count > 0)
            n += count
        }
        require(n <= 8192)
        buffer.decodeToString(0, n, throwOnInvalidSequence = true)
    }
} catch (_: Exception) { null }

@Composable
internal fun DesktopReview(context: Context, file: Uri, close: () -> Unit) {
    var raw by remember(file) { mutableStateOf<String?>(null) }
    LaunchedEffect(file) { raw = withContext(Dispatchers.IO) { readDesktop(context, file) }.orEmpty() }
    val model = remember(raw) { raw?.let { DesktopLayout.parse(it) } }
    Column(Modifier.safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Desktop layout", style = MaterialTheme.typography.titleLarge)
        Text(when {
            raw == null -> "Reading layout…"
            model == null -> "Invalid layout. Export a new JSON file from Layout Studio."
            else -> "Check the positions and tap folders to preview them. Back locks the saved home screen."
        })
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (model != null) Box(Modifier.aspectRatio(9f/19.5f).background(Color(0xff393350))) {
                DesktopHome(model) {}
            }
        }
        Row {
            TextButton(onClick = close) { Text("Cancel") }
            Button(enabled = model != null, onClick = {
                context.layoutPrefs().edit().putString("desktop", raw).apply()
                close()
            }) { Text("Save") }
        }
    }
}

@Composable
internal fun DesktopHome(layout: DesktopLayout, launch: (Shortcut) -> Unit) {
    var folder by remember { mutableStateOf<Place?>(null) }
    BackHandler(folder != null) { folder = null }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit = minOf(maxWidth, maxHeight * .58f)
        val side = unit * (layout.size / 100)
        val width = unit * .205f
        for (item in layout.items) {
            val single = item.apps.singleOrNull()
            val title = single?.title ?: "Folder"
            val x = (maxWidth * (item.x / 100) - width / 2).coerceIn(0.dp, maxWidth - width)
            val y = maxHeight * (item.y / 100) - side / 2
            Column(Modifier.absoluteOffset(x, y).width(width)
                .semantics { contentDescription = title }
                .clickable { if (single != null) launch(single) else folder = item },
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (single != null) AppBadge(single, side)
                else Column(Modifier.size(side).background(Color(0xcc393650), RoundedCornerShape(30))
                    .padding(side * .10f), verticalArrangement = Arrangement.spacedBy(side * .06f)) {
                    for (pair in item.apps.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(side * .06f)) {
                        pair.forEach { AppBadge(it, side * .37f) }
                    }
                }
                if (!item.dock) Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = (unit.value * .0335f).sp, lineHeight = (unit.value * .045f).sp)
            }
        }
        folder?.let { group ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .65f)).clickable { folder = null },
                contentAlignment = Alignment.Center) {
                Surface(Modifier.padding(12.dp), shape = RoundedCornerShape(24.dp)) {
                    ShortcutRow(group.apps) { folder = null; launch(it) }
                }
            }
        }
    }
}
