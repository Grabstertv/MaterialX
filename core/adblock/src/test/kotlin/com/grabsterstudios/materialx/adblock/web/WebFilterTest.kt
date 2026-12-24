package com.grabsterstudios.materialx.adblock.web

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class WebFilterTest {
    private fun f(vararg lines: String) = WebFilter.parse(listOf(lines.joinToString("\n")))
    private fun WebFilter.b(url: String, types: Int = WebType.SCRIPT, page: String = "x.com") = blocks(url, page, types)

    @Test fun hostRules() {
        val w = f("||ads.example.com^")
        assertTrue(w.b("https://ads.example.com/a.js"))
        assertTrue(w.b("https://sub.ads.example.com/"))
        assertTrue(w.b("https://ads.example.com"))
        assertFalse(w.b("https://badads.example.com/a.js"))
        assertFalse(w.b("https://ads.example.com.evil.net/a.js"))
        assertFalse(w.b("https://other.com/?u=ads.example.com/"))
    }

    @Test fun anchorsStarsAndSeparators() {
        assertTrue(f("|https://a.com/x").b("https://a.com/xyz"))
        assertFalse(f("|https://a.com/x").b("https://b.com/?https://a.com/x"))
        assertTrue(f("/banner.gif|").b("https://a.com/banner.gif"))
        assertFalse(f("/banner.gif|").b("https://a.com/banner.gif?1"))
        assertTrue(f("/ad/*/pixel^").b("https://a.com/ad/1/2/pixel?x"))
        assertFalse(f("/ad/*/pixel^").b("https://a.com/ad/1/2/pixels"))
        assertTrue(f("&track=").b("https://a.com/?a=1&track=2"))
        // Part of a longer word still matches where the rule is open-ended.
        assertTrue(f("/adserv").b("https://a.com/adserver.js"))
        assertTrue(f("*banner*ad|").b("https://a.com/banner/ad/bad"))
        assertTrue(f("||Ads.COM^").b("https://ads.com/"))
    }

    @Test fun exceptionsAndImportant() {
        assertFalse(f("||a.com^", "@@||a.com/ok").b("https://a.com/ok.js"))
        assertTrue(f("||a.com^", "@@||a.com/ok").b("https://a.com/no.js"))
        assertTrue(f("||a.com^\$important", "@@||a.com/ok").b("https://a.com/ok.js"))
        assertTrue(f("||a.com^", "/ok.js\$important", "@@||a.com/ok").b("https://a.com/ok.js"))
    }

    @Test fun options() {
        val img = f("||a.com^\$image")
        assertTrue(img.b("https://a.com/x", WebType.IMAGE))
        assertFalse(img.b("https://a.com/x", WebType.SCRIPT))
        assertFalse(f("||a.com^\$~script").b("https://a.com/x", WebType.SCRIPT))
        assertTrue(f("||a.com^\$third-party").b("https://a.com/x"))
        // X's own hosts belong together.
        assertFalse(f("||twimg.com^\$third-party").b("https://abs.twimg.com/main.js"))
        assertTrue(f("||x.com/jot\$~third-party").b("https://x.com/jot"))
        assertTrue(f("||a.com^\$domain=foo.com|x.com").b("https://a.com/x"))
        assertFalse(f("||a.com^\$domain=~x.com").b("https://a.com/x"))
        assertTrue(f("||a.com/Ad\$match-case").b("https://a.com/Ad"))
        assertFalse(f("||a.com/Ad\$match-case").b("https://a.com/ad"))
        // A dollar sign that isn't the start of options.
        assertTrue(f("/a\$b/").b("https://a.com/a\$b/c"))
    }

    @Test fun rulesForOtherSitesAreLeftOut() {
        assertEquals(0, f("||a.com^\$domain=foo.com", "foo.com##.ad", "##.generic", "||a.com^\$popup", "foo.com#?#.x").used)
    }

    @Test fun unsupportedRulesAreSkippedAndCounted() {
        val w = f("||a.com^\$redirect=noop.js", "||a.com^\$csp=x", "/ad[0-9]+/", "||a.com^\$removeparam=x", "x.com#?#.a:has-text(Ad)", "x.com##a:-abp-has(b)", "x.com##.a{color:red}")
        assertEquals(0, w.used)
        assertEquals(7, w.skipped)
        assertFalse(w.b("https://a.com/ad1/"))
    }

    @Test fun aBareStarNeverBlocksEverything() {
        assertFalse(f("*", "^", "||", "|", "*\$script").b("https://x.com/main.js"))
    }

    @Test fun hidingRulesForX() {
        val w = f("x.com,foo.com##.promo", "twitter.com##[data-testid=\"ad\"] > div", "x.com##.keep", "x.com#@#.keep", "~x.com##.no", "! x.com##.comment")
        assertEquals(listOf(".promo", "[data-testid=\"ad\"] > div"), w.hide)
    }

    @Test fun hostsFiles() {
        val w = f("# Title: My hosts", "0.0.0.0 tracker.net", "127.0.0.1 ads.net # note", "127.0.0.1 localhost")
        assertTrue(w.b("https://tracker.net/a"))
        assertTrue(w.b("https://ads.net/a"))
        assertEquals(2, w.used)
        assertEquals("My hosts", WebFilter.title("# Title: My hosts\n0.0.0.0 a.b"))
        assertEquals("EasyList", WebFilter.title("[Adblock Plus 2.0]\n! Version: 1\n! Title: EasyList"))
    }

    @Test fun typesAreGuessed() {
        assertEquals(WebType.FRAME, WebType.guess("https://a.com/", "text/html,application/xhtml+xml"))
        assertEquals(WebType.IMAGE, WebType.guess("https://a.com/x", "image/avif,image/webp"))
        assertEquals(WebType.SCRIPT, WebType.guess("https://a.com/x.js?v=1", "*/*"))
        assertTrue(WebType.guess("https://a.com/api", "*/*") and WebType.XHR != 0)
    }

    /** With the real lists when they're there (MX_LISTS = a folder): speed, and X's own files must load. */
    @Test fun realLists() {
        val dir = System.getenv("MX_LISTS")?.let(::File)
        assumeTrue(dir != null && dir.isDirectory)
        val texts = dir!!.listFiles()!!.filter { it.extension == "txt" }.map { it.readText() }
        var w = WebFilter.EMPTY
        repeat(3) { val t = System.nanoTime(); w = WebFilter.parse(texts); println("parse ${(System.nanoTime() - t) / 1_000_000} ms, used ${w.used}, skipped ${w.skipped}, hide ${w.hide}") }
        val fine = listOf(
            "https://x.com/i/api/graphql/abc/HomeTimeline?variables=%7B%7D", "https://abs.twimg.com/responsive-web/client-web/main.abc.js",
            "https://pbs.twimg.com/media/abc?format=jpg&name=small", "https://video.twimg.com/ext_tw_video/1/pu/vid/avc1/1280x720/a.mp4",
            "https://x.com/i/api/2/grok/add_response.json", "https://abs.twimg.com/fonts/v2/chirp.woff2", "https://api.x.com/1.1/account/settings.json",
        )
        for (u in fine) assertFalse(u, w.b(u, WebType.guess(u, "*/*")))
        for (u in listOf("https://www.google-analytics.com/analytics.js", "https://securepubads.g.doubleclick.net/tag/js/gpt.js")) assertTrue(u, w.b(u, WebType.guess(u, "*/*")))
        val t = System.nanoTime()
        repeat(3000) { i -> for (u in fine) w.b("$u&n=$i", WebType.ALL) }
        println("lookup ${(System.nanoTime() - t) / 1000 / (3000 * fine.size)} us each")
    }
}
