package dev.dualhome

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class ScreenshotTest {
    private val pixels = IntArray(360 * 780) { i ->
        val x = i % 360
        val y = i / 360
        ((85 + 60 * sin((x + y) * .05) + 22 * cos(x * .12)).toInt() shl 16) or 0x0812
    }

    private fun icon(x: Int, y: Int, radius: Int, color: (Int, Int) -> Int) {
        for (a in -radius..radius) for (b in -radius..radius) {
            if ((a.toDouble()/radius).pow(4) + (b.toDouble()/radius).pow(4) <= 1.0)
                pixels[(y+b)*360+x+a] = color(a,b)
        }
    }

    @Test fun sixRowsWithTwoEmptyRowsAndThreeDockIcons() {
        val white = 0xeeeeee
        for (y in listOf(80,171,445,536)) for (x in listOf(55,138,222,305)) {
            if (y == 171 && x == 222) continue
            icon(x,y,29) { a,b ->
                val center = a*a + b*b < 260
                when {
                    x == 138 && y == 80 -> if (center) white else 0x22c563
                    x == 138 && y == 445 -> if (center) white else if (a < 0) 0xed2680 else 0xef381d
                    x == 222 && y == 445 -> if (center) 0x2277ee else white
                    else -> if (center) 0x555555 else 0xeed2bb
                }
            }
        }
        for (x in listOf(68,180,291)) icon(x,693,29) { a,b ->
            when (x) {
                68 -> 0x22c563
                180 -> if (abs(a+b) < 8) white else 0x4455eb
                else -> if (a*a+b*b < 144) 0x121212 else white
            }
        }
        val grid = Screenshot(pixels).suggest()!!.grid
        assertEquals(listOf(4,6,3), listOf(grid.columns, grid.rows, grid.dock))
        assertEquals(Shortcut.Chats, grid.cells[1])
        assertEquals(Shortcut.Gallery, grid.cells[17])
        assertEquals(Shortcut.Messages, grid.cells[18])
        assertEquals(listOf(Shortcut.Phone, Shortcut.Chrome, Shortcut.Camera), grid.cells.takeLast(3))
        assertEquals(grid, HomeGrid.decode(grid.encode()))
    }

    @Test fun otherGridSizes() {
        for ((cols, rows) in listOf(5 to 5, 6 to 7)) {
            pixels.fill(0)
            for (row in 0 until rows) for (col in 0 until cols) {
                val x = 180 + (2 * col + 1 - cols) * 348 / (2 * cols)
                icon(x, 74 + 554 * row / rows, 23) { _,_ -> 0xffffff }
            }
            val grid = Screenshot(pixels).suggest()!!.grid
            assertEquals(listOf(cols,rows), listOf(grid.columns,grid.rows))
        }
    }

    @Test fun randomNoiseDoesNotProduceAGrid() {
        val random = kotlin.random.Random(25)
        assertNull(Screenshot(IntArray(pixels.size) { random.nextInt() }).suggest())
    }

    @Test fun noGrid() {
        assertNull(Screenshot(pixels).suggest())
    }
}
