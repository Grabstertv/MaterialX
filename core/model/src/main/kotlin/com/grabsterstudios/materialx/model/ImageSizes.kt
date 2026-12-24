package com.grabsterstudios.materialx.model

/** How sharp photos load in lists ("Photo quality" in Feed settings). */
enum class PhotoQuality { Auto, Sharp, Saver }

/**
 * X keeps every photo and video thumbnail at a few sizes, picked with `?name=` (D78). [pick]
 * chooses the smallest one that still looks sharp where it's shown.
 */
object ImageSizes {
    /** X's sizes by the longest side they reach, smallest first. */
    private val SIZES = listOf("small" to 680, "medium" to 1200, "large" to 2048)

    /** A picture may be stretched this much before a bigger one is worth its data. */
    private const val STRETCH = 1.15f

    private val NAME = Regex("""([?&]name=)small\b""")

    /** A pbs.twimg.com link at X's small size: the only kind that has bigger versions to pick from. */
    fun hasSizes(url: String): Boolean = url.contains("pbs.twimg.com/") && NAME.containsMatchIn(url)

    /**
     * The longest side, in pixels, a [width]×[height] picture needs to fill a [boxWidth]×[boxHeight]
     * cell without being stretched. Unknown picture sizes count as the cell's own shape.
     */
    fun longestSide(boxWidth: Int, boxHeight: Int, width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return maxOf(boxWidth, boxHeight)
        val scale = maxOf(boxWidth.toFloat() / width, boxHeight.toFloat() / height)
        return (scale * maxOf(width, height)).toInt()
    }

    /** [url] at the size for a picture whose longest side shows at [longestPx]; as is with [saver]. */
    fun pick(url: String, longestPx: Int, saver: Boolean): String {
        if (saver || !hasSizes(url)) return url
        val name = SIZES.firstOrNull { (_, side) -> side * STRETCH >= longestPx }?.first ?: SIZES.last().first
        return NAME.replace(url) { it.groupValues[1] + name }
    }

    /** Where [url]'s size ranks among X's (bigger is sharper). */
    fun rank(url: String): Int = SIZES.indexOfFirst { (name, _) -> Regex("""[?&]name=$name\b""").containsMatchIn(url) }
}
