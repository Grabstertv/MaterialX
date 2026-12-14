package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.offline.OfflineKeys
import com.grabsterstudios.materialx.model.LinkCard
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.VideoVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineKeysTest {
    private val nasa = User("1", "NASA", "NASA", avatarUrl = "https://pbs.twimg.com/profile_images/9/abc_400x400.jpg")
    private val photo = Media(MediaType.Photo, "https://pbs.twimg.com/media/P1.jpg?name=orig", "https://pbs.twimg.com/media/P1.jpg?name=small", 100, 100, altText = "A rocket")
    private val video = Media(
        MediaType.Video, "https://pbs.twimg.com/ext_tw_video_thumb/5/pu/img/T.jpg", "https://pbs.twimg.com/ext_tw_video_thumb/5/pu/img/T.jpg?name=small", 1280, 720,
        variants = listOf(
            VideoVariant.of("https://video.twimg.com/ext_tw_video/5/pu/vid/avc1/480x270/a.mp4?tag=12", 832000),
            VideoVariant.of("https://video.twimg.com/ext_tw_video/5/pu/vid/avc1/1280x720/b.mp4?tag=12", 2176000),
        ),
    )

    @Test fun samePictureAtAnySizeIsOneKey() {
        assertEquals(OfflineKeys.key(photo.url), OfflineKeys.key(photo.previewUrl))
        assertEquals("pbs.twimg.com/media/P1.jpg", OfflineKeys.key(photo.url))
        assertEquals(
            OfflineKeys.key("https://pbs.twimg.com/profile_images/9/abc_200x200.jpg"),
            OfflineKeys.key("https://pbs.twimg.com/profile_images/9/abc_400x400.jpg"),
        )
        assertEquals(OfflineKeys.key("https://pbs.twimg.com/profile_images/9/abc_normal.png"), "pbs.twimg.com/profile_images/9/abc.png")
    }

    @Test fun fileNamesAreStableAndTyped() {
        val name = OfflineKeys.fileName(OfflineKeys.key(photo.url))
        assertEquals(name, OfflineKeys.fileName(OfflineKeys.key(photo.previewUrl)))
        assertTrue(name.endsWith(".jpg"))
        assertTrue(OfflineKeys.fileName(OfflineKeys.videoKey(video.url)).endsWith(".mp4"))
        assertNotEquals(OfflineKeys.fileName(OfflineKeys.key(video.url)), OfflineKeys.fileName(OfflineKeys.videoKey(video.url)))
    }

    @Test fun wantedCoversAvatarsPicturesVideosAndQuotes() {
        val quoted = Post("2", User("3", "jane", "Jane", avatarUrl = "https://pbs.twimg.com/profile_images/7/j_normal.jpg"), "quoted", "", media = listOf(photo))
        val post = Post(
            "1", nasa, "Launch", "", media = listOf(video), quoted = quoted,
            card = LinkCard("https://t.co/x", "Title", null, "nasa.gov", "https://pbs.twimg.com/card_img/1/c?format=jpg&name=600x314", false),
        )
        val wants = OfflineKeys.wanted(post, 900, 2000)
        val downloads = wants.map { it.download }
        assertTrue("https://pbs.twimg.com/profile_images/9/abc_400x400.jpg" in downloads)
        assertTrue("https://pbs.twimg.com/profile_images/7/j_400x400.jpg" in downloads)
        assertTrue("https://pbs.twimg.com/ext_tw_video_thumb/5/pu/img/T.jpg?name=large" in downloads)
        assertTrue("https://pbs.twimg.com/media/P1.jpg?name=large" in downloads)
        // The video that fits a 900 px wide screen, not the largest.
        assertEquals("https://video.twimg.com/ext_tw_video/5/pu/vid/avc1/1280x720/b.mp4?tag=12", wants.single { it.video }.download)
        assertTrue(wants.any { it.key == "pbs.twimg.com/card_img/1/c" })
        assertEquals(wants.size, wants.map { it.key }.toSet().size)
    }

    @Test fun hlsOnlyVideosKeepJustTheirPicture() {
        val hlsOnly = video.copy(variants = emptyList(), videoUrl = "https://video.twimg.com/x/pl/p.m3u8")
        val wants = OfflineKeys.wanted(Post("1", nasa, "", "", media = listOf(hlsOnly)), 900, 2000)
        assertTrue(wants.none { it.video })
    }

    @Test fun searchTextHasWordsPeopleQuotesAndAltText() {
        val quoted = Post("2", User("3", "jane", "Jane Doe"), "Moon base", "")
        val text = OfflineKeys.searchText(Post("1", nasa, "Launch day", "", media = listOf(photo), quoted = quoted))
        listOf("Launch day", "NASA", "Moon base", "jane", "Jane Doe", "A rocket").forEach { assertTrue(it, it in text) }
    }

    @Test fun typedSearchBecomesSafePrefixMatch() {
        assertEquals("nas* launch*", OfflineKeys.ftsQuery("  nas   launch "))
        assertEquals("from* x* or*", OfflineKeys.ftsQuery("\"from:x\" OR*"))
        assertEquals("nasa*", OfflineKeys.ftsQuery("@NASA"))
        assertEquals("宇宙*", OfflineKeys.ftsQuery("#宇宙"))
        assertNull(OfflineKeys.ftsQuery(" -*\"() "))
    }
}
