package dev.dualhome

import org.junit.Assert.*
import org.junit.Test

class EverydayTest {
    @Test fun revisitingMovesTabToFrontWithoutChangingBookmarks() {
        val state = Everyday()
        state.bookmarks.add(2)
        listOf(0, 1, 0).forEach(state::visit)
        assertEquals(listOf(0, 1), state.tabs.toList())
        assertEquals(listOf(2), state.bookmarks.toList())
    }

    @Test fun sessionsDoNotShareActivity() {
        val first = Everyday()
        first.replies[2] = "Thanks!"
        first.likes[1] = true
        first.visit(2)
        first.bookmarks.add(2)
        val second = Everyday()
        assertTrue(second.replies.isEmpty() && second.likes.isEmpty())
        assertTrue(second.tabs.isEmpty() && second.bookmarks.isEmpty())
    }
}
