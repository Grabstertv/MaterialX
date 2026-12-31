package com.grabsterstudios.materialx.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanReplyTest {
    private fun of(json: String) = TimelineParser.canReply(Json.parseToJsonElement(json).jsonObject)

    @Test fun anOrdinaryPostCanBeAnswered() = assertTrue(of("""{"__typename":"Tweet"}"""))

    @Test fun aLimitedOneCannot() = assertFalse(of("""{"__typename":"TweetWithVisibilityResults","limitedActionResults":{"limited_actions":[{"action":"Reply","prompt":{}}]}}"""))

    @Test fun otherLimitsDontCount() = assertTrue(of("""{"limitedActionResults":{"limited_actions":[{"action":"Embed"}]}}"""))
}
