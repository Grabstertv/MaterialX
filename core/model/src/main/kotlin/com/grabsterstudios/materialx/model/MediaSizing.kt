package com.grabsterstudios.materialx.model

/** Sizes for showing media uncropped ("Uncropped media" setting). */
object MediaSizing {
    /** Width / height, or null when X didn't say. */
    fun ratio(m: Media): Float? = if (m.width > 0 && m.height > 0) m.width.toFloat() / m.height else null

    /**
     * The height that shows every item whole at [widthPx]: the tallest one (narrowest ratio)
     * decides, so none is cut. Never more than [maxPx]; [fallback] when no item has a size.
     */
    fun height(widthPx: Float, ratios: List<Float?>, maxPx: Float, fallback: Float = 16f / 9): Float {
        val r = ratios.filterNotNull().filter { it > 0f }.minOrNull() ?: fallback
        return (widthPx / r).coerceAtMost(maxPx)
    }
}
