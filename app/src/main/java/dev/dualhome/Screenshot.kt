package dev.dualhome

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class Suggestion(val grid: HomeGrid, val matched: Int)

internal fun readLayout(context: Context, uri: Uri): Suggestion? = try {
    require(uri.scheme == "content")
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val size = info.size
        val ratio = size.height.toDouble() / size.width
        require(size.width >= 270 && ratio in 1.55..2.55 && size.height <= 10000)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSize(360, (360 * ratio).roundToInt())
    }
    val pixels = IntArray(bitmap.width * bitmap.height)
    try {
        require(bitmap.width == 360)
        bitmap.getPixels(pixels, 0, 360, 0, 0, 360, bitmap.height)
    } finally { bitmap.recycle() }
    Screenshot(pixels).suggest()
} catch (_: Exception) { null }

// Fit repeated icon outlines to a portrait launcher grid. Measurements use a 360 px wide image.
internal class Screenshot(private val pixels: IntArray) {
    private val h = pixels.size / 360
    private data class Icon(val x: Int, val y: Int, val radius: Int, val score: Int)
    private data class Fit(val width: Int, val rows: Int, val sites: List<Icon>, val score: Double)

    private fun contrast(a: Int, b: Int): Int {
        val p = pixels[a]
        val q = pixels[b]
        return abs((p shr 16 and 255) - (q shr 16 and 255)) +
            abs((p shr 8 and 255) - (q shr 8 and 255)) + abs((p and 255) - (q and 255))
    }

    // Require aligned edges on multiple sides to suppress text, photos and wide widgets.
    private fun outline(x: Int, y: Int, r: Int): Int {
        var hits = 0
        for (i in -4..4) {
            val d = i * r / 8
            val horizontal = y * 360 + x + d
            val vertical = (y + d) * 360 + x
            for (sign in -1..1 step 2) {
                val a = horizontal + sign * r * 360
                val b = vertical + sign * r
                if (contrast(a - 720, a + 720) > 115 && contrast(a - sign * 720, a - sign * 1080) < 90) hits++
                if (contrast(b - 2, b + 2) > 115 && contrast(b - sign * 2, b - sign * 3) < 90) hits++
            }
        }
        return hits
    }

    private fun fit(dock: Boolean): Fit {
        var best = Fit(0, 0, emptyList(), 0.0)
        for (cols in (if (dock) 3 else 4)..6) for (span in listOf(332, 348, 360)) {
            val maxRadius = minOf(33, span / cols / 2 - 3)
            val minRadius = minOf(22, maxRadius - 5)
            val range = if (dock) h * 83 / 100..minOf(h * 95 / 100, h - 36)
                else maxOf(36, h * 6 / 100)..h * 81 / 100
            val candidates = List(cols) { col ->
                val x = 180 + (2 * col + 1 - cols) * span / (2 * cols)
                range.step(2).map { y ->
                    var peak = Icon(x, y, 0, 0)
                    for (r in minRadius..maxRadius) {
                        val score = outline(x, y, r)
                        if (score > peak.score) peak = Icon(x, y, r, score)
                    }
                    peak
                }
            }
            for (rows in (if (dock) 1..1 else 5..7)) {
                for (offset in -4..4) for (coverage in (if (dock) 0..0 else 65..77 step 2)) {
                    val first = h * ((if (dock) 89 else 10) + offset) / 100
                    val pitch = h * coverage / (100.0 * rows)
                    val sites = List(rows * cols) { index ->
                        val target = first + pitch * (index / cols)
                        val line = candidates[index % cols]
                        val center = ((target - range.first) / 2).roundToInt().coerceIn(line.indices)
                        line.subList(maxOf(0, center - 5), minOf(line.size, center + 6))
                            .maxBy { it.score - abs(it.y - target) * .45 }
                    }
                    val score = sites.mapIndexed { i, icon ->
                        val delta = abs(icon.y - (first + pitch * (i / cols)))
                        (icon.score - 20 - .35 * delta).coerceAtLeast(0.0)
                    }.sum() / kotlin.math.sqrt(sites.size.toDouble())
                    if (score > best.score) best = Fit(cols, rows, sites, score)
                }
            }
        }
        return best
    }

    // Broad color regions survive rescaling and small badges. These are suggestions only.
    private fun identify(icon: Icon, dock: Boolean): Shortcut? {
        var green = 0
        var light = 0
        var blue = 0
        var red = 0
        var yellow = 0
        var pink = 0
        var darkCenter = 0
        for (i in -9..9) for (j in -9..9) {
            val p = pixels[(icon.y + i * icon.radius / 10) * 360 + icon.x + j * icon.radius / 10]
            val r = p shr 16 and 255
            val g = p shr 8 and 255
            val b = p and 255
            if (g > 110 && g > r + 48 && g > b + 24) green++
            if (minOf(r, g, b) > 157 && maxOf(r, g, b) - minOf(r, g, b) < 54) light++
            if (b > 140 && b > r + 52 && b > g + 20) blue++
            if (r > 160 && r > g + 80 && b < 110) red++
            if (r > 170 && g > 125 && b < 110) yellow++
            if (r > 155 && b > 110 && g < 125) pink++
            if (abs(i) <= 3 && abs(j) <= 3 && maxOf(r, g, b) < 108) darkCenter++
        }
        return when {
            green > 145 -> if (dock) Shortcut.Phone else Shortcut.Chats
            light > 145 && darkCenter > 24 && (dock || darkCenter >= 45) -> Shortcut.Camera
            light > 130 && blue > 70 -> Shortcut.Messages
            red > 30 && yellow > 20 && green > 20 && blue > 15 -> Shortcut.Chrome
            pink > 35 && red > 45 && light > 56 -> Shortcut.Gallery
            pink > 55 && red > 25 -> Shortcut.Feed
            blue > 120 && light > 32 && dock -> Shortcut.Chrome
            blue > 120 && light > 32 && yellow > 8 -> Shortcut.Weather
            else -> null
        }
    }

    fun suggest(): Suggestion? {
        val page = fit(false)
        if (page.sites.count { it.score >= 25 } < 3) return null
        val bar = fit(true)
        val dock = if (bar.sites.count { it.score >= 24 } >= 2) bar.width else 4
        val sites = page.sites + if (dock == bar.width) bar.sites else emptyList()
        val cells = MutableList<Shortcut?>(page.sites.size + dock) { null }
        val occupied = sites.indices.filter { sites[it].score >= 22 }.sortedByDescending { sites[it].score }
        // Resolve ambiguous camera, phone and browser matches in favor of the dock.
        for (i in occupied.sortedByDescending { it >= page.sites.size }) {
            val item = identify(sites[i], i >= page.sites.size) ?: continue
            if (item !in cells) cells[i] = item
        }
        val matched = cells.count { it != null }
        val fallback = HomeGrid.default.resize(page.width, page.rows, dock)
        for (item in Shortcut.entries.filterNot { it in cells }) {
            val preferred = fallback.cells.indexOf(item)
            val slot = occupied.firstOrNull { cells[it] == null && (it >= page.sites.size) == (preferred >= page.sites.size) }
                ?: occupied.firstOrNull { cells[it] == null }
                ?: preferred.takeIf { cells[it] == null } ?: cells.indexOfLast { it == null }
            cells[slot] = item
        }
        return Suggestion(HomeGrid(page.width, page.rows, dock, cells), matched)
    }
}
