package com.grabsterstudios.materialx.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSizesTest {
    private val photo = "https://pbs.twimg.com/media/P1.jpg?name=small"

    private fun name(px: Int, saver: Boolean = false) = ImageSizes.pick(photo, px, saver).substringAfter("name=")

    @Test fun `the smallest size that still looks sharp`() {
        assertEquals("small", name(500))
        assertEquals("small", name(780))
        assertEquals("medium", name(800))
        assertEquals("medium", name(1380))
        assertEquals("large", name(1400))
        assertEquals("large", name(5000))
    }

    @Test fun `data saver stays small`() = assertEquals("small", name(2000, saver = true))

    @Test fun `only X photos have sizes`() {
        for (url in listOf(
            "https://pbs.twimg.com/profile_images/1/a_200x200.jpg",
            "https://pbs.twimg.com/card_img/1/c?format=jpg&name=600x314",
            "https://pbs.twimg.com/media/P1.jpg?name=orig",
            "https://example.com/a.jpg?name=small",
        )) {
            assertFalse(url, ImageSizes.hasSizes(url))
            assertEquals(url, ImageSizes.pick(url, 2000, false))
        }
        assertEquals("https://pbs.twimg.com/media/a?name=large&format=jpg", ImageSizes.pick("https://pbs.twimg.com/media/a?name=small&format=jpg", 2000, false))
    }

    @Test fun `a cropped tall photo needs more than its cell`() {
        // 900 wide cell, 9:16 photo: 900 px of width means 1600 px of height.
        assertEquals(1600, ImageSizes.longestSide(900, 700, 1080, 1920))
        assertEquals(900, ImageSizes.longestSide(900, 700, 0, 0))
    }

    @Test fun `ranks sizes`() {
        assertTrue(ImageSizes.rank("$photo") < ImageSizes.rank(photo.replace("small", "large")))
        assertEquals(-1, ImageSizes.rank("https://pbs.twimg.com/media/P1.jpg?name=orig"))
    }
}
