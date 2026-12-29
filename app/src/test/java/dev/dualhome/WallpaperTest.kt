package dev.dualhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTest {
    @Test fun wallpaperIsVisibleOnlyOnDecoyHome() {
        assertTrue(usesHomeWallpaper(Mode.Decoy, null))
        assertFalse(usesHomeWallpaper(Mode.Locked, null))
        assertFalse(usesHomeWallpaper(Mode.Primary, null))
        for (shortcut in Shortcut.entries) {
            assertFalse(usesHomeWallpaper(Mode.Decoy, shortcut))
        }
    }
}
