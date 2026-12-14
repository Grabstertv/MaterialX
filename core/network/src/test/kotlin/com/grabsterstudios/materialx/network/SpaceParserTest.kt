package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.SpaceParticipant
import com.grabsterstudios.materialx.model.SpaceState
import com.grabsterstudios.materialx.model.XLink
import com.grabsterstudios.materialx.model.XLinks
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spaces (D72): AudioSpaceById, the stream status, the post card, search and the Spaces bar. */
class SpaceParserTest {
    private fun obj(s: String) = Json.parseToJsonElement(s).jsonObject

    private val live = obj(
        """
        {"audioSpace":{"metadata":{"rest_id":"1YqKDgqXvWEJV","state":"Running","title":"Launch talk",
          "media_key":"28_1999","created_at":1734000000000,"started_at":1734000100000,
          "is_space_available_for_replay":true,"total_live_listeners":1234,"total_participated":2000,
          "creator_results":{"result":{"__typename":"User","rest_id":"11","core":{"screen_name":"nasa","name":"NASA"},
            "avatar":{"image_url":"https://pbs.twimg.com/profile_images/1/a_normal.jpg"}}}},
         "participants":{"total":1240,
          "admins":[{"periscope_user_id":"p1","twitter_screen_name":"nasa","display_name":"NASA","avatar_url":"https://pbs.twimg.com/profile_images/1/a_normal.jpg","is_verified":true,"user_results":{"rest_id":"11"}},
                    {"twitter_screen_name":"cohost","display_name":"Co Host","user_results":{"rest_id":"12"}}],
          "speakers":[{"twitter_screen_name":"spk","display_name":"Speaker","is_muted_by_guest":true,"user_results":{"rest_id":"13"}}],
          "listeners":[{"twitter_screen_name":"ear","display_name":"Listener","user_results":{"rest_id":"14"}}]}}}
        """,
    )

    @Test fun liveSpaceWithRoles() {
        val s = SpaceParser.space(live)!!
        assertEquals("1YqKDgqXvWEJV", s.id)
        assertEquals("Launch talk", s.title)
        assertEquals(SpaceState.Live, s.state)
        assertEquals("28_1999", s.mediaKey)
        assertEquals(1234, s.listenerCount)
        assertTrue(s.playable)
        assertEquals("nasa", s.host?.handle)
        val roles = s.participants.associate { it.user.handle to it.role }
        assertEquals(SpaceParticipant.Role.Host, roles["nasa"])
        assertEquals(SpaceParticipant.Role.Cohost, roles["cohost"])
        assertEquals(SpaceParticipant.Role.Speaker, roles["spk"])
        assertEquals(SpaceParticipant.Role.Listener, roles["ear"])
        assertTrue(s.participants.single { it.user.handle == "spk" }.muted)
    }

    @Test fun endedWithoutReplayIsNotPlayable() {
        val ended = obj("""{"audioSpace":{"metadata":{"rest_id":"1","state":"Ended","media_key":"k","is_space_available_for_replay":false,"title":""}}}""")
        val s = SpaceParser.space(ended)!!
        assertEquals(SpaceState.Ended, s.state)
        assertFalse(s.playable)
        assertEquals("Space", s.title)
    }

    @Test fun unknownSpaceIsNull() {
        assertNull(SpaceParser.space(obj("""{"audioSpace":{}}""")))
    }

    @Test fun streamPrefersTheNoRedirectUrl() {
        val st = SpaceParser.stream(obj("""{"source":{"location":"https://a/master.m3u8?type=live","noRedirectPlaybackUrl":"https://b/playlist.m3u8?type=live","status":"LIVE_PUBLIC","streamType":"HLS"}}"""))!!
        assertEquals("https://b/playlist.m3u8?type=live", st.url)
        assertTrue(st.live)
        val replay = SpaceParser.stream(obj("""{"source":{"location":"https://a/master.m3u8?type=replay"}}"""))!!
        assertFalse(replay.live)
    }

    @Test fun searchAndBarIds() {
        val search = obj(
            """{"search_by_raw_query":{"audio_spaces_grouped_by_section":{"sections":[
               {"name":"Live","destination":"x","items":[{"space":{"rest_id":"A"}},{"space":{"rest_id":"B"}}]},
               {"name":"Top","items":[{"space":{"rest_id":"A"}}]}]}}}""",
        )
        assertEquals(listOf("A", "B"), SpaceParser.searchIds(search))
        val bar = Json.parseToJsonElement("""{"threads":[{"live_content":{"audiospace":{"broadcast_id":"Z1"}}}],"hydrated_threads":[{"x":{"broadcast_id":"Z2"}}]}""")
        assertEquals(listOf("Z1", "Z2"), SpaceParser.fleetlineIds(bar))
        assertEquals(emptyList<String>(), SpaceParser.fleetlineIds(Json.parseToJsonElement("""{"threads":[]}""")))
    }

    @Test fun spaceCardsAndLinks() {
        val card = obj("""{"legacy":{"name":"3691233323:audiospace","binding_values":[{"key":"id","value":{"string_value":"1Abc"}}]}}""")
        assertEquals("1Abc", TimelineParser.spaceIdOf(card))
        val link = obj("""{"legacy":{"name":"summary","binding_values":[{"key":"card_url","value":{"string_value":"https://x.com/i/spaces/1Xyz"}}]}}""")
        assertEquals("1Xyz", TimelineParser.spaceIdOf(link))
        assertEquals(XLink.SpaceLink("1YqKDgqXvWEJV"), XLinks.parse("https://x.com/i/spaces/1YqKDgqXvWEJV"))
        assertEquals(XLink.SpaceLink("1YqKDgqXvWEJV"), XLinks.parse("https://twitter.com/i/spaces/1YqKDgqXvWEJV/peek"))
        assertTrue(XLinks.parse("https://x.com/i/spaces/start") is XLink.Web)
    }
}
