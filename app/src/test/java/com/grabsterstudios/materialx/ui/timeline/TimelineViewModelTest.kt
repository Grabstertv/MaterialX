package com.grabsterstudios.materialx.ui.timeline

import com.grabsterstudios.materialx.adblock.FilterHit
import com.grabsterstudios.materialx.adblock.FilterRule
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.adblock.RuleAction
import com.grabsterstudios.materialx.adblock.RuleKind
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TimelineViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun item(id: String, text: String) = TimelineItem.PostItem(id, Post(id = id, author = User(id = "a", handle = "a", name = "a"), text = text, createdAt = ""))
    private fun page(next: String?, vararg items: Pair<String, String>) = TimelinePage(items.map { item(it.first, it.second) }, "top", next)
    private fun rule(word: String, action: RuleAction = RuleAction.Hide, ends: Long? = null) = FilterRule(word, RuleKind.Word, word, action, ends)
    private fun rules(vararg r: FilterRule) = FilterSettings(rules = r.toList())

    private val filters = MutableStateFlow(FilterSettings())
    private val asked = ArrayList<String?>()
    private val hits = ArrayList<FilterHit>()
    private fun TestScope.vm(pages: Map<String?, TimelinePage>, scope: FilterScope = FilterScope.Feed) = TimelineViewModel(
        { c -> asked += c; pages[c] ?: throw IOException("no page $c") }, filters, scope, null, { hits += it }, { currentTime }, { currentTime }, dispatcher,
    )
    private fun TimelineViewModel.ids() = state.value.items.map { it.key }

    @Test fun aRefreshSendsTheListToTheTopOnlyOnce() = runTest(dispatcher) {
        val vm = vm(mapOf(null to page(null, "1" to "cat", "2" to "dog")))
        runCurrent()
        assertFalse(vm.takeRefresh()) // the first load isn't a refresh
        vm.refresh(); runCurrent()
        assertTrue(vm.takeRefresh())
        assertFalse(vm.takeRefresh()) // back from a post: keep the reader's place
        vm.refresh(); runCurrent()
        assertTrue(vm.takeRefresh())
    }

    /** For you: [above] is what X has above a top cursor. */
    private fun TestScope.forYou(first: TimelinePage, above: Map<String, TimelinePage>) = TimelineViewModel(
        { c -> asked += c; if (c == null) first else throw IOException("no page $c") }, filters, FilterScope.Feed, null, { hits += it }, { currentTime }, { currentTime }, dispatcher,
        newer = { c -> asked += "above $c"; above[c] ?: throw IOException("nothing above $c") }, refreshAdds = true,
    )

    /** X sends posts again that were in the list but never on screen: they come up, once each. */
    @Test fun aForYouRefreshBringsUpWhatXSendsAgain() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat", "2" to "dog", "3" to "fox", "4" to "hen"), mapOf(
            "top" to page("x", "4" to "hen", "9" to "new", "3" to "fox").copy(topCursor = "top2"),
        ))
        runCurrent()
        vm.refresh(); runCurrent()
        assertEquals(listOf("4", "9", "3", "1", "2"), vm.ids())
        assertTrue(vm.takeRefresh())
    }

    @Test fun aForYouRefreshAddsOnTop() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat", "2" to "dog"), mapOf(
            "top" to page("x", "3" to "new", "1" to "cat").copy(topCursor = "top2"),
            "top2" to page("x", "4" to "newer").copy(topCursor = "top3"),
        ))
        runCurrent()
        vm.refresh(); runCurrent()
        assertEquals(listOf("3", "1", "2"), vm.ids())
        assertTrue(vm.takeRefresh()) // and shows them
        vm.refresh(); runCurrent()
        assertEquals(listOf("4", "3", "1", "2"), vm.ids())
        assertEquals(listOf(null, "above top", "above top2"), asked)
        assertFalse(vm.state.value.refreshing)
        assertFalse(vm.state.value.endReached) // the bottom goes on where it was
    }

    @Test fun aForYouRefreshWithNothingNewLoadsAfresh() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat"), mapOf("top" to page("x", "1" to "cat")))
        runCurrent()
        vm.refresh(); runCurrent()
        assertEquals(listOf(null, "above top", null), asked)
        assertEquals(listOf("1"), vm.ids())
        assertFalse(vm.state.value.refreshing)
    }

    @Test fun xCanAskForAFreshStart() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat", "2" to "dog"), mapOf("top" to page("n", "3" to "new", "1" to "cat").copy(topCursor = "top2", startsOver = true)))
        runCurrent()
        vm.refresh(); runCurrent()
        assertEquals(listOf("3", "1"), vm.ids())
        assertEquals("top2", vm.topCursor)
    }

    @Test fun waitingPostsComeInWithARefresh() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat"), mapOf("top" to page("x", "2" to "dog").copy(topCursor = "top2"), "top2" to page("x", "3" to "new").copy(topCursor = "top3")))
        runCurrent()
        vm.checkNewer(); runCurrent()
        assertEquals(listOf("2"), vm.state.value.pending.map { it.key })
        vm.refresh(); runCurrent()
        assertEquals(listOf("3", "2", "1"), vm.ids())
        assertTrue(vm.state.value.pending.isEmpty())
    }

    @Test fun aFailedForYouRefreshKeepsTheList() = runTest(dispatcher) {
        val vm = forYou(page("b", "1" to "cat"), emptyMap())
        runCurrent()
        vm.refresh(); runCurrent()
        assertEquals(listOf("1"), vm.ids())
        assertTrue(vm.state.value.unreachable)
        assertFalse(vm.state.value.refreshing)
    }

    @Test fun yourNewPostScrollsUpOnlyOnce() = runTest(dispatcher) {
        val vm = vm(mapOf(null to page(null, "1" to "cat")))
        assertTrue(vm.takeOwn("p1"))
        assertFalse(vm.takeOwn("p1"))
        assertTrue(vm.takeOwn("p2"))
    }

    @Test fun aNewRuleShowsAtOnceAndGoesAwayAgain() = runTest(dispatcher) {
        val vm = vm(mapOf(null to page(null, "1" to "cat", "2" to "dog")))
        runCurrent()
        assertEquals(listOf("1", "2"), vm.ids())
        filters.value = rules(rule("cat"))
        runCurrent()
        assertEquals(listOf("2"), vm.ids())
        filters.value = rules(rule("cat", RuleAction.Collapse))
        runCurrent()
        assertEquals(listOf("1", "2"), vm.ids())
        assertEquals(setOf("1"), vm.state.value.collapsed.keys)
        filters.value = rules()
        runCurrent()
        assertTrue(vm.state.value.collapsed.isEmpty())
        assertEquals(listOf<String?>(null), asked) // never loaded again for it
    }

    @Test fun postsComeBackWhenARuleEnds() = runTest(dispatcher) {
        filters.value = rules(rule("cat", ends = 5_000))
        val vm = vm(mapOf(null to page(null, "1" to "cat", "2" to "dog")))
        runCurrent()
        assertEquals(listOf("2"), vm.ids())
        advanceTimeBy(5_010); runCurrent()
        assertEquals(listOf("1", "2"), vm.ids())
    }

    @Test fun aFullyHiddenPageLoadsTheNext() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val vm = vm(mapOf(null to page("b", "1" to "dog"), "b" to page("c", "2" to "cat"), "c" to page("d", "3" to "dog")))
        runCurrent()
        vm.loadMore(); runCurrent()
        assertEquals(listOf("1", "3"), vm.ids())
        assertFalse(vm.state.value.endReached)
        assertFalse(vm.state.value.appending)
    }

    @Test fun aFirstPageThatIsAllHiddenLoadsTheNext() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val vm = vm(mapOf(null to page("b", "1" to "cat"), "b" to page("c", "2" to "dog")))
        runCurrent()
        assertEquals(listOf("2"), vm.ids())
        assertEquals("top", vm.topCursor)
        assertFalse(vm.state.value.initialLoading)
    }

    @Test fun itStopsAskingWhenEverythingIsHidden() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val vm = vm((0..20).associate { i -> (if (i == 0) null else "$i") to page("${i + 1}", "p$i" to "cat") })
        runCurrent()
        assertEquals(4, asked.size)
        assertTrue(vm.state.value.endReached)
        // Without the rule, everything loaded shows and paging goes on.
        filters.value = rules(); runCurrent()
        assertEquals(4, vm.ids().size)
        assertFalse(vm.state.value.endReached)
        vm.loadMore(); runCurrent()
        assertEquals(5, vm.ids().size)
    }

    @Test fun theRealEndIsTheEnd() = runTest(dispatcher) {
        val vm = vm(mapOf(null to page("b", "1" to "x"), "b" to page("c")))
        runCurrent()
        vm.loadMore(); runCurrent()
        assertTrue(vm.state.value.endReached)
        assertEquals(2, asked.size)
    }

    @Test fun aFailedPageKeepsTheListAndCanBeRetried() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val pages = hashMapOf<String?, TimelinePage>(null to page("b", "1" to "dog"), "b" to page("c", "2" to "cat"))
        val vm = vm(pages)
        runCurrent()
        vm.loadMore(); runCurrent()
        assertEquals(listOf("1"), vm.ids())
        assertTrue(vm.state.value.unreachable)
        pages["c"] = page(null, "3" to "dog")
        vm.retry(); runCurrent()
        assertEquals(listOf("1", "3"), vm.ids())
        assertNull(vm.state.value.error)
    }

    @Test fun waitingPostsAreFilteredToo() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val vm = vm(mapOf(null to page("b", "1" to "dog"), "top" to page(null, "8" to "cat", "9" to "bird", "1" to "dog")))
        runCurrent()
        vm.checkNewer(); runCurrent()
        assertEquals(listOf("9"), vm.state.value.pending.map { it.key })
        vm.showPending(); runCurrent()
        assertEquals(listOf("9", "1"), vm.ids())
        filters.value = rules(); runCurrent()
        assertEquals(listOf("8", "9", "1"), vm.ids())
    }

    @Test fun rulesDoNotApplyWhereYouWentOnPurpose() = runTest(dispatcher) {
        filters.value = rules(rule("cat"))
        val vm = vm(mapOf(null to page(null, "1" to "cat")), FilterScope.AdsOnly)
        runCurrent()
        assertEquals(listOf("1"), vm.ids())
        assertTrue(hits.isEmpty())
    }

    @Test fun refreshStartsOver() = runTest(dispatcher) {
        val pages = hashMapOf<String?, TimelinePage>(null to page("b", "1" to "x"), "b" to page(null, "2" to "x"))
        val vm = vm(pages)
        runCurrent(); vm.loadMore(); runCurrent()
        assertEquals(listOf("1", "2"), vm.ids())
        pages[null] = page("b", "0" to "x", "1" to "x")
        vm.refresh(); runCurrent()
        assertEquals(listOf("0", "1"), vm.ids())
        assertEquals(1, vm.state.value.generation)
    }
}
