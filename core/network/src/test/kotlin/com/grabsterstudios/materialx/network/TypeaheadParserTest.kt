package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Verification
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeaheadParserTest {

    private fun parse(s: String) = TimelineParser.parseTypeahead(Json.parseToJsonElement(s).jsonObject)

    @Test
    fun usersFromLegacyObjects() {
        val t = parse(
            """{"num_results":2,"users":[
                {"id_str":"1","name":"Jo","screen_name":"jo","profile_image_url_https":"https://pbs.twimg.com/a_normal.jpg","ext_is_blue_verified":true},
                {"id":2,"name":"Org","screen_name":"org","verified_type":"Business"},
                {"name":"no id"}
            ],"topics":[],"hashtags":[]}""",
        )
        assertEquals(listOf("jo", "org"), t.users.map { it.handle })
        assertEquals("https://pbs.twimg.com/a_400x400.jpg", t.users[0].avatarUrl)
        assertEquals(Verification.Blue, t.users[0].verification)
        assertEquals(Verification.Business, t.users[1].verification)
    }

    @Test
    fun hashtagsFromTopicsAndHashtags() {
        val t = parse(
            """{"topics":[{"topic":"#Android"},{"topic":"android news"},{"topic":"#android"}],
                "hashtags":[{"hashtag":"#Kotlin"}]}""",
        )
        assertEquals(listOf("#Kotlin", "#Android"), t.hashtags)
        assertEquals(0, t.users.size)
    }
}
