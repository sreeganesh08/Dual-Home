package dev.dualhome

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Rows count the home page only. The last row of cells is the independent dock.
internal data class HomeGrid(val columns: Int, val rows: Int, val dock: Int, val cells: List<Shortcut?>) {
    init {
        require(columns in 4..6 && rows in 5..7 && dock in 3..6)
        require(cells.size == columns * rows + dock)
        require(cells.filterNotNull().let { it.size == Shortcut.entries.size && it.containsAll(Shortcut.entries) })
    }

    fun swap(a: Int, b: Int) = copy(cells = cells.toMutableList().apply {
        this[a] = cells[b]
        this[b] = cells[a]
    })

    fun resize(width: Int, height: Int, favorites: Int): HomeGrid {
        val page = width * height
        val result = MutableList<Shortcut?>(page + favorites) { null }
        val displaced = mutableListOf<Shortcut>()
        cells.forEachIndexed { index, item ->
            if (item == null) return@forEachIndexed
            val pos = if (index >= columns * rows) {
                val slot = index - columns * rows
                if (slot < favorites) page + slot else null
            } else {
                // Anchor to the bottom so the last row stays beside the dock.
                val row = index / columns + height - rows
                val col = index % columns
                if (row >= 0 && col < width) row * width + col else null
            }
            if (pos == null) displaced.add(item) else result[pos] = item
        }
        for (item in displaced) result[result.subList(0, page).lastIndexOf(null)] = item
        return HomeGrid(width, height, favorites, result)
    }

    fun encode() = "$columns,$rows,$dock," + cells.joinToString(",") { it?.name ?: "-" }

    companion object {
        val default = HomeGrid(4, 5, 4, List(16) { null } + listOf(
            Shortcut.Feed, Shortcut.Chats, Shortcut.Gallery, Shortcut.Weather,
            Shortcut.Phone, Shortcut.Messages, Shortcut.Chrome, Shortcut.Camera))

        fun decode(raw: String): HomeGrid = runCatching {
            val parts = raw.split(',')
            HomeGrid(parts[0].toInt(), parts[1].toInt(), parts[2].toInt(),
                parts.drop(3).map { if (it == "-") null else Shortcut.valueOf(it) })
        }.getOrDefault(default)

        fun load(context: Context) = decode(context.layoutPrefs().getString("grid", null).orEmpty())
    }
}

internal fun Context.layoutPrefs() = getSharedPreferences("home_layout", Context.MODE_PRIVATE)

@Composable
internal fun LayoutEditor(image: Uri?, consume: () -> Unit, pick: () -> Unit, pickDesktop: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    var grid by remember { mutableStateOf(HomeGrid.load(context)) }
    var selected by remember { mutableStateOf<Int?>(null) }
    fun change(next: HomeGrid) {
        selected = null
        grid = next
    }
    var message by remember { mutableStateOf("Choose a full portrait screenshot. Enter your primary PIN again to review it. Unsaved edits will be lost.") }
    LaunchedEffect(image) {
        if (image != null) {
            val result = withContext(Dispatchers.Default) { readLayout(context, image) }
            message = if (result == null) "Couldn’t detect a grid. Try an uncropped home screen or adjust the layout manually."
            else {
                change(result.grid)
                "Suggested ${grid.columns} × ${grid.rows} grid • ${grid.dock} dock slots. Matched ${result.matched} of 8 icons. Check all positions before saving."
            }
            consume()
        }
    }
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Home layout", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = close) { Text("Cancel") }
            Button(enabled = image == null, onClick = {
                context.layoutPrefs().edit().remove("desktop").putString("grid", grid.encode()).apply()
                close()
            }) { Text("Save") }
        }
        var useInstalled by remember { mutableStateOf(context.layoutPrefs().getBoolean("installedIcons", true)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Use installed app icons")
                Text("Applies immediately. Missing icons use built-in artwork.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = useInstalled, onCheckedChange = {
                context.layoutPrefs().edit().putBoolean("installedIcons", it).apply()
                useInstalled = it
            }, modifier = Modifier.semantics { contentDescription = "Use installed app icons" })
        }
        if (context.layoutPrefs().contains("desktop")) {
            Text("Desktop layout active. Saving the grid below switches back to grid mode.")
        }
        FilledTonalButton(onClick = pickDesktop, enabled = image == null, modifier = Modifier.fillMaxWidth()) {
            Text("Import desktop layout")
        }
        OutlinedButton(onClick = pick, enabled = image == null, modifier = Modifier.fillMaxWidth()) {
            Text(if (image == null) "Import screenshot" else "Reading grid…")
        }
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Text("Tap an app, then a space to move or an app to swap.", style = MaterialTheme.typography.bodySmall)
        GridSize("Columns", 4..6, grid.columns) { change(grid.resize(it, grid.rows, grid.dock)) }
        GridSize("Rows", 5..7, grid.rows) { change(grid.resize(grid.columns, it, grid.dock)) }
        GridSize("Dock", 3..6, grid.dock) { change(grid.resize(grid.columns, grid.rows, it)) }
        for (row in 0..grid.rows) {
            val isDock = row == grid.rows
            if (isDock) HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(if (isDock) grid.dock else grid.columns) { col ->
                    val index = row * grid.columns + col
                    val item = grid.cells[index]
                    val position = if (isDock) "Dock ${col + 1}" else "Row ${row + 1} column ${col + 1}"
                    val active = selected == index
                    val shape = RoundedCornerShape(10.dp)
                    Box(Modifier.weight(1f).padding(vertical = 2.dp).height(48.dp)
                        .background(item?.tint?.copy(alpha = .55f) ?: Color.White.copy(alpha = .08f), shape)
                        .border(if (active) 2.dp else 1.dp, if (active) Color.White else Color.White.copy(alpha = .15f), shape)
                        .semantics { contentDescription = position; this.selected = active }
                        .clickable(enabled = item != null || selected != null) {
                            val from = selected
                            if (from == null) selected = index else change(grid.swap(from, index))
                        }, contentAlignment = Alignment.Center) {
                        Text(item?.title ?: "", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Text(selected?.let { "Move ${grid.cells[it]?.title} to another cell" }
            ?: if (grid.cells.take(grid.columns * 2).any { it != null }) "Top rows in use • Clock hidden"
            else "The clock uses the first two empty rows.")
        TextButton(onClick = { change(HomeGrid.default) }) { Text("Reset layout") }
    }
}

@Composable
private fun GridSize(label: String, range: IntRange, value: Int, choose: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        for (n in range) FilterChip(selected = n == value, onClick = { choose(n) },
            modifier = Modifier.semantics { contentDescription = "$label $n" }, label = { Text("$n") })
    }
}
