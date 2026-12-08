package com.grabsterstudios.materialx.network

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Generates the `x-client-transaction-id` header that x.com's web client attaches to API calls.
 * Some endpoints (e.g. SearchTimeline) answer 404 without a valid one.
 *
 * Layout (verified against the live site 2026-12-08):
 *   base64NoPad( r, (keyBytes ‖ timeLE32 ‖ sha256("$method!$path!$time" + KEYWORD + animationKey)[0..16) ‖ 3) xor r )
 *
 * Inputs come from the x.com home page HTML (`twitter-site-verification` meta + `loading-x-anim-*` SVGs)
 * and the `ondemand.s` chunk (byte indices). See docs/research/x-api-endpoints.md.
 */
class TransactionIdGenerator(
    private val keyBytes: ByteArray,
    val animationKey: String,
    private val random: () -> Int = { secureRandom.nextInt(256) },
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun generate(method: String, path: String): String = generate(method, path, timeNow(), random())

    fun generate(method: String, path: String, timeNow: Long, randomByte: Int): String {
        val time = timeNow.toInt()
        val timeBytes = ByteArray(4) { i -> ((time ushr (i * 8)) and 0xFF).toByte() }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest("$method!$path!$timeNow$KEYWORD$animationKey".toByteArray(Charsets.UTF_8))
        val payload = keyBytes + timeBytes + hash.copyOfRange(0, 16) + byteArrayOf(ADDITIONAL_RANDOM_NUMBER)
        val out = ByteArray(payload.size + 1)
        out[0] = randomByte.toByte()
        for (i in payload.indices) out[i + 1] = (payload[i].toInt() xor randomByte).toByte()
        return Base64.getEncoder().withoutPadding().encodeToString(out)
    }

    private fun timeNow(): Long = floor((clock() - EPOCH_OFFSET_MS) / 1000.0).toLong()

    companion object {
        private const val KEYWORD = "obfiowerehiring"
        private const val ADDITIONAL_RANDOM_NUMBER: Byte = 3
        private const val EPOCH_OFFSET_MS = 1682924400L * 1000
        private const val TOTAL_TIME = 4096.0
        private val secureRandom = SecureRandom()

        /**
         * @param verificationKey content of `<meta name="twitter-site-verification">`
         * @param frames the `d` attribute of the second path in each `loading-x-anim-N` svg, in document order
         * @param indices `(x[N], 16)` indices from the ondemand.s chunk: first = row index, rest = key byte indices
         */
        fun create(verificationKey: String, frames: List<String>, indices: List<Int>): TransactionIdGenerator {
            require(indices.size >= 2) { "need at least 2 indices" }
            val keyBytes = Base64.getDecoder().decode(verificationKey)
            val frameD = frames[(keyBytes[5].toInt() and 0xFF) % frames.size]
            val rows = parseFrameRows(frameD)
            return TransactionIdGenerator(keyBytes, animationKey(keyBytes, rows, indices))
        }

        /** "M 10,30 C 12,190 122,119 ... C ..." → one int row per "C" segment. */
        fun parseFrameRows(d: String): List<List<Int>> =
            d.substring(9).split("C").map { seg ->
                seg.replace(Regex("[^\\d]+"), " ").trim().split(" ").filter { it.isNotEmpty() }.map { it.toInt() }
            }

        fun animationKey(keyBytes: ByteArray, rows: List<List<Int>>, indices: List<Int>): String {
            fun kb(i: Int) = keyBytes[i].toInt() and 0xFF
            val rowIndex = kb(indices[0]) % 16
            var frameTime = indices.drop(1).fold(1L) { acc, i -> acc * (kb(i) % 16) }
            frameTime = jsRound(frameTime / 10.0) * 10
            return animate(rows[rowIndex], frameTime / TOTAL_TIME)
        }

        internal fun animate(row: List<Int>, targetTime: Double): String {
            val fromColor = doubleArrayOf(row[0].toDouble(), row[1].toDouble(), row[2].toDouble(), 1.0)
            val toColor = doubleArrayOf(row[3].toDouble(), row[4].toDouble(), row[5].toDouble(), 1.0)
            val toRotation = solve(row[6].toDouble(), 60.0, 360.0, rounding = true)
            val curves = row.drop(7).mapIndexed { i, v -> solve(v.toDouble(), if (i % 2 == 1) -1.0 else 0.0, 1.0, false) }
            val value = cubicValue(curves, targetTime)
            val color = DoubleArray(4) { i -> (fromColor[i] * (1 - value) + toColor[i] * value).coerceAtLeast(0.0) }
            val rotation = toRotation * value
            val rad = Math.toRadians(rotation)
            val matrix = doubleArrayOf(cos(rad), -sin(rad), sin(rad), cos(rad))

            val sb = StringBuilder()
            for (i in 0 until 3) sb.append(jsRound(color[i]).toString(16))
            for (m in matrix) {
                var r = round2(m)
                if (r < 0) r = -r
                val hex = floatToHex(r)
                sb.append(
                    when {
                        hex.startsWith(".") -> "0$hex".lowercase()
                        hex.isEmpty() -> "0"
                        else -> hex
                    },
                )
            }
            sb.append("0").append("0")
            return sb.toString().replace(".", "").replace("-", "")
        }

        private fun solve(value: Double, min: Double, max: Double, rounding: Boolean): Double {
            val r = value * (max - min) / 255 + min
            return if (rounding) floor(r) else round2(r)
        }

        /** JS-style Math.round(x * 100) / 100. */
        private fun round2(x: Double): Double = jsRound(x * 100).toDouble() / 100

        /** JS Math.round: rounds half up (towards +∞). */
        private fun jsRound(x: Double): Long = floor(x + 0.5).roundToLong()

        private fun calc(a: Double, b: Double, m: Double) =
            3.0 * a * (1 - m) * (1 - m) * m + 3.0 * b * (1 - m) * m * m + m * m * m

        internal fun cubicValue(c: List<Double>, t: Double): Double {
            if (t <= 0.0) {
                var g = 0.0
                if (c[0] > 0.0) g = c[1] / c[0] else if (c[1] == 0.0 && c[2] > 0.0) g = c[3] / c[2]
                return g * t
            }
            if (t >= 1.0) {
                var g = 0.0
                if (c[2] < 1.0) g = (c[3] - 1.0) / (c[2] - 1.0) else if (c[2] == 1.0 && c[0] < 1.0) g = (c[1] - 1.0) / (c[0] - 1.0)
                return 1.0 + g * (t - 1.0)
            }
            var start = 0.0
            var end = 1.0
            var mid = 0.0
            while (start < end) {
                mid = (start + end) / 2
                val x = calc(c[0], c[2], mid)
                if (abs(t - x) < 0.00001) return calc(c[1], c[3], mid)
                if (x < t) start = mid else end = mid
            }
            return calc(c[1], c[3], mid)
        }

        /** Port of the reference float→hex conversion (integer part base-16, then fractional digits). */
        internal fun floatToHex(input: Double): String {
            var x = input
            val result = StringBuilder()
            var quotient = x.toLong()
            var fraction = x - quotient
            while (quotient > 0) {
                quotient = (x / 16).toLong()
                val remainder = (x - quotient.toDouble() * 16).toInt()
                result.insert(0, if (remainder > 9) (remainder + 55).toChar() else ('0' + remainder))
                x = quotient.toDouble()
            }
            if (fraction == 0.0) return result.toString()
            result.append('.')
            while (fraction > 0) {
                fraction *= 16
                val integer = fraction.toInt()
                fraction -= integer
                result.append(if (integer > 9) (integer + 55).toChar() else ('0' + integer))
            }
            return result.toString()
        }
    }
}
