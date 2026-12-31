package dev.dualhome

import android.widget.TextClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView

private val stories = listOf(
    "Weekend walks" to "Follow the eastern shore from the boathouse. The path climbs through pines before opening onto a quiet overlook. Allow an hour for the round trip.",
    "Lemon pancakes" to "Whisk one egg with a cup of milk and the zest of a lemon. Fold in a cup of self-rising flour. Cook in butter until the edges turn golden.",
    "Herbs on a windowsill" to "Basil likes a bright window. Water when the top layer of soil feels dry and pinch the tips regularly to encourage new leaves."
)

@Composable
internal fun Landscape(index: Int, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sky = listOf(0xff215575, 0xff884b73, 0xff355a64, 0xff535090, 0xff366887, 0xffa45546)
        drawRect(Brush.verticalGradient(listOf(Color(sky[index]), Color(0xffffbf90)), endY = h * .67f))
        drawCircle(Color(0xffffe3ad), size.minDimension * .105f,
            Offset(w * (.24f + index * .09f), h * .41f))
        repeat(4) { layer ->
            val y = h * (.57f + .095f * layer)
            val ridge = Path().apply {
                moveTo(0f, h)
                for (i in 0..16) {
                    val shift = kotlin.math.sin(i * .52 + layer * 2 + index)
                    lineTo(i * w / 16, y + h * shift.toFloat() * .09f)
                }
                lineTo(w, h)
                close()
            }
            drawPath(ridge, Color(0xff10263c).copy(alpha = .35f + layer * .2f))
        }
    }
}

internal fun usesHomeWallpaper(mode: Mode, shortcut: Shortcut?) =
    mode == Mode.Decoy && shortcut == null

@Composable
internal fun Decoy(current: Shortcut?, launch: (Shortcut?) -> Unit, lending: Boolean = false, lock: () -> Unit) {
    val state = remember { Everyday() }
    var detail by remember { mutableIntStateOf(-1) }
    fun back() { if (detail >= 0) detail = -1 else launch(null) }
    BackHandler(current != null) { back() }
    if (current == null) {
        // Shade the clock and dock for contrast, leaving the middle unobscured.
        val shade = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .50f),
            .28f to Color.Black.copy(alpha = .35f),
            .48f to Color.Transparent,
            .72f to Color.Black.copy(alpha = .36f),
            1f to Color.Black.copy(alpha = .62f)
        )
        Box(Modifier.fillMaxSize().background(shade)) {
            val context = LocalContext.current
            val desktop = remember { DesktopLayout.load(context) }
            if (desktop != null) {
                DesktopHome(desktop) { launch(it) }
            } else BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val app = LocalContext.current
                val grid = remember { HomeGrid.load(app) }
                val rowHeight = ((maxHeight - 168.dp) / grid.rows).coerceAtLeast(84.dp)
                val clock = grid.cells.take(grid.columns * 2).all { it == null }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (clock) IconButton(onClick = lock, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.Lock, "Lock launcher")
                    }
                    if (clock) {
                        Column(Modifier.heightIn(min = rowHeight * 2), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            AndroidView(factory = { ctx -> TextClock(ctx).apply {
                                textSize = 60f
                                setTextColor(android.graphics.Color.WHITE)
                                format12Hour = "h:mm"
                                format24Hour = "HH:mm"
                            } })
                            AndroidView(factory = { ctx -> TextClock(ctx).apply {
                                textSize = 18f
                                setTextColor(android.graphics.Color.WHITE)
                                format12Hour = "EEEE, MMMM d"
                                format24Hour = format12Hour
                            } })
                        }
                    }
                    for (row in (if (clock) 2 else 0) until grid.rows) {
                        Box(Modifier.heightIn(min = rowHeight), contentAlignment = Alignment.Center) {
                            ShortcutRow(grid.cells.subList(row * grid.columns, (row + 1) * grid.columns)) { launch(it) }
                        }
                    }
                    if (!clock) IconButton(onClick = lock, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.Lock, "Lock launcher")
                    }
                    Surface(shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = .14f)) {
                        ShortcutRow(grid.cells.takeLast(grid.dock)) { launch(it) }
                    }
                }
            }
        }
        return
    }
    val context = LocalContext.current
    if (lending && current == Shortcut.Camera) {
        Column(Modifier.safeDrawingPadding().padding(20.dp)) {
            TextButton(onClick = { back() }) { Text("‹  Home") }
            Text("Camera unavailable")
        }
        return
    }
    val roll = remember(lending) {
        if (lending) null else CameraRoll(context.noBackupFilesDir.resolve("decoy-photos"))
    }
    if (current == Shortcut.Camera) {
        Camera(requireNotNull(roll), home = { back() }, gallery = { launch(Shortcut.Gallery) })
        return
    }
    if (current == Shortcut.Gallery) {
        Gallery(roll) { back() }
        return
    }
    val contacts = remember {
        context.assets.open("everyday.txt").bufferedReader().useLines { lines ->
            lines.map { it.split('|') }.toList()
        }
    }
    key(current, detail) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TextButton(onClick = { back() }) { Text(if (detail < 0) "‹  Home" else "‹  Back") }
            Text(current.title, style = MaterialTheme.typography.headlineLarge)
            when (current) {
                Shortcut.Phone -> {
                    var number by remember { mutableStateOf("") }
                    var offline by remember { mutableStateOf(false) }
                    contacts.forEach { row ->
                        TextButton(onClick = { number = row[3]; offline = false }) {
                            Text(row[0] + "     " + row[3])
                        }
                    }
                    Text(if (offline) "Call unavailable" else number, style = MaterialTheme.typography.titleLarge)
                    listOf("123", "456", "789", "*0#").forEach { keys ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            keys.forEach { c -> FilledTonalButton(onClick = {
                                offline = false
                                if (number.length < 20) number += c
                            }) { Text(c.toString()) } }
                        }
                    }
                    Row {
                        Button(onClick = { offline = true }) { Text("Call") }
                        TextButton(onClick = { offline = false; number = number.dropLast(1) }) { Text("Delete") }
                    }
                }
                Shortcut.Messages -> if (detail < 0) {
                    contacts.forEachIndexed { i, row ->
                        ListItem(headlineContent = { Text(row[0]) }, supportingContent = { Text(row[2]) },
                            modifier = Modifier.clickable { detail = i })
                    }
                } else {
                    val row = contacts[detail]
                    Text(row[0], style = MaterialTheme.typography.titleLarge)
                    for (i in 1..2) {
                        Surface(Modifier.align(if (i == 1) Alignment.Start else Alignment.End),
                            shape = RoundedCornerShape(20.dp),
                            color = if (i == 1) Color.DarkGray else Shortcut.Messages.tint) {
                            Text(row[i], Modifier.padding(16.dp))
                        }
                    }
                }
                Shortcut.Feed -> Feed(state, detail) { detail = it }
                Shortcut.Chats -> Chats(state, detail) { detail = it }
                Shortcut.Camera, Shortcut.Gallery -> Unit
                Shortcut.Weather -> Weather()
                Shortcut.Chrome -> Browser(state, detail) { detail = it }

            }
        }
    }
}

@Composable
private fun Browser(state: Everyday, detail: Int, open: (Int) -> Unit) {
    val covers = listOf(R.drawable.lake, R.drawable.cakes, R.drawable.leaves)
    var section by remember { mutableIntStateOf(0) }
    Surface(shape = CircleShape, color = Color(0xff31363f)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null)
            Text(if (detail < 0) "Reading list" else "journal.example/read/${detail + 1}",
                Modifier.weight(1f).padding(10.dp), fontSize = 14.sp)
            if (detail >= 0) {
                val saved = detail in state.bookmarks
                IconToggleButton(checked = saved, onCheckedChange = {
                    if (it) state.bookmarks.add(detail) else state.bookmarks.remove(detail)
                }) {
                    Icon(Icons.Default.Star, "Bookmark", tint = if (saved) Color(0xffffce63) else Color.Gray)
                }
            }
        }
    }
    if (detail >= 0) {
        Photo(Shot(covers[detail]), stories[detail].first, Modifier.fillMaxWidth().height(205.dp))
        Text(stories[detail].first, style = MaterialTheme.typography.headlineSmall)
        Text(stories[detail].second, lineHeight = 26.sp)
        return
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Discover", "Tabs (${state.tabs.size})", "Bookmarks").forEachIndexed { i, title ->
            FilterChip(selected = section == i, onClick = { section = i }, label = { Text(title) })
        }
    }
    val articles = when (section) {
        1 -> state.tabs.toList()
        2 -> state.bookmarks.toList()
        else -> stories.indices.toList()
    }
    if (articles.isEmpty()) Text(if (section == 1) "Open an article to start a tab." else "Tap the star in an article to save it.")
    for (i in articles) {
        Card(onClick = { state.visit(i); open(i) }, modifier = Modifier.fillMaxWidth()) {
            Photo(Shot(covers[i]), stories[i].first, Modifier.fillMaxWidth().height(114.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stories[i].first, Modifier.weight(1f).padding(16.dp))
                if (section == 1) IconButton(onClick = { state.tabs.remove(i) }) {
                    Icon(Icons.Default.Close, "Close tab")
                }
            }
        }
    }
}
