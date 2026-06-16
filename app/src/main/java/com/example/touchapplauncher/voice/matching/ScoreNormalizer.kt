package com.example.touchapplauncher.voice.matching

import kotlin.math.exp

class ScoreNormalizer(
    private val alpha: Float = 0.32f
) {
    fun toScore(distance: Float): Float {
        if (!distance.isFinite()) return 0f
        return (100f * exp(-alpha * distance)).coerceIn(0f, 100f)
    }
}
