package com.example.touchapplauncher.voice.matching

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

class DtwMatcher(
    private val bandRatio: Float = 0.20f
) {
    fun distance(a: Array<FloatArray>, b: Array<FloatArray>, abandonAbove: Float = Float.POSITIVE_INFINITY): Float {
        if (a.isEmpty() || b.isEmpty()) return Float.POSITIVE_INFINITY
        val n = a.size
        val m = b.size
        val band = maxOf(abs(n - m), (maxOf(n, m) * bandRatio).toInt())
        var previous = FloatArray(m + 1) { Float.POSITIVE_INFINITY }
        var current = FloatArray(m + 1) { Float.POSITIVE_INFINITY }
        previous[0] = 0f

        for (i in 1..n) {
            current.fill(Float.POSITIVE_INFINITY)
            val start = maxOf(1, i - band)
            val end = min(m, i + band)
            var rowBest = Float.POSITIVE_INFINITY
            for (j in start..end) {
                val cost = frameDistance(a[i - 1], b[j - 1])
                val bestPrevious = min(previous[j], min(current[j - 1], previous[j - 1]))
                current[j] = cost + bestPrevious
                if (current[j] < rowBest) rowBest = current[j]
            }
            if (rowBest / i > abandonAbove) return Float.POSITIVE_INFINITY
            val temp = previous
            previous = current
            current = temp
        }

        return previous[m] / maxOf(n, m)
    }

    private fun frameDistance(a: FloatArray, b: FloatArray): Float {
        val size = min(a.size, b.size)
        if (size == 0) return Float.POSITIVE_INFINITY
        var sum = 0f
        for (i in 0 until size) {
            val weight = if (i == 0) 0.6f else 1f
            val diff = a[i] - b[i]
            sum += weight * diff * diff
        }
        return sqrt(sum / size)
    }
}
