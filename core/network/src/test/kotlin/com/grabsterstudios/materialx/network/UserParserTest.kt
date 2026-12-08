package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Verification
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserParserTest {

    /** The 2025+ user shape: no `legacy`, counts and links in their own objects (synthetic values). */
    private val modern = """
        {"__typename":"User","rest_id":"42","is_blue_verified":true,
         "core":{"created_at":"Mon Nov 14 17:21:02 +0000 2016","name":"Test User","screen_name":"tester"},
         "avatar":{"image_url":"https://pbs.twimg.com/profile_images/1/a_normal.jpg"},
         "banner":{"image_url":"https://pbs.twimg.com/profile_banners/42/1"},
         "profile_bio":{"description":"Hello https://t.co/abc","entities":{
            "description":{"urls":[{"url":"https://t.co/abc","expanded_url":"https://example.com/page"}]},
            "url":{"urls":[{"url":"https://t.co/xyz","expanded_url":"https://example.org"}]}}},
         "location":{"location":"Somewhere"},
         "relationship_counts":{"followers":1551,"following":102},
         "tweet_counts":{"tweets":17350},
         "relationship_perspectives":{"following":true,"followed_by":false},
         "privacy":{"protected":false},
         "verification":{"verified":false}}
    """.trimIndent()

    @Test fun parsesModernUser() {
        val u = TimelineParser.parseUser(Json.parseToJsonElement(modern).jsonObject)!!
        assertEquals("tester", u.handle)
        assertEquals(1551L, u.followersCount)
        assertEquals(102L, u.followingCount)
        assertEquals(17350L, u.postsCount)
        assertEquals("https://pbs.twimg.com/profile_banners/42/1", u.bannerUrl)
        assertEquals("Hello https://example.com/page", u.bio)
        assertEquals("https://example.org", u.url)
        assertEquals(Verification.Blue, u.verification)
        assertTrue(u.following)
        assertTrue(u.avatarUrl!!.contains("_400x400."))
    }

    @Test fun parsesLegacyUser() {
        val legacy = """
            {"rest_id":"7","legacy":{"screen_name":"old","name":"Old","followers_count":5,"friends_count":6,
             "statuses_count":7,"profile_banner_url":"b","verified_type":"Business","description":"bio"}}
        """.trimIndent()
        val u = TimelineParser.parseUser(Json.parseToJsonElement(legacy).jsonObject)!!
        assertEquals(5L, u.followersCount)
        assertEquals(6L, u.followingCount)
        assertEquals(Verification.Business, u.verification)
        assertEquals("b", u.bannerUrl)
    }

    @Test fun emptyBannerMeansNoBanner() {
        val json = modern.replace("\"image_url\":\"https://pbs.twimg.com/profile_banners/42/1\"", "\"image_url\":\"\"")
        val u = TimelineParser.parseUser(Json.parseToJsonElement(json).jsonObject)!!
        assertEquals(null, u.bannerUrl)
    }
}
