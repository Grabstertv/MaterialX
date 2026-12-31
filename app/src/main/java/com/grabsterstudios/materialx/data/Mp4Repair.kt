package com.grabsterstudios.materialx.data

import java.io.File
import java.io.RandomAccessFile

/**
 * X's newer videos and GIFs carry a small mistake: the "ctts" box (the order frames show in) has
 * its flags set, which the format doesn't allow. ExoPlayer ignores that; Android's own reader
 * refuses the whole file, so the gallery and most apps can't open it (D91). Clearing the flags in
 * place repairs it: the picture and sound aren't touched.
 */
object Mp4Repair {
    private val CONTAINERS = setOf("moov", "trak", "mdia", "minf", "stbl")

    /** Repairs [file] in place. Returns how many boxes were wrong; anything odd is left alone. */
    fun fix(file: File): Int = RandomAccessFile(file, "rw").use { f -> boxes(f, 0, f.length()) }

    private fun boxes(f: RandomAccessFile, from: Long, to: Long): Int {
        var at = from
        var fixed = 0
        while (at + 8 <= to) {
            f.seek(at)
            var size = f.readInt().toLong() and 0xffffffffL
            val type = ByteArray(4).also(f::readFully).toString(Charsets.ISO_8859_1)
            var head = 8L
            if (size == 1L && at + 16 <= to) { size = f.readLong(); head = 16 }
            if (size == 0L) size = to - at // reaches to the end
            if (size < head || size > to - at) return fixed
            if (type in CONTAINERS) fixed += boxes(f, at + head, at + size)
            else if (type == "ctts" && size >= head + 4) {
                // One byte of version, then three of flags.
                f.seek(at + head + 1)
                val flags = ByteArray(3).also(f::readFully)
                if (flags.any { it.toInt() != 0 }) {
                    f.seek(at + head + 1)
                    f.write(ByteArray(3))
                    fixed++
                }
            }
            at += size
        }
        return fixed
    }
}
