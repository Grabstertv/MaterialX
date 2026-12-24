package com.grabsterstudios.materialx.data.filters

import com.grabsterstudios.materialx.adblock.FilterHit
import com.grabsterstudios.materialx.adblock.WebList
import com.grabsterstudios.materialx.adblock.web.WebType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BlocklistStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val list = WebList("../mine", "Mine", "https://a.com/l.txt", true)
    private var answer: () -> ListAnswer = { ListAnswer.Text("! Title: Good\n||ads.com^\n", "e1") }
    private val etags = ArrayList<String?>()
    private var time = 1L
    private val dir get() = File(tmp.root, "lists")
    private fun store() = BlocklistStore(dir, { time }) { _, e -> etags += e; answer() }
    private suspend fun BlocklistStore.blocksAds() = load(listOf(list)).blocks("https://ads.com/x", "x.com", WebType.ALL)

    @Test fun downloadsAndKeepsItAcrossRestarts() = runTest {
        assertTrue(store().update(list))
        val again = store()
        assertTrue(again.has(list) && again.blocksAds())
        assertEquals("Good", again.info.value[list.id]?.title)
        assertEquals(1, again.info.value[list.id]?.rules)
        // The id never becomes a path.
        assertEquals(tmp.root.listFiles()!!.toList(), listOf(dir))
    }

    @Test fun aBrokenDownloadKeepsTheLastGoodCopy() = runTest {
        val s = store()
        s.update(list)
        val bad: List<() -> ListAnswer> = listOf(
            { ListAnswer.Text("<html>404</html>", null) }, { ListAnswer.Text("", null) },
            { throw IOException("The server answered 500") }, { throw IllegalArgumentException("x") },
        )
        for (b in bad) {
            answer = b
            assertFalse(s.update(list))
            assertNotNull(s.info.value[list.id]?.error)
            assertTrue(s.blocksAds())
        }
        answer = { ListAnswer.NotModified }; time = 50
        assertFalse(s.update(list))
        assertNull(s.info.value[list.id]?.error)
        assertEquals(50L, s.info.value[list.id]?.updatedAt)
        assertEquals("e1", etags.last())
        assertTrue(s.updating.value.isEmpty())
    }

    @Test fun aChangedLinkIsADifferentList() = runTest {
        val s = store()
        s.update(list)
        val moved = list.copy(url = "https://b.com/l.txt")
        assertFalse(s.has(moved))
        s.update(moved)
        assertNull(etags.last())
    }

    @Test fun removedListsLeaveNothingBehind() = runTest {
        val s = store()
        s.update(list)
        s.keepOnly(emptySet())
        assertFalse(s.has(list))
        assertEquals(listOf("lists.json"), dir.list()!!.toList())
    }

    @Test fun onlyHttps() {
        assertThrows(IOException::class.java) { ListDownloader(OkHttpClient()).get("http://a.com/l.txt", null) }
    }

    @Test fun aPostCountsOnce() = runTest {
        val file = File(tmp.root, "blocked.json")
        val stats = BlockStats(file, this) { 7 }
        repeat(3) { stats.add(listOf(FilterHit("p1", "r"), FilterHit("p2", "r"), FilterHit("ad", null))) }
        stats.webBlocked()
        assertEquals(BlockCounts(ads = 1, filtered = 2, web = 1, byRule = mapOf("r" to 2L), since = 7), stats.counts.value)
        stats.reset()
        assertEquals(0, stats.counts.value.total)
    }
}
