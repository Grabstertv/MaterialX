package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 9: lists, pins, folders, "Not interested", translations and hidden replies, as x.com sends them. */
class ReadingExtrasTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private val owner = """{"__typename":"User","rest_id":"9","core":{"screen_name":"nasa","name":"NASA"}}"""
    private fun list(id: String, extra: String = "") =
        """{"__typename":"List","id_str":"$id","name":"Space","description":"","member_count":12,"subscriber_count":3,
           "mode":"Private","following":true,"is_member":false,
           "default_banner_media":{"media_info":{"original_img_url":"https://pbs/d.jpg"}},
           "user_results":{"result":$owner}$extra}"""

    private fun tweet(id: String, extra: String = "") =
        """{"__typename":"Tweet","rest_id":"$id","core":{"user_results":{"result":$owner}},
           "legacy":{"full_text":"hola","created_at":"x","lang":"es"}$extra}"""

    @Test fun listItemsParseFromAModule() {
        val data = json("""{"viewer":{"list_management_timeline":{"timeline":{"instructions":[{"type":"TimelineAddEntries","entries":[
            {"entryId":"owned-subscribed-list-module-0","content":{"entryType":"TimelineTimelineModule","items":[
              {"entryId":"owned-subscribed-list-module-0-list-1","item":{"itemContent":{"itemType":"TimelineTwitterList","list":${list("1")}}}}
            ]}}]}]}}}}""")
        val item = TimelineParser.parse(data).items.single() as TimelineItem.ListItem
        assertEquals("1", item.list.id)
        assertEquals("Space", item.list.name)
        assertNull(item.list.description)
        assertTrue(item.list.isPrivate)
        assertTrue(item.list.following)
        assertEquals(12L, item.list.memberCount)
        assertEquals("nasa", item.list.owner?.handle)
        assertEquals("https://pbs/d.jpg", item.list.bannerUrl)
        assertEquals("owned-subscribed-list-module", item.section)
    }

    @Test fun pinnedTimelinesKeepOnlyListsInOrder() {
        val data = json("""{"pinned_timelines":{"pinned_timelines":[
            {"__typename":"ListPinnedTimeline","list":${list("2")}},
            {"__typename":"CommunityPinnedTimeline","community_results":{"result":{}}},
            {"__typename":"ListPinnedTimeline","list":${list("1")}}]}}""")
        val pins = TimelineParser.parsePinnedLists(data)
        assertEquals(listOf("2", "1"), pins.map { it.id })
        assertTrue(pins.all { it.pinned })
    }

    @Test fun bookmarkFolders() {
        val data = json("""{"viewer":{"user_results":{"result":{"__typename":"User","bookmark_collections_slice":{"items":[
            {"id":"f1","name":"Recipes"},{"id":"f2","name":"Art","media":{"media_info":{"original_img_url":"https://pbs/a.jpg"}}}]}}}}}""")
        val folders = TimelineParser.parseBookmarkFolders(data)
        assertEquals(listOf("Recipes", "Art"), folders.map { it.name })
        assertEquals("https://pbs/a.jpg", folders[1].thumbnailUrl)
    }

    @Test fun notInterestedComesFromTheEntrysFeedbackKeys() {
        val data = json("""{"home":{"home_timeline_urt":{
            "instructions":[{"type":"TimelineAddEntries","entries":[
              {"entryId":"tweet-1","content":{"entryType":"TimelineTimelineItem","feedbackInfo":{"feedbackKeys":["a","b"]},
                "itemContent":{"itemType":"TimelineTweet","tweet_results":{"result":${tweet("1")}}}}},
              {"entryId":"tweet-2","content":{"entryType":"TimelineTimelineItem",
                "itemContent":{"itemType":"TimelineTweet","tweet_results":{"result":${tweet("2")}}}}}]}],
            "responseObjects":{"feedbackActions":[
              {"key":"a","value":{"feedbackType":"DontLike","prompt":"Not interested in this post","confirmation":"Thanks.","encodedFeedbackRequest":"ENC","hasUndoAction":true}},
              {"key":"b","value":{"feedbackType":"SeeFewer","prompt":"Show fewer posts from @nasa"}}]}}}}""")
        val posts = TimelineParser.parse(data).items.map { (it as TimelineItem.PostItem).post }
        val action = posts[0].notInterested!!
        assertEquals("Not interested in this post", action.prompt)
        assertEquals("ENC", action.encoded)
        assertTrue(action.hasUndo)
        assertNull(posts[1].notInterested)
    }

    @Test fun inlineGrokTranslationAndHiddenRepliesFlag() {
        val data = json("""{"threaded_conversation_with_injections_v2":{"instructions":[{"type":"TimelineAddEntries","entries":[
            {"entryId":"tweet-1","content":{"entryType":"TimelineTimelineItem","itemContent":{"itemType":"TimelineTweet","hasModeratedReplies":true,
              "tweet_results":{"result":${tweet("1", ""","grok_translated_post_with_availability":{"is_available":true,"data":{"translation":"hello","source_language":"es","localized_source_language":"Spanish"}}""")}}}}}]}]}}""")
        val post = (TimelineParser.parse(data).items.single() as TimelineItem.PostItem).post
        assertTrue(post.hasHiddenReplies)
        assertEquals("hello", post.translation?.text)
        assertEquals("Spanish", post.translation?.sourceName)
    }

    @Test fun listAndPinVariables() {
        val v = ReadingVars.listFields("7", "Space", "", true)
        assertEquals("7", v["listId"]!!.jsonPrimitive.content)
        assertTrue(v["isPrivate"]!!.jsonPrimitive.boolean)
        assertFalse(ReadingVars.listFields(null, "a", "b", false).containsKey("listId"))
        val pin = ReadingVars.pinItem("7")["pinnedTimelineItem"] as JsonObject
        assertEquals("List", pin["pinned_timeline_type"]!!.jsonPrimitive.content)
        assertEquals("7", pin["id"]!!.jsonPrimitive.content)
    }

    @Test fun translationsFromStratoAndGrok() {
        val s = ReadingVars.parseStratoTranslation(json("""{"id_str":"1","translation":"hello","sourceLanguage":"es","localizedSourceLanguage":"Spanish","translationSource":"Google"}"""))!!
        assertEquals("hello", s.text); assertEquals("es", s.sourceLanguage); assertEquals("Google", s.by)
        assertNull(ReadingVars.parseStratoTranslation(json("""{"translation":""}""")))
        val whole = ReadingVars.parseGrokTranslation("""{"result":{"content_type":"POST","text":"hel"}}
            |{"result":{"content_type":"POST","text":"hello there"}}""".trimMargin())
        assertEquals("hello there", whole?.text)
        val pieces = ReadingVars.parseGrokTranslation("""{"result":{"content_type":"POST","text":"hello"}}
            |{"result":{"content_type":"POST","text":" there"}}""".trimMargin())
        assertEquals("hello there", pieces?.text)
        assertNull(ReadingVars.parseGrokTranslation("""{"error":{"code":1,"message":"no"}}"""))
    }

    @Test fun localBookmarkSearchMatchesEveryWord() {
        val post = TimelineParser.parsePost(json(tweet("1")))!!.copy(text = "YouTube ban in 2012 proved disastrous")
        val item = TimelineItem.PostItem("tweet-1", post)
        assertTrue(ReadingVars.matches(item, "youtube 2012"))
        assertTrue(ReadingVars.matches(item, "@nasa"))
        assertFalse(ReadingVars.matches(item, "youtube cats"))
    }

    @Test fun readsWhetherXCanTranslateAPost() {
        assertEquals(false, TimelineParser.parsePost(json(tweet("1", ""","is_translatable":false""")))!!.translatable)
        assertEquals(true, TimelineParser.parsePost(json(tweet("1", ""","is_translatable":true""")))!!.translatable)
        assertNull(TimelineParser.parsePost(json(tweet("1")))!!.translatable)
    }
}
