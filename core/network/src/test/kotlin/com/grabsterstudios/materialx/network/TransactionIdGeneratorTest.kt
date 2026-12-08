package com.grabsterstudios.materialx.network

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Base64

/**
 * Vectors captured from x.com on 2026-12-08 with a JS port of the algorithm that the live
 * SearchTimeline endpoint accepted (200; a random id got 404).
 */
class TransactionIdGeneratorTest {

    private val key = "wxYeIWqS/ezrKIexbmkf6uGms14rBgI9zxCatpTqlGJr/UptX6YQb3QTRyZheauN"
    private val indices = listOf(5, 19, 35, 31)
    private val rows = listOf(
        listOf(12, 190, 122, 119, 152, 219, 49, 196, 138, 91, 203),
        listOf(54, 252, 58, 111, 34, 94, 181, 74, 37, 84, 150),
        listOf(213, 233, 71, 168, 220, 222, 18, 11, 220, 104, 60),
        listOf(75, 168, 177, 84, 32, 124, 116, 85, 57, 119, 160),
        listOf(183, 50, 89, 209, 224, 18, 195, 220, 60, 90, 12),
        listOf(96, 151, 235, 74, 150, 108, 211, 103, 209, 240, 57),
        listOf(238, 111, 56, 109, 44, 35, 32, 201, 168, 233, 196),
        listOf(239, 178, 37, 172, 149, 128, 142, 70, 8, 212, 222),
        listOf(237, 52, 1, 114, 114, 224, 84, 20, 178, 161, 218),
        listOf(139, 46, 127, 139, 85, 158, 122, 43, 156, 162, 103),
        listOf(156, 1, 67, 250, 193, 106, 48, 234, 46, 155, 235),
        listOf(98, 66, 227, 65, 194, 105, 83, 133, 249, 158, 48),
        listOf(149, 4, 119, 232, 69, 175, 65, 144, 0, 87, 189),
        listOf(114, 205, 122, 104, 0, 240, 69, 161, 122, 106, 119),
        listOf(192, 16, 197, 167, 142, 250, 251, 41, 198, 166, 222),
        listOf(11, 246, 82, 253, 21, 35, 203, 248, 170, 74, 82),
    )
    private val expectedAnimationKey = "cae66d0f0a3d70a3d70a0570a3d70a3d70c0570a3d70a3d70c0f0a3d70a3d70a00"

    @Test
    fun animationKeyMatchesWebClient() {
        val key = TransactionIdGenerator.animationKey(Base64.getDecoder().decode(key), rows, indices)
        assertEquals(expectedAnimationKey, key)
    }

    @Test
    fun transactionIdMatchesWebClient() {
        val gen = TransactionIdGenerator(Base64.getDecoder().decode(key), expectedAnimationKey)
        val id = gen.generate("GET", "/i/api/graphql/abc123/SearchTimeline", timeNow = 113759785, randomByte = 77)
        assertEquals(
            "TY5bU2wn37ChpmXK/CMkUqes6/4TZktPcIJd1/vZp9kvJrAHIBLrXSI5XgprLDTmwGSbikvx402QuALIe3WuPmZeiRHsTg",
            id,
        )
    }

    @Test
    fun parsesFramePath() {
        val d = "M 10,30 C 12,190 122,119 152,219 h 49 s 196,138 91,203 C 54,252 58,111 34,94 h 181 s 74,37 84,150"
        val parsed = TransactionIdGenerator.parseFrameRows(d)
        assertEquals(rows[0], parsed[0])
        assertEquals(rows[1], parsed[1])
    }
}
