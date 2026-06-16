package com.example.touchapplauncher.voice.mfcc

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max

class MfccExtractor(
    private val sampleRate: Int = 16_000,
    private val frameLengthMs: Int = 25,
    private val hopLengthMs: Int = 10,
    private val fftSize: Int = 512,
    private val melFilterCount: Int = 26,
    private val coefficientCount: Int = 13,
    private val preEmphasis: Float = 0.97f
) {
    private val frameLength = sampleRate * frameLengthMs / 1000
    private val hopLength = sampleRate * hopLengthMs / 1000
    private val window = FloatArray(frameLength) { index ->
        (0.54 - 0.46 * cos(2.0 * PI * index / max(1, frameLength - 1))).toFloat()
    }
    private val melFilterBank = MelFilterBank(sampleRate, fftSize, melFilterCount)
    private val dct = Dct(melFilterCount, coefficientCount)

    fun extract(samples: FloatArray): Array<FloatArray> {
        if (samples.isEmpty()) return emptyArray()
        val emphasized = preEmphasize(samples)
        val frameCount = if (emphasized.size <= frameLength) {
            1
        } else {
            1 + (emphasized.size - frameLength + hopLength - 1) / hopLength
        }

        val result = Array(frameCount) { frameIndex ->
            val frame = FloatArray(fftSize)
            val start = frameIndex * hopLength
            for (i in 0 until frameLength) {
                val sourceIndex = start + i
                if (sourceIndex < emphasized.size) {
                    frame[i] = emphasized[sourceIndex] * window[i]
                }
            }
            val spectrum = Fft.powerSpectrum(frame, fftSize)
            val mel = melFilterBank.apply(spectrum)
            dct.transform(mel)
        }

        applyCepstralMeanNormalization(result)
        return result
    }

    private fun preEmphasize(samples: FloatArray): FloatArray {
        val output = FloatArray(samples.size)
        if (samples.isEmpty()) return output
        output[0] = samples[0]
        for (i in 1 until samples.size) {
            output[i] = samples[i] - preEmphasis * samples[i - 1]
        }
        return output
    }

    private fun applyCepstralMeanNormalization(frames: Array<FloatArray>) {
        if (frames.isEmpty()) return
        val coeffs = frames.first().size
        val means = FloatArray(coeffs)
        frames.forEach { frame ->
            for (i in 0 until coeffs) means[i] += frame[i]
        }
        for (i in 0 until coeffs) means[i] /= frames.size
        frames.forEach { frame ->
            for (i in 0 until coeffs) frame[i] -= means[i]
        }
    }
}
