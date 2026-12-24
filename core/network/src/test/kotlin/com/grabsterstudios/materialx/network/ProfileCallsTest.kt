package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Post
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 12: editing, pins, highlights and known followers (synthetic values). */
class ProfileCallsTest {
    private fun obj(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun post(control: String, legacy: String = "", id: String = "5"): Post = TimelineParser.parsePost(obj(
        """{"__typename":"Tweet","rest_id":"$id","edit_control":$control,
            "core":{"user_results":{"result":{"__typename":"User","rest_id":"1","core":{"name":"A","screen_name":"a"}}}},
            "legacy":{"full_text":"hi"$legacy}}""",
    ))!!

    private val open = """{"edit_tweet_ids":["5"],"editable_until_msecs":"2000","is_edit_eligible":true,"edits_remaining":"5"}"""

    @Test fun editableOnlyWhileXSaysSo() {
        val p = post(open)
        assertEquals(2000L, p.editableUntilMs)
        assertTrue(p.canEdit(1999)); assertFalse(p.canEdit(2000))
        assertNull(post(open.replace("true", "false")).editableUntilMs)
        assertNull(post(open.replace("\"5\"}", "\"0\"}")).editableUntilMs)
    }

    @Test fun anEditedPostIsEditableInItsNewestVersionOnly() {
        val c = """{"initial_tweet_id":"5","edit_control_initial":${open.replace("[\"5\"]", "[\"5\",\"6\"]")}}"""
        assertEquals(2000L, post(c, id = "6").editableUntilMs)
        assertNull(post(c, id = "5").editableUntilMs)
    }

    @Test fun repliesAreNotEdited() = assertFalse(post(open, ""","in_reply_to_status_id_str":"3"""").canEdit(1))

    @Test fun pinsAndHighlightsOfAUser() {
        val u = TimelineParser.parseUser(obj(
            """{"rest_id":"1","core":{"name":"A","screen_name":"a"},"legacy":{"pinned_tweet_ids_str":["77"]},
                "highlights_info":{"can_highlight_tweets":true,"highlighted_tweets":"3"}}""",
        ))!!
        assertEquals(listOf("77"), u.pinnedIds)
        assertTrue(u.canHighlight)
        assertEquals(3L, u.highlightsCount)
    }

    @Test fun knownFollowersCountsEveryone() {
        val k = ProfileWire.parseKnown(obj("""{"users":[{"id_str":"1","screen_name":"a","name":"A"},{"name":"broken"}],"total_count":14}"""))
        assertEquals(listOf("a"), k.users.map { it.handle })
        assertEquals(14, k.total)
        assertEquals(0, ProfileWire.parseKnown(obj("{}")).total)
    }

    @Test fun profileTimelineVars() {
        val v = ProfileWire.timeline("9", "c1")
        assertEquals("9", v["userId"]!!.jsonPrimitive.content)
        assertEquals("c1", v["cursor"]!!.jsonPrimitive.content)
        assertNull(ProfileWire.timeline("9", null)["cursor"])
    }
}
