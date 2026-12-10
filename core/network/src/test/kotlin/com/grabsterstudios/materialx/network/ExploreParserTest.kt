package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreParserTest {

    /** A trends module as GenericTimelineById sends it (synthetic values). */
    private val trends = """
        {"timeline":{"timeline":{"instructions":[{"type":"TimelineAddEntries","entries":[
          {"entryId":"trends-1","content":{"entryType":"TimelineTimelineModule","items":[
            {"entryId":"trends-1-trend-0","item":{"itemContent":{"itemType":"TimelineTrend","name":"#Material3",
              "rank":"1","trend_url":{"url":"twitter://search/?query=%23Material3&src=trend_click&vertical=trends"},
              "trend_metadata":{"domain_context":"Trending in Technology","meta_description":"12.3K posts"}}}},
            {"entryId":"trends-1-trend-1","item":{"itemContent":{"itemType":"TimelineTrend","name":"Compose",
              "promoted_metadata":{"advertiser_results":{}},
              "trend_metadata":{"domain_context":"Promoted"}}}}
          ]}},
          {"entryId":"cursor-bottom-1","content":{"entryType":"TimelineTimelineCursor","cursorType":"Bottom","value":"B"}}
        ]}]}}}
    """.trimIndent()

    @Test fun parsesTrends() {
        val page = TimelineParser.parse(Json.parseToJsonElement(trends).jsonObject)
        val items = page.items.filterIsInstance<TimelineItem.Trend>()
        assertEquals(2, items.size)
        val t = items[0]
        assertEquals("#Material3", t.name)
        assertEquals("#Material3", t.query)
        assertEquals("1", t.rank)
        assertEquals("Trending in Technology", t.context)
        assertEquals("12.3K posts", t.postCount)
        assertTrue(items[1].promoted)
        assertNull(items[1].query)
        assertEquals("B", page.bottomCursor)
    }

    @Test fun trendQueryDecodes() {
        assertEquals("Fold 7 review", TimelineParser.trendQuery("twitter://search/?query=Fold%207%20review&src=trend_click"))
        assertEquals("a+b", TimelineParser.trendQuery("https://x.com/search?q=x&query=a%2Bb"))
        assertNull(TimelineParser.trendQuery("twitter://search/"))
        assertNull(TimelineParser.trendQuery(null))
    }

    @Test fun findsExploreTabs() {
        val data = Json.parseToJsonElement(
            """
            {"explore_page":{"body":{"__typename":"SegmentedTimelines",
              "initialTimeline":{"id":"for_you","labelText":"Explore","timeline":{"timeline":{"instructions":[]}}},
              "timelines":[
                {"id":"for_you","labelText":"Explore","timeline":{"id":"TL_FOR_YOU"}},
                {"id":"trending","labelText":"Trending","timeline":{"id":"TL_TRENDING"}},
                {"id":"news","labelText":"News"}
              ]}}}
            """.trimIndent(),
        ).jsonObject
        // The real timeline id wins over the slug; a tab without one falls back to its slug.
        assertEquals(
            listOf("TL_FOR_YOU" to "Explore", "TL_TRENDING" to "Trending", "news" to "News"),
            TimelineParser.parseExploreTabs(data),
        )
    }

    @Test fun parsesNewsStory() {
        val story = Json.parseToJsonElement(
            """
            {"data":{"timeline":{"timeline":{"instructions":[{"type":"TimelineAddEntries","entries":[
              {"entryId":"stories-1","content":{"entryType":"TimelineTimelineModule","items":[
                {"entryId":"stories-1-trend-2","item":{"itemContent":{"__typename":"TimelineTrend","itemType":"TimelineTrend",
                  "is_ai_trend":true,"name":"A headline","images":[{"url":"https://pbs.twimg.com/media/x.jpg?name=orig"}],
                  "social_context":{"contextImageUrls":["https://a/1.jpg","https://a/2.jpg"],"text":"Trending now · News · 393 posts"},
                  "thumbnail_image":{"original_img_url":"https://pbs.twimg.com/media/x.jpg?name=orig"},
                  "trend_url":{"url":"twitter://trending/2"}}}}]}}]}]}}}}
            """.trimIndent(),
        ).jsonObject
        val t = TimelineParser.parse(story).items.single() as TimelineItem.Trend
        assertEquals("A headline", t.name)
        assertEquals("Trending now · News · 393 posts", t.context)
        assertEquals("https://pbs.twimg.com/media/x.jpg?name=orig", t.imageUrl)
        assertEquals(2, t.faces.size)
        assertNull(t.query)
    }
}
