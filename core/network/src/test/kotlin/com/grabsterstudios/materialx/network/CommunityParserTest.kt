package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic Community shapes matching X's CommunityByRestId / TimelineCommunity responses. */
class CommunityParserTest {

    private val community = """
        {"__typename":"Community","rest_id":"1500","name":"Compose Devs","description":"All things Compose",
         "member_count":12345,"is_member":true,"role":"Member","join_policy":"Open","created_at":1650000000000,
         "custom_banner_media":{"media_info":{"original_img_url":"https://pbs.twimg.com/community_banner_img/1/a.jpg"}},
         "members_facepile_results":[{"result":{"__typename":"User","avatar":{"image_url":"https://pbs.twimg.com/p/1.jpg"}}},
                                     {"result":{"__typename":"User","legacy":{"profile_image_url_https":"https://pbs.twimg.com/p/2.jpg"}}}],
         "rules":[{"rest_id":"1","name":"Be kind","description":"No harassment"},{"rest_id":"2","name":"Stay on topic"}],
         "primary_community_topic":{"topic_name":"Technology"}}
    """.trimIndent()

    @Test fun parsesCommunity() {
        val c = TimelineParser.parseCommunity(Json.parseToJsonElement(community).jsonObject)!!
        assertEquals("1500", c.id)
        assertEquals("Compose Devs", c.name)
        assertEquals(12345L, c.memberCount)
        assertTrue(c.isMember)
        assertTrue(c.isOpen)
        assertFalse(c.isModerator)
        assertEquals("https://pbs.twimg.com/community_banner_img/1/a.jpg", c.bannerUrl)
        assertEquals(listOf("https://pbs.twimg.com/p/1.jpg", "https://pbs.twimg.com/p/2.jpg"), c.facepile)
        assertEquals(2, c.rules.size)
        assertNull(c.rules[1].description)
        assertEquals("Technology", c.topic)
        assertEquals(1650000000000L, c.createdAtMs)
    }

    @Test fun restrictedNonMember() {
        val raw = """{"__typename":"Community","rest_id":"9","name":"Closed","role":"NonMember","is_member":false,
            "join_policy":"RestrictedJoinRequestsRequireModeratorApproval",
            "default_banner_media":{"media_info":{"original_img_url":"https://pbs.twimg.com/default.jpg"}}}"""
        val c = TimelineParser.parseCommunity(Json.parseToJsonElement(raw).jsonObject)!!
        assertFalse(c.isMember)
        assertFalse(c.isOpen)
        assertEquals("https://pbs.twimg.com/default.jpg", c.bannerUrl)
    }

    @Test fun unavailableIsNull() {
        val raw = """{"__typename":"CommunityUnavailable","rest_id":"9"}"""
        assertNull(TimelineParser.parseCommunity(Json.parseToJsonElement(raw).jsonObject))
    }

    @Test fun timelineCommunityEntry() {
        val raw = """{"data":{"viewer":{"explore_communities_timeline":{"timeline":{"instructions":[{"type":"TimelineAddEntries","entries":[
            {"entryId":"community-1500","sortIndex":"1","content":{"entryType":"TimelineTimelineItem","__typename":"TimelineTimelineItem",
              "itemContent":{"itemType":"TimelineCommunity","__typename":"TimelineCommunity","community_results":{"result":$community}}}},
            {"entryId":"cursor-bottom-1","sortIndex":"0","content":{"entryType":"TimelineTimelineCursor","cursorType":"Bottom","value":"NEXT"}}
        ]}]}}}}}"""
        val page = TimelineParser.parse(Json.parseToJsonElement(raw).jsonObject)
        val item = page.items.single() as TimelineItem.CommunityItem
        assertEquals("Compose Devs", item.community.name)
        assertEquals("NEXT", page.bottomCursor)
    }

    @Test fun chunkMapIncludesUnnamedChunks() {
        val html = """<script>n.u=e=>""+({123:"bundle.Communities",456:"ondemand.s"}[e]||e)+"."+{123:"0123456789abcdef",456:"fedcba9876543210",30518:"ddd6be66568f6ba3"}[e]+"a.js"</script>"""
        val map = WebConfigDiscovery.parseChunkMap(html)
        val base = WebConfigDiscovery.CHUNK_BASE
        assertEquals("${base}bundle.Communities.0123456789abcdefa.js", map["bundle.Communities"])
        assertEquals("${base}ondemand.s.fedcba9876543210a.js", map["ondemand.s"])
        assertEquals("${base}30518.ddd6be66568f6ba3a.js", map["30518"])
    }

    @Test fun keywordsSkipGenericWordsAndStem() {
        assertEquals(listOf("communi"), WebConfigDiscovery.keywordsFor("CommunitiesMainPageTimeline"))
        assertEquals(listOf("communi", "tweets"), WebConfigDiscovery.keywordsFor("CommunityTweetsTimeline"))
        assertEquals(listOf("home", "latest"), WebConfigDiscovery.keywordsFor("HomeLatestTimeline"))
    }
}
