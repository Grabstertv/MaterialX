package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.gif.GifPlan
import com.grabsterstudios.materialx.data.gif.GifWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import javax.imageio.metadata.IIOMetadataNode
import kotlin.math.abs

/** Files are read back with Java's own GIF reader, not with anything of ours. */
class GifWriterTest {
    private class Read(val frames: List<BufferedImage>, val delays: List<Int>, val loops: Boolean, val drawnSizes: List<Int>)

    private fun read(bytes: ByteArray, w: Int, h: Int): Read {
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        reader.input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes))
        val canvas = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val frames = ArrayList<BufferedImage>(); val delays = ArrayList<Int>(); val sizes = ArrayList<Int>(); var loops = false
        for (i in 0 until reader.getNumImages(true)) {
            val root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0") as IIOMetadataNode
            fun node(n: String) = root.getElementsByTagName(n).item(0) as IIOMetadataNode
            val at = node("ImageDescriptor")
            val image = reader.read(i)
            canvas.graphics.drawImage(image, at.getAttribute("imageLeftPosition").toInt(), at.getAttribute("imageTopPosition").toInt(), null)
            sizes += image.width * image.height
            delays += node("GraphicControlExtension").getAttribute("delayTime").toInt()
            if (i == 0) loops = (root.getElementsByTagName("ApplicationExtension").item(0) as IIOMetadataNode).let {
                it.getAttribute("applicationID") == "NETSCAPE" && (it.userObject as ByteArray).toList() == listOf<Byte>(1, 0, 0)
            }
            frames += BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also { it.graphics.drawImage(canvas, 0, 0, null) }
        }
        return Read(frames, delays, loops, sizes)
    }

    private fun write(w: Int, h: Int, frames: List<IntArray>, delay: Int = 5): ByteArray =
        ByteArrayOutputStream().also { o -> GifWriter(o, w, h).run { frames.forEach { frame(it, delay) }; finish() } }.toByteArray()

    /** Average difference per channel. */
    private fun off(a: IntArray, b: BufferedImage): Double {
        var sum = 0L
        for (i in a.indices) { val p = b.getRGB(i % b.width, i / b.width); for (s in intArrayOf(16, 8, 0)) sum += abs((a[i] shr s and 255) - (p shr s and 255)) }
        return sum / (a.size * 3.0)
    }

    private fun picture(w: Int, h: Int, t: Int) = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        ((x * 255 / w) shl 16) or ((y * 255 / h) shl 8) or ((x + y + t * 9) and 255)
    }

    @Test fun framesComeBackAsTheyWentIn() {
        val frames = List(6) { picture(160, 90, it) }
        val r = read(write(160, 90, frames), 160, 90)
        assertEquals(6, r.frames.size)
        assertEquals(List(6) { 5 }, r.delays)
        assertTrue(r.loops)
        frames.forEachIndexed { i, f -> assertTrue("frame $i is off by ${off(f, r.frames[i])}", off(f, r.frames[i]) < 9) }
    }

    /** Noise fills the code table over and over: every width change and reset has to be right. */
    @Test fun noiseSurvivesTheCompression() {
        val rnd = java.util.Random(7)
        val colors = IntArray(200) { rnd.nextInt(1 shl 24) and 0xFCFCFC }
        for ((w, h) in listOf(1 to 1, 3 to 2, 97 to 61, 301 to 203)) {
            val f = IntArray(w * h) { colors[rnd.nextInt(200)] }
            val r = read(write(w, h, listOf(f)), w, h)
            assertTrue("${w}x$h", off(f, r.frames.single()) < 9)
        }
    }

    @Test fun aStillBackgroundIsNotWrittenAgain() {
        val base = picture(200, 100, 0)
        val moved = base.copyOf().also { p -> for (y in 40 until 50) for (x in 60 until 80) p[y * 200 + x] = 0xFF0000 }
        val r = read(write(200, 100, listOf(base, moved, moved)), 200, 100)
        assertEquals(listOf(20_000, 200, 1), r.drawnSizes)
        assertTrue(off(moved, r.frames[2]) < 9)
    }

    @Test fun plainColoursStayExact() {
        val f = IntArray(64 * 64) { if (it % 64 < 32) 0xFFFFFF else 0x000000 }
        val out = read(write(64, 64, listOf(f)), 64, 64).frames.single()
        assertEquals(0xFFFFFF, out.getRGB(3, 3) and 0xFFFFFF)
        assertEquals(0x000000, out.getRGB(60, 60) and 0xFFFFFF)
    }

    private fun times(n: Int, fps: Double) = List(n) { (it * 1_000_000 / fps).toLong() }

    @Test fun smallGifsKeepTheirSizeAndTiming() {
        val p = GifPlan.of(320, 240, times(30, 15.0), 2_000_000)
        assertEquals(320 to 240, p.width to p.height)
        assertEquals(1, p.step)
        assertEquals(30, p.delays.size)
        assertEquals(200, p.delays.sum())
    }

    @Test fun fastOnesSkipEvenlyAndStillLastAsLong() {
        val p = GifPlan.of(640, 360, times(121, 60.0), 2_016_667)
        assertEquals(3, p.step)
        assertEquals(41, p.delays.size)
        assertEquals(202, p.delays.sum())
    }

    @Test fun bigAndLongOnesShrink() {
        assertEquals(640 to 360, GifPlan.of(1280, 720, times(30, 15.0), 2_000_000).let { it.width to it.height })
        val long = GifPlan.of(1280, 720, times(900, 15.0), 60_000_000)
        assertTrue(long.width.toLong() * long.height * long.delays.size <= 61_000_000)
        assertEquals(16 / 9.0, long.width / long.height.toDouble(), 0.02)
    }

    @Test fun unevenFramesKeepTheirOwnTimes() {
        val p = GifPlan.of(100, 100, listOf(0L, 500_000L, 600_000L), 1_000_000)
        assertEquals(listOf(50, 10, 40), p.delays)
    }

    @Test fun aSingleFrameWorks() = assertEquals(1, GifPlan.of(100, 100, listOf(0L), 0).delays.size)
}
