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
private fun Landscape(index: Int, modifier: Modifier) {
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

@Composable
fun Decoy(lock: () -> Unit) {
    val state = remember { Everyday() }
    var app by remember { mutableStateOf<Shortcut?>(null) }
    val current = app
    var detail by remember { mutableIntStateOf(-1) }
    fun back() { if (detail >= 0) detail = -1 else app = null }
    BackHandler(current != null) { back() }
    if (current == null) {
        Box(Modifier.fillMaxSize()) {
            Landscape(0, Modifier.matchParentSize())
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val height = maxHeight
                Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = height).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = lock, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.Lock, "Lock launcher")
                    }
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
                    Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
                    ShortcutRow(listOf(Shortcut.Feed, Shortcut.Chats, Shortcut.Gallery, Shortcut.Weather)) { app = it }
                    Surface(shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = .14f)) {
                        ShortcutRow(listOf(Shortcut.Phone, Shortcut.Messages, Shortcut.Chrome, Shortcut.Camera)) { app = it }
                    }
                }
            }
        }
        return
    }
    val context = LocalContext.current
    val contacts = remember {
        context.assets.open("everyday.txt").bufferedReader().useLines { lines ->
            lines.map { it.split('|') }.toList()
        }
    }
    key(app, detail) {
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
                Shortcut.Camera -> Camera(state) { app = Shortcut.Gallery }
                Shortcut.Weather -> Weather()
                Shortcut.Chrome -> Browser(state, detail) { detail = it }
                Shortcut.Gallery -> Gallery(state, detail) { detail = it }
            }
        }
    }
}

@Composable
private fun Gallery(state: Everyday, detail: Int, open: (Int) -> Unit) {
    val pictures = state.shots + listOf(Shot(R.drawable.lake), Shot(R.drawable.dog), Shot(R.drawable.city))
    if (detail >= 0) {
        if (detail < pictures.size) {
            Photo(pictures[detail], "Photo", Modifier.fillMaxWidth().aspectRatio(.88f))
        } else Landscape(detail - pictures.size, Modifier.fillMaxWidth().aspectRatio(.8f))
        return
    }
    Text("Pictures")
    for (start in pictures.indices step 3) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { offset ->
                val index = start + offset
                val tile = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                if (index < pictures.size) {
                    Photo(pictures[index], "Photo ${index + 1}", tile.clickable { open(index) })
                } else Spacer(tile)
            }
        }
    }
    Text("Wallpapers")
    repeat(2) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { col ->
                val i = row * 3 + col
                Landscape(i, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Open wallpaper ${i + 1}") { open(pictures.size + i) })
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
