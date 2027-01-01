package com.grabsterstudios.materialx.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every gap in the app comes from one scale (D100): this reads the sources and names any that doesn't. */
class SpacingScaleTest {
    private val scale = setOf(0.0, 2.0, 4.0, 8.0, 16.0, 24.0, 32.0, 48.0, 64.0)

    /** The only places allowed off it, with the reason. */
    private val exceptions = mapOf(
        "PostCard.kt" to setOf(1.0), // two halves of the 2dp gap between the cards of a thread
        "Sidebar.kt" to setOf(1.0), // the thickness of a drawn line
        "AppShell.kt" to setOf(144.0), // messages sit clear of the bottom bar and the compose button
    )

    private val calls = Regex("""\b(?:padding|spacedBy|PaddingValues|Spacer)\(""")
    private val dp = Regex("""(?<![\w.])(\d+(?:\.\d+)?)\.dp\b""")

    /** The text between the bracket at [open] and the one closing it. */
    private fun arguments(s: String, open: Int): String {
        var depth = 0
        for (i in open until s.length) {
            if (s[i] == '(') depth++
            if (s[i] == ')' && --depth == 0) return s.substring(open + 1, i)
        }
        return ""
    }

    private fun offScale(s: String): List<Pair<Int, Double>> = calls.findAll(s).flatMap { call ->
        dp.findAll(arguments(s, call.range.last)).map { it.groupValues[1].toDouble() }.filter { it !in scale }
            .map { v -> s.substring(0, call.range.first).count { it == '\n' } + 1 to v }
    }.toList()

    @Test fun everyGapIsOnTheScale() {
        val sources = listOf(File("src/main/java"), File("../core/designsystem/src/main/kotlin"))
            .onEach { assertTrue("${it.absolutePath} is missing", it.isDirectory) }
            .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" } }
        assertTrue(sources.size > 100)
        val found = sources.flatMap { f ->
            offScale(f.readText()).filter { it.second !in exceptions[f.name].orEmpty() }.map { (line, v) -> "${f.name}:$line uses $v" }
        }
        assertEquals("Off the spacing scale:\n" + found.joinToString("\n"), 0, found.size)
    }

    @Test fun findsWhatItShould() {
        assertEquals(listOf(1 to 12.0), offScale("Modifier.padding(horizontal = 12.dp, vertical = 8.dp)"))
        assertEquals(listOf(2 to 6.0), offScale("Row {\n Arrangement.spacedBy(6.dp) }"))
        assertEquals(listOf(1 to 14.0), offScale("Spacer(Modifier.width(14.dp))"))
        assertEquals(emptyList<Pair<Int, Double>>(), offScale("Modifier.padding(16.dp).size(44.dp)"))
    }
}
