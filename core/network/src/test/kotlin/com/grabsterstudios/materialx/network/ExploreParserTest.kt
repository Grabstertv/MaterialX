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
            {"explore_page":{"body":{
              "initialTimeline":{"id":"ID_FOR_YOU","labelText":"For you","timeline":{"timeline":{"instructions":[]}}},
              "timelines":[
                {"id":"ID_FOR_YOU","labelText":"For you"},
                {"id":"ID_TRENDING","labelText":"Trending"},
                {"timeline":{"id":"ID_NEWS"},"labelText":"News"}
              ]}}}
            """.trimIndent(),
        ).jsonObject
        assertEquals(
            listOf("ID_FOR_YOU" to "For you", "ID_TRENDING" to "Trending", "ID_NEWS" to "News"),
            TimelineParser.parseExploreTabs(data),
        )
    }
}
