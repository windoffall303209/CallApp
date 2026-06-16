package com.example.touchapplauncher.voice.mfcc

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

internal class MelFilterBank(
    private val sampleRate: Int,
    private val fftSize: Int,
    private val filterCount: Int,
    private val minHz: Float = 80f,
    private val maxHz: Float = sampleRate / 2f
) {
    private val filters: Array<FloatArray> = buildFilters()

    fun apply(powerSpectrum: FloatArray): FloatArray {
        return FloatArray(filterCount) { filterIndex ->
            var sum = 0f
            val filter = filters[filterIndex]
            for (i in filter.indices) {
                sum += powerSpectrum.getOrElse(i) { 0f } * filter[i]
            }
            ln(max(sum, 1e-10f)).toFloat()
        }
    }

    private fun buildFilters(): Array<FloatArray> {
        val bins = fftSize / 2 + 1
        val minMel = hzToMel(minHz)
        val maxMel = hzToMel(maxHz)
        val melPoints = FloatArray(filterCount + 2) { index ->
            minMel + (maxMel - minMel) * index / (filterCount + 1)
        }
        val binPoints = melPoints.map { mel ->
            floor((fftSize + 1) * melToHz(mel) / sampleRate).toInt().coerceIn(0, bins - 1)
        }

        return Array(filterCount) { filterIndex ->
            val filter = FloatArray(bins)
            val left = binPoints[filterIndex]
            val center = binPoints[filterIndex + 1]
            val right = binPoints[filterIndex + 2]

            if (center > left) {
                for (bin in left until center) {
                    filter[bin] = (bin - left).toFloat() / (center - left)
                }
            }
            if (right > center) {
                for (bin in center until right) {
                    filter[bin] = (right - bin).toFloat() / (right - center)
                }
            }
            filter
        }
    }

    private fun hzToMel(hz: Float): Float = (2595.0 * kotlin.math.log10(1.0 + hz / 700.0)).toFloat()

    private fun melToHz(mel: Float): Float = (700.0 * (10.0.pow(mel / 2595.0) - 1.0)).toFloat()
}
