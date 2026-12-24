package com.grabsterstudios.materialx.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SearchQueryTest {
    private val full = SearchQuery(
        words = "space launch", phrase = "go for launch", none = listOf("ad", "live stream"), from = "NASA", to = "SpaceX",
        since = LocalDate.of(2026, 1, 1), until = LocalDate.of(2026, 1, 31), minLikes = 100, minReposts = 5, minReplies = 2,
        lang = "en", media = setOf(SearchMedia.Photos, SearchMedia.Links),
    )

    @Test fun `fields become X's operators`() = assertEquals(
        "space launch \"go for launch\" -ad -\"live stream\" from:NASA to:SpaceX since:2026-01-01 until:2026-02-01 " +
            "min_faves:100 min_retweets:5 min_replies:2 lang:en filter:images filter:links",
        full.text(),
    )

    @Test fun `and back`() {
        assertEquals(full, SearchQuery.parse(full.text()))
        assertEquals(SearchQuery(), SearchQuery.parse("  "))
        assertEquals("", SearchQuery().text())
    }

    @Test fun `handles are cleaned`() {
        assertEquals("from:NASA", SearchQuery(from = " @NASA ").text())
        assertEquals("", SearchQuery(from = "@").text())
    }

    @Test fun `what has no field is kept`() {
        for (q in listOf("cats from:a from:b", "url:nasa.gov", "(from:a OR from:b) cats", "since:yesterday", "filter:replies x", "\$TSLA #cats 10:30", "- --x")) {
            val words = q.split(" ").toSet()
            assertEquals(q, words, SearchQuery.parse(q).text().split(" ").toSet())
        }
    }

    @Test fun `an unclosed quote is just text`() = assertTrue(SearchQuery.parse("\"open ended").text().contains("open"))

    @Test fun `recent searches`() {
        assertEquals(listOf("Cats", "dogs"), listOf("dogs", "cats").withRecent(" Cats "))
        assertEquals(listOf("dogs"), listOf("dogs").withRecent(" "))
        val many = (1..30).fold(emptyList<String>()) { l, i -> l.withRecent("s$i") }
        assertEquals(20, many.size)
        assertEquals("s30", many.first())
    }
}
