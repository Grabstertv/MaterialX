package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaSizing
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.VideoVariant
import com.grabsterstudios.materialx.model.XLink
import com.grabsterstudios.materialx.model.XLinks
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class MediaPhase3Test {
    private val v270 = VideoVariant.of("https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/480x270/a.mp4?tag=12", 256_000)
    private val v720 = VideoVariant.of("https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/1280x720/b.mp4?tag=12", 2_176_000)
    private val v1080 = VideoVariant.of("https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/1920x1080/c.mp4?tag=12", 10_368_000)

    @Test fun variantSizeFromPath() {
        assertEquals(1280, v720.width)
        assertEquals(720, v720.height)
        assertEquals(0, VideoVariant.of("https://video.twimg.com/tweet_video/abc.mp4", 0).width)
    }

    @Test fun picksSmallestThatFillsTheScreen() {
        val all = listOf(v270, v720, v1080)
        assertEquals(v720, VideoVariant.forScreen(all, 1080, 2520))
        assertEquals(v1080, VideoVariant.forScreen(all, 2256, 2504))
        assertEquals(v270, VideoVariant.forScreen(all, 480, 800))
        assertNull(VideoVariant.forScreen(emptyList(), 1080, 2520))
    }

    @Test fun parserKeepsHlsAndEveryMp4() {
        val json = """{"type":"video","media_url_https":"https://pbs.twimg.com/ext_tw_video_thumb/1/pu/img/x.jpg",
            "original_info":{"width":1920,"height":1080},
            "video_info":{"duration_millis":12000,"variants":[
              {"content_type":"application/x-mpegURL","url":"https://video.twimg.com/ext_tw_video/1/pu/pl/p.m3u8?tag=12"},
              {"bitrate":2176000,"content_type":"video/mp4","url":"${v720.url}"},
              {"bitrate":256000,"content_type":"video/mp4","url":"${v270.url}"}]}}"""
        val m = TimelineParser.parseMedia(Json.parseToJsonElement(json).jsonObject)
        assertEquals("https://video.twimg.com/ext_tw_video/1/pu/pl/p.m3u8?tag=12", m.hlsUrl)
        assertEquals(listOf(v270, v720), m.variants)
        assertEquals(v720.url, m.videoUrl)
    }

    @Test fun uncroppedHeightFollowsTallestAndCaps() {
        assertEquals(200f, MediaSizing.height(400f, listOf(2f, null), 1000f), 0.01f)
        assertEquals(800f, MediaSizing.height(400f, listOf(2f, 0.5f), 800f), 0.01f)
        assertEquals(225f, MediaSizing.height(400f, listOf(null), 1000f), 0.01f)
        val photo = Media(MediaType.Photo, "u", "p", 300, 600)
        assertEquals(0.5f, MediaSizing.ratio(photo)!!, 0.0001f)
    }

    @Test fun linksRouteToNativeScreens() {
        assertEquals(XLink.Post("123"), XLinks.parse("https://x.com/someone/status/123?s=20"))
        assertEquals(XLink.Post("123"), XLinks.parse("https://mobile.twitter.com/someone/status/123/photo/1"))
        assertEquals(XLink.Post("9"), XLinks.parse("https://x.com/i/web/status/9"))
        assertEquals(XLink.Post("9"), XLinks.parse("https://fixupx.com/a/status/9"))
        assertEquals(XLink.Profile("Someone_1"), XLinks.parse("https://twitter.com/Someone_1?ref_src=x"))
        assertEquals(XLink.Search("material you"), XLinks.parse("https://x.com/search?q=material%20you&src=typed"))
        assertEquals(XLink.Search("#android"), XLinks.parse("https://x.com/hashtag/android"))
        assertEquals(XLink.Community("55"), XLinks.parse("https://x.com/i/communities/55"))
        assertEquals(XLink.Home, XLinks.parse("https://x.com/"))
        assertEquals(XLink.Notifications, XLinks.parse("https://x.com/notifications"))
        assertEquals(XLink.Web("https://x.com/settings/account"), XLinks.parse("https://x.com/settings/account"))
        assertEquals(XLink.Web("https://x.com/someone/likes"), XLinks.parse("https://www.x.com/someone/likes"))
        assertNull(XLinks.parse("https://example.com/a/status/1"))
    }
}
