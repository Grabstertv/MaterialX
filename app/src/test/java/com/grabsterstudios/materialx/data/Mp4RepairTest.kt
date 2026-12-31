package com.grabsterstudios.materialx.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer

class Mp4RepairTest {
    @get:Rule val folder = TemporaryFolder()

    private fun box(type: String, vararg parts: ByteArray): ByteArray {
        val body = parts.fold(ByteArray(0)) { a, b -> a + b }
        return ByteBuffer.allocate(8 + body.size).putInt(8 + body.size).put(type.toByteArray()).put(body).array()
    }

    private fun ctts(version: Int, flags: Int) = box("ctts", ByteBuffer.allocate(16).putInt((version shl 24) or flags).putInt(1).putInt(1).putInt(10).array())

    private fun movie(vararg order: ByteArray) = box("ftyp", "iso5".toByteArray()) +
        box("moov", box("mvhd", ByteArray(20)), *order.map { box("trak", box("mdia", box("minf", box("stbl", box("stts", ByteArray(8)), it)))) }.toTypedArray()) +
        box("mdat", "ctts looks like a box in here".toByteArray())

    private fun fix(bytes: ByteArray): Pair<Int, ByteArray> {
        val f = folder.newFile().apply { writeBytes(bytes) }
        return Mp4Repair.fix(f) to f.readBytes()
    }

    @Test fun xsWrongFlagsAreCleared() {
        val (n, out) = fix(movie(ctts(0, 1)))
        assertEquals(1, n)
        assertArrayEquals(movie(ctts(0, 0)), out)
    }

    @Test fun theVersionStaysAndEveryTrackIsFixed() {
        val (n, out) = fix(movie(ctts(1, 1), ctts(0, 0x010203)))
        assertEquals(2, n)
        assertArrayEquals(movie(ctts(1, 0), ctts(0, 0)), out)
    }

    @Test fun goodFilesArentTouched() {
        val good = movie(ctts(1, 0))
        val (n, out) = fix(good)
        assertEquals(0, n)
        assertArrayEquals(good, out)
    }

    @Test fun cutOffAndForeignFilesAreLeftAlone() {
        val cut = movie(ctts(0, 1)).copyOf(40)
        for (bytes in listOf(cut, ByteArray(0), "<html>not a video</html>".toByteArray(), ByteArray(64))) {
            val (n, out) = fix(bytes)
            assertEquals(0, n)
            assertArrayEquals(bytes, out)
        }
    }
}
