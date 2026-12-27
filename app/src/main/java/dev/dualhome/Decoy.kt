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

private val labels = listOf("Phone", "Messages", "Browser", "Gallery")
private val icons = listOf(Icons.Default.Call, Icons.Default.Email, Icons.Default.Search)
private val colors = listOf(0xff17835e, 0xff4366df, 0xff097ca4, 0xffc34c65).map { Color(it) }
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
    var app by remember { mutableIntStateOf(-1) }
    var detail by remember { mutableIntStateOf(-1) }
    fun back() { if (detail >= 0) detail = -1 else app = -1 }
    BackHandler(app >= 0) { back() }
    if (app < 0) {
        Box(Modifier.fillMaxSize()) {
            Landscape(0, Modifier.matchParentSize())
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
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
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    labels.forEachIndexed { i, label ->
                        Column(Modifier.weight(1f).clickable { app = i },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            val tile = Modifier.size(56.dp).background(colors[i], CircleShape).padding(14.dp)
                            if (i == 3) {
                                Canvas(tile) {
                                    val d = size.width
                                    drawCircle(Color.White, d * .11f, Offset(d * .72f, d * .23f))
                                    drawPath(Path().apply {
                                        moveTo(0f, d * .85f)
                                        lineTo(d * .35f, d * .27f)
                                        lineTo(d * .6f, d * .64f)
                                        lineTo(d * .76f, d * .47f)
                                        lineTo(d, d * .85f)
                                        close()
                                    }, Color.White)
                                }
                            } else Icon(icons[i], null, tile, tint = Color.White)
                            Text(label, Modifier.padding(top = 8.dp), fontSize = 13.sp)
                        }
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
            Text(labels[app], style = MaterialTheme.typography.headlineLarge)
            when (app) {
                0 -> {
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
                1 -> if (detail < 0) {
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
                            color = if (i == 1) Color.DarkGray else colors[1]) {
                            Text(row[i], Modifier.padding(16.dp))
                        }
                    }
                }
                2 -> if (detail < 0) {
                    Text("Reading list", style = MaterialTheme.typography.titleMedium)
                    stories.forEachIndexed { i, story ->
                        Card(onClick = { detail = i }, modifier = Modifier.fillMaxWidth()) {
                            Landscape(i + 1, Modifier.fillMaxWidth().height(108.dp))
                            Text(story.first, Modifier.padding(16.dp))
                        }
                    }
                } else {
                    Text("journal.example / article / ${detail + 1}")
                    Landscape(detail + 1, Modifier.fillMaxWidth().height(180.dp))
                    Text(stories[detail].first, style = MaterialTheme.typography.headlineSmall)
                    Text(stories[detail].second)
                }
                3 -> if (detail >= 0) {
                    Landscape(detail, Modifier.fillMaxWidth().aspectRatio(.8f))
                } else {
                    Text("Wallpapers")
                    repeat(3) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(2) { col ->
                                val i = row * 2 + col
                                Landscape(i, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                    .clickable(onClickLabel = "Open wallpaper ${i + 1}") { detail = i })
                            }
                        }
                    }
                }
            }
        }
    }
}
