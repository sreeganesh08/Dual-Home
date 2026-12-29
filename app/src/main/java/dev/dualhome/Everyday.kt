package dev.dualhome

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*

internal enum class Shortcut(val title: String, val tint: Color) {
    Phone("Phone", Color(0xff139564)),
    Messages("Messages", Color(0xff4366df)),
    Chrome("Chrome", Color(0xff1875cb)),
    Camera("Camera", Color(0xff393b46)),
    Feed("Instagram", Color(0xffc34c65)),
    Chats("WhatsApp", Color(0xff088957)),
    Gallery("Gallery", Color(0xffd44960)),
    Weather("Weather", Color(0xff369ce3))
}

@Composable
internal fun ShortcutRow(items: List<Shortcut>, launch: (Shortcut) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        for (item in items) {
            Column(Modifier.weight(1f).clickable { launch(item) },
                horizontalAlignment = Alignment.CenterHorizontally) {
                val background = if (item == Shortcut.Feed)
                    Brush.linearGradient(listOf(Color(0xff7935e3), Color(0xffea3762), Color(0xffffbc44)))
                else Brush.verticalGradient(listOf(lerp(item.tint, Color.White, .19f), item.tint))
                Box(Modifier.size(54.dp).background(background, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center) {
                    when (item) {
                        Shortcut.Camera, Shortcut.Feed -> {
                            val side = if (item == Shortcut.Feed) 30.dp else 24.dp
                            Box(Modifier.size(30.dp, side).border(2.dp, Color.White, RoundedCornerShape(8.dp))) {
                                Box(Modifier.align(Alignment.Center).size(15.dp).border(2.dp, Color.White, CircleShape))
                                Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(3.dp).background(Color.White, CircleShape))
                            }
                        }
                        Shortcut.Chats -> Box(Modifier.size(32.dp).background(Color.White,
                            RoundedCornerShape(18.dp, 18.dp, 18.dp, 3.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Call, null, Modifier.size(19.dp), tint = item.tint)
                        }
                        Shortcut.Weather -> Text("☀", fontSize = 30.sp, color = Color(0xffffe79d))
                        Shortcut.Gallery -> Text("✿", fontSize = 32.sp, color = Color.White)
                        else -> Icon(when (item) {
                            Shortcut.Phone -> Icons.Default.Call
                            Shortcut.Messages -> Icons.Default.Email
                            else -> Icons.Default.Search
                        }, null, Modifier.size(29.dp), tint = Color.White)
                    }
                }
                Text(item.title, Modifier.padding(top = 5.dp), color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

internal data class Shot(val image: Int, val zoom: Float = 1f)

// A fresh instance belongs to one unlocked decoy session. No saved state or device storage.
internal class Everyday {
    val shots = mutableStateListOf<Shot>()
    val likes = mutableStateMapOf<Int, Boolean>()
    val replies = mutableStateMapOf<Int, String>()
    val bookmarks = mutableStateListOf<Int>()
    val tabs = mutableStateListOf<Int>()

    fun capture(shot: Shot) {
        shots.add(0, shot)
        if (shots.size > 24) shots.removeAt(shots.lastIndex)
    }

    fun visit(index: Int) {
        tabs.remove(index)
        tabs.add(0, index)
    }
}

@Composable
internal fun Photo(shot: Shot, description: String, modifier: Modifier) {
    Box(modifier.clip(RectangleShape)) {
        Image(painterResource(shot.image), description,
            Modifier.matchParentSize().graphicsLayer(scaleX = shot.zoom, scaleY = shot.zoom),
            contentScale = ContentScale.Crop)
    }
}

private data class Post(val name: String, val image: Int, val caption: String, val count: Int)
private val posts = listOf(
    Post("maya.mornings", R.drawable.coffee, "Found a new spot by the window.", 42),
    Post("alex.outside", R.drawable.lake, "Worth the early start.", 86),
    Post("sam.and.pip", R.drawable.dog, "Someone's ready for a walk.", 117),
    Post("nina.city", R.drawable.city, "The view before the lights come on.", 73)
)

@Composable
internal fun Feed(state: Everyday, detail: Int, open: (Int) -> Unit) {
    if (detail < 0) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            posts.forEachIndexed { i, post ->
                Column(Modifier.clickable { open(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Photo(Shot(post.image), "View story", Modifier.size(66.dp).border(2.dp,
                        Color(0xffff687c), CircleShape).padding(4.dp).clip(CircleShape))
                    Text(post.name.substringBefore('.'), fontSize = 13.sp)
                }
            }
        }
    }
    for ((i, post) in posts.withIndex()) {
        if (detail >= 0 && detail != i) continue
        val liked = state.likes[i] == true
        Text(post.name, style = MaterialTheme.typography.titleMedium)
        Photo(Shot(post.image), post.caption, Modifier.fillMaxWidth()
            .aspectRatio(if (detail < 0) 1f else .75f).clip(RoundedCornerShape(12.dp))
            .clickable { open(i) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconToggleButton(checked = liked, onCheckedChange = { state.likes[i] = it }) {
                Icon(Icons.Default.Favorite, "Like", tint = if (liked) Color(0xffff4867) else Color.LightGray)
            }
            Text("${post.count + if (liked) 1 else 0} likes")
            Spacer(Modifier.weight(1f))
            Text("${i * 3 + 1}h", color = Color.LightGray)
        }
        Text(post.caption)
        HorizontalDivider()
    }
}

private data class Chat(val name: String, val time: String, val messages: List<String>, val suggestion: String)
private val chats = listOf(
    Chat("Weekend crew", "10:24", listOf("Alex  •  Lake trail on Saturday?", "I'm in!", "Maya  •  Meet at the station?"), "See you there!"),
    Chat("Sam", "09:12", listOf("Pip stole another sock.", "Again?", "Under the couch this time."), "Classic Pip!"),
    Chat("Maya", "Yesterday", listOf("Coffee tomorrow?", "Yes, after my class.", "I'll get us a table."), "Thanks!"),
    Chat("Book club", "Monday", listOf("Nina  •  Any votes for next month?", "Maybe a mystery?", "Jo  •  I'll bring a few options."), "Sounds good")
)

@Composable
internal fun Chats(state: Everyday, detail: Int, open: (Int) -> Unit) {
    if (detail < 0) {
        Text("Chats", color = Color(0xff60e5b5))
        chats.forEachIndexed { i, chat ->
            ListItem(headlineContent = { Text(chat.name) }, supportingContent = {
                Text(state.replies[i]?.let { "You • $it" } ?: chat.messages.last())
            }, leadingContent = {
                Box(Modifier.size(42.dp).background(Shortcut.Chats.tint, CircleShape), contentAlignment = Alignment.Center) {
                    Text(chat.name.take(1), color = Color.White)
                }
            }, trailingContent = { Text(chat.time) }, modifier = Modifier.clickable { open(i) })
        }
    } else {
        val chat = chats[detail]
        Text(chat.name, style = MaterialTheme.typography.titleLarge)
        Text(chat.time, color = Color.LightGray)
        val reply = state.replies[detail]
        (chat.messages + listOfNotNull(reply)).forEachIndexed { i, message ->
            val mine = i % 2 == 1
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                Surface(shape = RoundedCornerShape(14.dp), color = if (mine) Color(0xff065e50) else Color(0xff303b42)) {
                    Text(message, Modifier.padding(14.dp), color = Color.White)
                }
            }
        }
        if (reply == null) {
            Text("Quick replies", color = Color.LightGray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (choice in listOf(chat.suggestion, "👍")) {
                    OutlinedButton(onClick = { state.replies[detail] = choice }) { Text(choice) }
                }
            }
        }
    }
}

@Composable
internal fun Camera(state: Everyday, gallery: () -> Unit) {
    val scenes = listOf(R.drawable.city, R.drawable.dog, R.drawable.cakes, R.drawable.lake, R.drawable.coffee)
    var scene by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val shot = Shot(scenes[scene], zoom)
    Photo(shot, "Simulated viewfinder", Modifier.fillMaxWidth().heightIn(max = 390.dp).aspectRatio(.88f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        for (z in listOf(1f, 2f, 3f)) {
            FilterChip(selected = zoom == z, onClick = { zoom = z }, label = { Text("${z.toInt()}×") })
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = gallery) { Text("Gallery") }
        Box(Modifier.size(72.dp).semantics { contentDescription = "Capture photo" }
            .clip(CircleShape).clickable { state.capture(shot) }
            .border(3.dp, Color.White, CircleShape).padding(7.dp).background(Color.White, CircleShape))
        TextButton(onClick = { scene = (scene + 1) % scenes.size }) { Text("Switch") }
    }
    Text("Photo  •  ${state.shots.size} in this session")
}

@Composable
internal fun Weather() {
    var fahrenheit by remember { mutableStateOf(false) }
    fun temp(c: Int) = if (fahrenheit) "${c * 9 / 5 + 32}°F" else "$c°C"
    Surface(shape = RoundedCornerShape(24.dp), color = Color(0xff244d74)) {
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Text("Lakeview", style = MaterialTheme.typography.titleLarge)
            Text(temp(23), style = MaterialTheme.typography.displayLarge)
            Text("Partly cloudy   •   H ${temp(26)}   L ${temp(17)}")
        }
    }
    TextButton(onClick = { fahrenheit = !fahrenheit }) { Text(if (fahrenheit) "Show °C" else "Show °F") }
    listOf("Today", "Tomorrow", "In two days").forEachIndexed { i, day ->
        ListItem(headlineContent = { Text(day) }, supportingContent = { Text(listOf("Partly cloudy", "Sunny", "Showers")[i]) },
            trailingContent = { Text(temp(listOf(26, 27, 22)[i])) })
    }
}
