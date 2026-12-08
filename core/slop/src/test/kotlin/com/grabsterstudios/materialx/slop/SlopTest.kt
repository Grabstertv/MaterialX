package com.grabsterstudios.materialx.slop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlopTest {
    @Test fun mediaIds() {
        assertEquals("media_AbC123", SlopRules.mediaIdFor("https://pbs.twimg.com/media/AbC123?format=jpg&name=small"))
        assertEquals("media_AbC123", SlopRules.mediaIdFor("https://pbs.twimg.com/media/AbC123.jpg"))
        assertEquals(
            "amplify_video_thumb_2109523076304302080_img_I_BAdcO3PSJ2GaeH",
            SlopRules.mediaIdFor("https://pbs.twimg.com/amplify_video_thumb/2109523076304302080/img/I_BAdcO3PSJ2GaeH?format=jpg&name=medium"),
        )
        assertNull(SlopRules.mediaIdFor("https://video.twimg.com/x.mp4"))
    }

    @Test fun scoreVisibility() {
        assertFalse(SlopRules.showScore(PostScore(15)))
        assertTrue(SlopRules.showScore(PostScore(16)))
        assertFalse(SlopRules.showScore(PostScore(90, upvotes = 0, downvotes = 3)))
        assertTrue(SlopRules.showScore(PostScore(90, upvotes = 1, downvotes = 3)))
        assertEquals(Tone.Red, SlopRules.scoreTone(70))
        assertEquals(Tone.Amber, SlopRules.scoreTone(69))
        assertFalse(SlopRules.showImage(ImageScore(49)))
        assertTrue(SlopRules.showImage(ImageScore(50)))
    }

    @Test fun priorityAndVeil() {
        val factory = SlopBadge.Account("a", AccountRecord(AccountLabel.Factory), AccountLabel.Factory)
        val score = SlopBadge.Score("1", PostScore(90))
        assertEquals(factory, SlopRules.pick(listOf(score, factory)))
        assertEquals(SlopBadge.Mine(true), SlopRules.pick(listOf(score, factory, SlopBadge.Mine(true))))
        assertEquals(100, SlopRules.veil(85, true, null)?.percent)
        assertEquals("90% AI", SlopRules.veil(85, false, PostScore(90))?.reason)
        assertNull(SlopRules.veil(95, false, PostScore(90)))
    }

    @Test fun parsesBatchWithStringNumbers() {
        val json = Json.parseToJsonElement(
            """[{"found":{"name":"projects/zero-slop/databases/(default)/documents/slop_accounts/foo","fields":{
               "shield_type":{"stringValue":"blue"},"upvotes":{"integerValue":"4"}}}},
               {"missing":"projects/zero-slop/databases/(default)/documents/slop_accounts/bar"},
               {"found":{"name":"x/slop_accounts/baz","fields":{"handle":{"stringValue":"@Baz"}}}}]""",
        )
        val r = Firestore.parseBatch(json)
        assertEquals(AccountLabel.HighAi, Firestore.account(r["foo"]!!).label)
        assertEquals(4L, Firestore.account(r["foo"]!!).upvotes)
        assertTrue(r.containsKey("bar") && r["bar"] == null)
        assertEquals(AccountLabel.Factory, Firestore.account(r["baz"]!!).label) // no shield_type = factory
    }

    @Test fun imageAverage() {
        val f = Firestore.Fields(Json.parseToJsonElement("""{"checks":{"integerValue":"2"},"score_sum":{"doubleValue":130.0},"ai_score":{"doubleValue":10}}""").jsonObject)
        assertEquals(65, Firestore.image(f)!!.percent)
    }

    @Test fun voteWriteNeverCreates() {
        val w = Firestore.increment("slop_registry", "123", "upvotes")
        assertEquals("true", w["currentDocument"]!!.jsonObject["exists"]!!.jsonPrimitive.content)
        assertEquals("upvotes", w["updateTransforms"]!!.jsonArray[0].jsonObject["fieldPath"]!!.jsonPrimitive.content)
    }

    @Test fun markWriteKeepsRulesFields() {
        val w = Firestore.markPost("42", "x".repeat(2000), Firestore.Author("Foo", "Foo", null), "type_organic_human")
        val fields = w["update"]!!.jsonObject["fields"]!!.jsonObject
        assertEquals("42", fields["tweet_id"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content)
        assertEquals("pending", fields["status"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content)
        assertEquals(1000, fields["text"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content.length)
        assertEquals("@Foo", fields["author_handle"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content)
    }

    @Test fun profileStatsNeedsThree() {
        assertNull(Firestore.profileStats(listOf(PostScore(80), PostScore(90), PostScore(10))))
        assertEquals(ProfileStats(3, 60), Firestore.profileStats(listOf(PostScore(80), PostScore(40), PostScore(60))))
    }

    @Test fun baitPhrases() {
        val t = "Here are 7 AI tools that replace your designer. Like + comment \"AI\" and I'll send it. Bookmark this 🧵"
        val labels = BaitRules.match(t).map { it.label }
        assertTrue(labels.toString(), "List formula" in labels)
        assertTrue(labels.toString(), "Replacement hype" in labels)
        assertTrue(labels.toString(), "Engagement gate" in labels || "Comment funnel" in labels)
        assertTrue(labels.toString(), "Save bait" in labels)
        assertTrue(labels.toString(), "Thread bait" in labels)
        // No overlaps.
        val spans = BaitRules.match(t)
        spans.zipWithNext().forEach { (a, b) -> assertTrue(a.end <= b.start) }
        assertTrue(BaitRules.match("Had a lovely walk with my dog today.").isEmpty())
        assertTrue(BaitRules.match("Earn $5,000/month with this side hustle").any { it.label == "Income claim" })
        assertTrue(BaitRules.match("𝐁𝐨𝐥𝐝 letters").any { it.label == "Styled letters" })
    }
}
