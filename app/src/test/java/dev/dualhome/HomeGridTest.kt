package dev.dualhome

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeGridTest {
    @Test fun allSizesPreserveEveryShortcutAndRoundTrip() {
        var grid = HomeGrid.default
        for (width in 6 downTo 4) for (height in 7 downTo 5) for (dock in 6 downTo 4) {
            grid = grid.resize(width, height, dock)
            grid = grid.swap(grid.cells.indexOf(Shortcut.Phone), width - 1)
                .swap(grid.cells.indexOf(Shortcut.Chrome), grid.cells.lastIndex)
            assertEquals(Shortcut.entries.toSet(), grid.cells.filterNotNull().toSet())
            assertEquals(grid, HomeGrid.decode(grid.encode()))
        }
    }

    @Test fun invalidPreferencesFallBack() {
        val grid = HomeGrid.default
        assertEquals(grid, HomeGrid.decode(grid.encode().replace("Camera", "Phone")))
        assertEquals(grid, HomeGrid.decode("invalid"))
    }
}
