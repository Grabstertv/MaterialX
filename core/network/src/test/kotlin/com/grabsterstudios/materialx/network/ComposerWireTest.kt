package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.ReplyControl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Test

/** D62: what goes to X for polls, scheduling and who can reply, and reading scheduled posts back. */
class ComposerWireTest {
    @Test fun pollCardDataLikeXsComposer() {
        val card = XRepository.pollCardData(listOf("Yes", "No", "Maybe"), 1440)
        assertEquals("poll3choice_text_only", card["twitter:card"]!!.jsonPrimitive.content)
        assertEquals("1", card["twitter:api:api:endpoint"]!!.jsonPrimitive.content)
        assertEquals(1440L, card["twitter:long:duration_minutes"]!!.jsonPrimitive.long)
        assertEquals("Maybe", card["twitter:string:choice3_label"]!!.jsonPrimitive.content)
    }

    @Test fun scheduleVarsUseSecondsAndTheTextAsWritten() {
        val v = XRepository.scheduleVars("hello", listOf("1", "2"), 1_700_000_000_999)
        assertEquals(1_700_000_000L, v["execute_at"]!!.jsonPrimitive.long)
        val req = v["post_tweet_request"]!!.jsonObject
        assertEquals("hello", req["status"]!!.jsonPrimitive.content)
        assertEquals(listOf("1", "2"), req["media_ids"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test fun replyControlWireNames() {
        assertEquals(null, ReplyControl.Everyone.wire)
        assertEquals("Community", ReplyControl.Following.wire)
        assertEquals("ByInvitation", ReplyControl.Mentioned.wire)
        assertEquals(ReplyControl.Verified, ReplyControl.fromWire("Verified"))
        assertEquals(ReplyControl.Everyone, ReplyControl.fromWire("Subscribers"))
        assertEquals(ReplyControl.Everyone, ReplyControl.fromWire(null))
    }

    @Test fun scheduledPostsReadInSecondsOrMillisSoonestFirst() {
        val data = Json.parseToJsonElement(
            """{"viewer":{"scheduled_tweet_list":[
              {"rest_id":"2","scheduling_info":{"execute_at":1800000000000,"state":"Scheduled"},
               "tweet_create_request":{"type":"PostTweetRequest","status":"later","media_ids":["9"]},
               "media_entities":[{"media_key":"3_9","media_info":{"__typename":"ApiImage","original_img_url":"https://pbs.twimg.com/media/a.jpg"}}]},
              {"rest_id":"1","scheduling_info":{"execute_at":1700000000},
               "tweet_create_request":{"status":"sooner","media_ids":[]}}
            ]}}""",
        ).jsonObject
        val list = TimelineParser.parseScheduled(data)
        assertEquals(listOf("1", "2"), list.map { it.id })
        assertEquals(1_700_000_000_000L, list[0].executeAt)
        assertEquals(1_800_000_000_000L, list[1].executeAt)
        assertEquals("later", list[1].text)
        assertEquals(listOf("9"), list[1].mediaIds)
        assertEquals(listOf("https://pbs.twimg.com/media/a.jpg"), list[1].mediaUrls)
    }
}
