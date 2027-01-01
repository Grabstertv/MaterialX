package com.grabsterstudios.materialx.ui.post

/**
 * How wide the buttons sharing a row's width are (D99): all the same, together exactly [total] with [gap] between
 * them. A button whose content needs more ([needs]) gets that, and the others share what's left. In a tighter
 * row each gives up its spare room in step, down to [least] (D102).
 */
internal fun actionWidths(total: Float, gap: Float, needs: List<Float>, least: List<Float> = needs.map { 0f }): List<Float> {
    if (needs.isEmpty()) return emptyList()
    val room = (total - gap * (needs.size - 1)).coerceAtLeast(0f)
    val sum = needs.sum()
    // Not enough for everyone: each gives in by the same part (the numbers then shrink to fit).
    if (sum >= room) {
        val bottom = least.sum()
        if (bottom >= room || bottom >= sum) return needs.map { it / sum * room }
        val part = (room - bottom) / (sum - bottom)
        return needs.mapIndexed { i, n -> least[i] + (n - least[i]) * part }
    }
    val wide = BooleanArray(needs.size)
    while (true) {
        val rest = room - needs.filterIndexed { i, _ -> wide[i] }.sum()
        val even = rest / wide.count { !it }
        var more = false
        needs.forEachIndexed { i, n -> if (!wide[i] && n > even) { wide[i] = true; more = true } }
        if (!more) return needs.mapIndexed { i, n -> if (wide[i]) n else even }
    }
}

/** Whether buttons needing [needs] fit in [total] with [gap] between them (D102). */
internal fun actionsFit(total: Float, gap: Float, needs: List<Float>): Boolean =
    needs.sum() + gap * (needs.size - 1) <= total
