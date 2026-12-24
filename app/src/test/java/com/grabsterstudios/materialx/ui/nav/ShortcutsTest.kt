package com.grabsterstudios.materialx.ui.nav

import android.view.KeyEvent
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortcutsTest {
    private var time = 0L
    private val keys = ShortcutKeys { time }
    private fun press(code: Int, shift: Boolean = false, chorded: Boolean = false) = keys.press(code, shift, chorded)

    @Test fun `single keys`() {
        assertEquals(Shortcut.Next, press(KeyEvent.KEYCODE_J))
        assertEquals(Shortcut.Like, press(KeyEvent.KEYCODE_L))
        assertEquals(Shortcut.Search, press(KeyEvent.KEYCODE_SLASH))
        assertEquals(Shortcut.Help, press(KeyEvent.KEYCODE_SLASH, shift = true))
        assertEquals(Shortcut.NewPost, press(KeyEvent.KEYCODE_N))
        assertNull(press(KeyEvent.KEYCODE_Q))
    }

    @Test fun `system and editing chords are left alone`() {
        assertNull(press(KeyEvent.KEYCODE_L, chorded = true))
        press(KeyEvent.KEYCODE_G)
        assertNull(press(KeyEvent.KEYCODE_H, chorded = true))
    }

    @Test fun `G waits a moment for the place`() {
        assertNull(press(KeyEvent.KEYCODE_G))
        time += 1000
        assertEquals(Shortcut.Notifications, press(KeyEvent.KEYCODE_N))
        assertEquals("used up", Shortcut.NewPost, press(KeyEvent.KEYCODE_N))
        press(KeyEvent.KEYCODE_G)
        time += 2000
        assertEquals("too late", Shortcut.NewPost, press(KeyEvent.KEYCODE_N))
    }

    private fun post(id: String) = Post(id, User("u$id", "h$id", "n"), "t", "")
    private val items = listOf(
        TimelineItem.PostItem("a", post("1")),
        TimelineItem.Trend("t", "x", null, null),
        TimelineItem.Thread("b", listOf(post("2"), post("3"))),
        TimelineItem.PostItem("c", post("9").copy(repostOf = post("4"))),
    )

    @Test fun `moves over posts only`() {
        assertEquals(0, nextPost(items, null, 0, true))
        assertEquals("starts at what's on screen", 2, nextPost(items, null, 1, true))
        assertEquals(2, nextPost(items, "1", 0, true))
        assertEquals("a chain is one stop, on its last post", 3, nextPost(items, "3", 0, true))
        assertEquals("a repost is its original", 2, nextPost(items, "4", 0, false))
        assertNull(nextPost(items, "4", 0, true))
        assertNull(nextPost(items, "1", 0, false))
        assertEquals("the post is gone: from the screen", 2, nextPost(items, "gone", 2, true))
        assertNull(nextPost(emptyList(), null, 0, true))
    }
}
