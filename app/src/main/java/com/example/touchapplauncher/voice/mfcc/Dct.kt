package com.example.touchapplauncher.voice.mfcc

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

internal class Dct(
    private val inputSize: Int,
    private val outputSize: Int
) {
    private val basis: Array<FloatArray> = Array(outputSize) { coefficient ->
        FloatArray(inputSize) { index ->
            val scale = if (coefficient == 0) sqrt(1.0 / inputSize) else sqrt(2.0 / inputSize)
            (scale * cos(PI * coefficient * (index + 0.5) / inputSize)).toFloat()
        }
    }

    fun transform(input: FloatArray): FloatArray {
        return FloatArray(outputSize) { coefficient ->
            var sum = 0f
            for (index in 0 until inputSize) {
                sum += input[index] * basis[coefficient][index]
            }
            sum
        }
    }
}
