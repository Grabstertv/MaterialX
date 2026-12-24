package com.grabsterstudios.materialx.ui.timeline

import com.grabsterstudios.materialx.data.PhotoSizes
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.PhotoQuality
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreloadTest {
    private fun post(id: String, photos: Int = 1, sensitive: Boolean = false) = Post(
        id, User("u", "h", "n"), "t", "", sensitive = sensitive,
        media = (1..photos).map { Media(MediaType.Photo, "o$id-$it", "$id-$it", 10, 10) },
    )
    private fun item(p: Post) = TimelineItem.PostItem("k${p.id}", p)
    private val items = listOf(item(post("a")), item(post("b", 4)), item(post("c", sensitive = true)), item(post("d", 0)), item(post("e")), item(post("f")))
    private fun ahead(from: Int, down: Boolean, n: Int, collapsed: Set<String> = emptySet()) = picturesAhead(items, from, down, n, collapsed).map { it.previewUrl }

    @Test fun `next posts, nearest first`() {
        assertEquals(listOf("b-1", "b-2", "e-1"), ahead(0, true, 4))
        assertEquals(listOf("e-1", "b-1", "b-2"), ahead(5, false, 4))
        assertEquals(emptyList<String>(), ahead(5, true, 4))
        assertEquals(emptyList<String>(), ahead(-1, true, 4))
    }

    @Test fun `collapsed posts load nothing`() = assertEquals(listOf("e-1"), ahead(0, true, 4, setOf("b")))

    @Test fun `less on mobile data, none on data saver`() {
        assertEquals(4, preloadCount(PhotoQuality.Auto, false))
        assertEquals(2, preloadCount(PhotoQuality.Auto, true))
        assertEquals(0, preloadCount(PhotoQuality.Saver, false))
        assertTrue(PhotoSizes.saver(PhotoQuality.Auto, metered = true))
        assertFalse(PhotoSizes.saver(PhotoQuality.Auto, metered = false))
        assertFalse(PhotoSizes.saver(PhotoQuality.Sharp, metered = true))
        assertTrue(PhotoSizes.saver(PhotoQuality.Saver, metered = false))
    }
}
