package com.grabsterstudios.materialx.data.gif

import java.io.OutputStream
import kotlin.math.abs

/**
 * Writes an endlessly looping GIF89a, frame by frame (D91). Every frame gets its own 255 colours
 * (the last slot is "see-through"), picked by median cut and spread with an ordered dither, which
 * keeps still from frame to frame instead of crawling. Only what changed since the last frame is
 * written, so still backgrounds cost next to nothing. Plain Kotlin: nothing here needs Android.
 */
class GifWriter(private val out: OutputStream, private val width: Int, private val height: Int) {
    private val size = width * height
    /** The colour each pixel was last drawn from. */
    private val drawn = IntArray(size)
    private val indexed = ByteArray(size)
    private var first = true

    // Colours are counted and looked up at 6 bits a channel.
    private val count = IntArray(BINS)
    private val sumR = LongArray(BINS); private val sumG = LongArray(BINS); private val sumB = LongArray(BINS)
    private val nearest = ShortArray(BINS)
    private val palette = IntArray(COLORS)
    private var colors = 0

    init {
        require(width in 1..0xFFFF && height in 1..0xFFFF)
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        short(width); short(height)
        out.write(0x70); out.write(0); out.write(0) // no shared colour table: each frame brings its own
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 11)); out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(3, 1, 0, 0, 0)) // loop for ever
    }

    /** Adds a frame of [pixels] (0xRRGGBB, row by row), shown for [centis] hundredths of a second. */
    fun frame(pixels: IntArray, centis: Int) {
        require(pixels.size == size)
        var left = width; var right = -1; var top = height; var bottom = -1
        java.util.Arrays.fill(count, 0)
        for (i in 0 until size) {
            if (!first && same(pixels[i], drawn[i])) { indexed[i] = CLEAR.toByte(); continue }
            val x = i % width; val y = i / width
            if (x < left) left = x; if (x > right) right = x
            if (y < top) top = y; bottom = y
            indexed[i] = 0
            val p = pixels[i]; val b = bin(p)
            if (count[b]++ == 0) { sumR[b] = 0; sumG[b] = 0; sumB[b] = 0 }
            sumR[b] += (p shr 16 and 255).toLong(); sumG[b] += (p shr 8 and 255).toLong(); sumB[b] += (p and 255).toLong()
        }
        // Nothing moved: one see-through pixel keeps the time.
        if (right < 0) { left = 0; right = 0; top = 0; bottom = 0; palette[0] = 0; colors = 1 } else {
            pickColors()
            java.util.Arrays.fill(nearest, -1)
            for (y in top..bottom) for (x in left..right) {
                val i = y * width + x
                if (indexed[i] == CLEAR.toByte()) continue
                drawn[i] = pixels[i]
                indexed[i] = colorAt(pixels[i], x, y).toByte()
            }
        }
        first = false
        write(left, top, right - left + 1, bottom - top + 1, centis.coerceIn(2, 0xFFFF))
    }

    fun finish() { out.write(0x3B); out.flush() }

    /** Compression noise isn't movement. Measured from the last drawn colour, so it can't add up. */
    private fun same(a: Int, b: Int) = abs((a shr 16 and 255) - (b shr 16 and 255)) <= STILL &&
        abs((a shr 8 and 255) - (b shr 8 and 255)) <= STILL && abs((a and 255) - (b and 255)) <= STILL

    private fun bin(p: Int) = (p shr 18 and 63 shl 12) or (p shr 10 and 63 shl 6) or (p shr 2 and 63)

    /** Median cut: the box holding the most, widest-spread colour is split until there are 255. */
    private fun pickColors() {
        val bins = IntArray(BINS).let { a -> var n = 0; for (b in 0 until BINS) if (count[b] > 0) a[n++] = b; a.copyOf(n) }
        class Box(val from: Int, val to: Int) {
            var axis = 0; var weight = 0L; var spread = 0
            init {
                val lo = intArrayOf(63, 63, 63); val hi = intArrayOf(0, 0, 0)
                for (k in from until to) {
                    weight += count[bins[k]]
                    for (c in 0..2) { val v = bins[k] shr (12 - 6 * c) and 63; if (v < lo[c]) lo[c] = v; if (v > hi[c]) hi[c] = v }
                }
                for (c in 0..2) if (hi[c] - lo[c] > spread) { spread = hi[c] - lo[c]; axis = c }
            }
            val score get() = if (to - from < 2) -1.0 else Math.sqrt(weight.toDouble()) * spread
        }
        val boxes = java.util.PriorityQueue<Box>(COLORS) { a, b -> b.score.compareTo(a.score) }
        boxes += Box(0, bins.size)
        while (boxes.size < COLORS) {
            val b = boxes.peek()
            if (b.score < 0) break
            boxes.poll()
            val shift = 12 - 6 * b.axis
            // Sorted along the widest channel (it goes in the high bits, the bin itself below).
            val keyed = LongArray(b.to - b.from) { k -> val v = bins[b.from + k]; ((v shr shift and 63).toLong() shl 32) or v.toLong() }
            keyed.sort()
            for (k in keyed.indices) bins[b.from + k] = keyed[k].toInt()
            var cut = b.from; var seen = 0L
            while (cut < b.to - 1) { seen += count[bins[cut]]; cut++; if (seen * 2 >= b.weight) break }
            boxes += Box(b.from, cut); boxes += Box(cut, b.to)
        }
        colors = 0
        for (b in boxes) {
            var r = 0L; var g = 0L; var bl = 0L
            for (k in b.from until b.to) { val v = bins[k]; r += sumR[v]; g += sumG[v]; bl += sumB[v] }
            palette[colors++] = ((r / b.weight).toInt() shl 16) or ((g / b.weight).toInt() shl 8) or (bl / b.weight).toInt()
        }
    }

    private fun colorAt(p: Int, x: Int, y: Int): Int {
        val d = DITHER[(y and 7) * 8 + (x and 7)]
        val r = ((p shr 16 and 255) + d).coerceIn(0, 255); val g = ((p shr 8 and 255) + d).coerceIn(0, 255); val b = ((p and 255) + d).coerceIn(0, 255)
        val key = (r shr 2 shl 12) or (g shr 2 shl 6) or (b shr 2)
        if (nearest[key] >= 0) return nearest[key].toInt()
        var best = 0; var bestD = Int.MAX_VALUE
        for (i in 0 until colors) {
            val c = palette[i]
            val dr = r - (c shr 16 and 255); val dg = g - (c shr 8 and 255); val db = b - (c and 255)
            val dist = 3 * dr * dr + 6 * dg * dg + db * db // the eye minds green most, blue least
            if (dist < bestD) { bestD = dist; best = i }
        }
        nearest[key] = best.toShort()
        return best
    }

    private fun write(left: Int, top: Int, w: Int, h: Int, centis: Int) {
        // Keep the last frame underneath; the last colour is see-through.
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0x05)); short(centis); out.write(CLEAR); out.write(0)
        out.write(0x2C); short(left); short(top); short(w); short(h)
        out.write(0x87) // its own 256 colours
        val table = ByteArray(768)
        for (i in 0 until colors) {
            table[i * 3] = (palette[i] shr 16).toByte(); table[i * 3 + 1] = (palette[i] shr 8).toByte(); table[i * 3 + 2] = palette[i].toByte()
        }
        out.write(table)
        lzw(left, top, w, h)
    }

    private fun short(v: Int) { out.write(v and 255); out.write(v shr 8 and 255) }

    // LZW, as GIF packs it: codes from 9 to 12 bits, low bits first, in blocks of up to 255 bytes.
    private val keys = IntArray(HASH)
    private val codes = ShortArray(HASH)
    private val block = ByteArray(256)

    private fun lzw(left: Int, top: Int, w: Int, h: Int) {
        out.write(8)
        var used = 0; var bits = 0; var held = 0
        fun byte(b: Int) { block[++used] = b.toByte(); if (used == 255) { block[0] = -1; out.write(block, 0, 256); used = 0 } }
        var width = 9; var next = END + 1
        fun code(c: Int) { bits = bits or (c shl held); held += width; while (held >= 8) { byte(bits and 255); bits = bits ushr 8; held -= 8 } }
        fun reset() { java.util.Arrays.fill(keys, -1); next = END + 1; }
        reset(); code(RESET)
        var prefix = -1
        for (y in top until top + h) for (x in left until left + w) {
            val c = indexed[y * this.width + x].toInt() and 255
            if (prefix < 0) { prefix = c; continue }
            val key = (prefix shl 8) or c
            var slot = (key * -0x61c88647 ushr 19) and (HASH - 1)
            while (keys[slot] != -1 && keys[slot] != key) slot = (slot + 1) and (HASH - 1)
            if (keys[slot] == key) { prefix = codes[slot].toInt(); continue }
            code(prefix)
            if (next < 4096) {
                keys[slot] = key; codes[slot] = next.toShort()
                if (next == (1 shl width) && width < 12) width++
                next++
            } else { code(RESET); reset(); width = 9 }
            prefix = c
        }
        code(prefix)
        // The reader adds one more entry before it sees the end.
        if (next == (1 shl width) && width < 12) width++
        code(END)
        if (held > 0) byte(bits and 255)
        if (used > 0) { block[0] = used.toByte(); out.write(block, 0, used + 1) }
        out.write(0)
    }

    private companion object {
        const val COLORS = 255
        const val CLEAR = 255
        const val BINS = 1 shl 18
        const val STILL = 5
        const val RESET = 256
        const val END = 257
        const val HASH = 8192

        /** An 8×8 Bayer pattern, about ±6 levels. */
        val DITHER = IntArray(64) { i ->
            val x = i and 7; val y = i shr 3; val q = x xor y
            val v = ((q and 1) shl 5) or ((y and 1) shl 4) or ((q and 2) shl 2) or ((y and 2) shl 1) or ((q and 4) shr 1) or ((y and 4) shr 2)
            Math.round((v - 31.5f) * 12f / 64f)
        }
    }
}
