package com.grabsterstudios.materialx.ui.shell

import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.designsystem.outerMargin
import org.junit.Assert.assertEquals
import org.junit.Test

class OuterMarginTest {
    /** From the window's edge to a card. */
    private fun edge(window: Int) = outerMargin(window.dp) + Space.page

    @Test fun cardsStartWhereThePlanSays() {
        listOf(320, 411, 599).forEach { assertEquals("$it", 8.dp, edge(it)) }
        listOf(600, 700, 839).forEach { assertEquals("$it", 16.dp, edge(it)) }
        // Two columns as narrow as phones: the Fold open, a tablet upright.
        listOf(840, 972, 1199).forEach { assertEquals("$it", 8.dp, edge(it)) }
        listOf(1200, 1555, 2000).forEach { assertEquals("$it", 16.dp, edge(it)) }
    }

    @Test fun textStartsInLineWithTheTextInACard() = assertEquals(Space.page + Space.m, Space.text)

    @Test fun cardsOfTwoColumnsAre24Apart() = assertEquals(24.dp, Space.page + Space.gutter + Space.page)
}
