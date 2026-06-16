package com.example.touchapplauncher.voice.mfcc

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object Fft {
    fun powerSpectrum(input: FloatArray, fftSize: Int): FloatArray {
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)
        for (i in input.indices.coerceAtMost(fftSize)) real[i] = input[i]

        var j = 0
        for (i in 1 until fftSize) {
            var bit = fftSize shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        var length = 2
        while (length <= fftSize) {
            val angle = -2.0 * PI / length
            val wLengthReal = cos(angle).toFloat()
            val wLengthImag = sin(angle).toFloat()
            var i = 0
            while (i < fftSize) {
                var wReal = 1f
                var wImag = 0f
                val half = length / 2
                for (k in 0 until half) {
                    val evenIndex = i + k
                    val oddIndex = evenIndex + half
                    val oddReal = real[oddIndex] * wReal - imag[oddIndex] * wImag
                    val oddImag = real[oddIndex] * wImag + imag[oddIndex] * wReal
                    real[oddIndex] = real[evenIndex] - oddReal
                    imag[oddIndex] = imag[evenIndex] - oddImag
                    real[evenIndex] += oddReal
                    imag[evenIndex] += oddImag
                    val nextReal = wReal * wLengthReal - wImag * wLengthImag
                    wImag = wReal * wLengthImag + wImag * wLengthReal
                    wReal = nextReal
                }
                i += length
            }
            length = length shl 1
        }

        val bins = fftSize / 2 + 1
        return FloatArray(bins) { index ->
            real[index] * real[index] + imag[index] * imag[index]
        }
    }

    private fun IntRange.coerceAtMost(maxSize: Int): IntRange {
        val end = minOf(last, maxSize - 1)
        return if (end >= first) first..end else IntRange.EMPTY
    }
}
