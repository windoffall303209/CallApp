package com.example.touchapplauncher.voice.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class VoiceRecorder(
    private val context: Context
) {
    suspend fun recordCommand(): RecordedAudio = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("RECORD_AUDIO permission is not granted")
        }

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = max(minBuffer, SAMPLE_RATE / 2)
        val readBuffer = ShortArray(READ_CHUNK_SAMPLES)
        val preRoll = ArrayDeque<Short>(PRE_ROLL_SAMPLES)
        val captured = ArrayList<Short>(SAMPLE_RATE * MAX_RECORD_MS / 1000)
        var hasSpeech = false
        var totalSamples = 0
        var speechSamples = 0
        var silenceSamples = 0
        var noiseFloor = 0.008f
        var calibrationChunks = 0

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Cannot initialize AudioRecord")
        }

        try {
            recorder.startRecording()
            while (totalSamples < MAX_RECORD_SAMPLES) {
                val read = recorder.read(readBuffer, 0, readBuffer.size)
                if (read <= 0) continue

                totalSamples += read
                val rms = rms(readBuffer, read)
                if (!hasSpeech && totalSamples <= CALIBRATION_SAMPLES) {
                    noiseFloor = ((noiseFloor * calibrationChunks) + rms) / (calibrationChunks + 1)
                    calibrationChunks++
                }

                val threshold = max(ABSOLUTE_START_THRESHOLD, noiseFloor * 3.5f)
                val isSpeech = rms >= threshold

                if (!hasSpeech) {
                    repeat(read) { index ->
                        if (preRoll.size == PRE_ROLL_SAMPLES) preRoll.removeFirst()
                        preRoll.addLast(readBuffer[index])
                    }

                    if (isSpeech) {
                        hasSpeech = true
                        captured.addAll(preRoll)
                        preRoll.clear()
                        repeat(read) { index -> captured.add(readBuffer[index]) }
                        speechSamples += read
                    }
                } else {
                    repeat(read) { index -> captured.add(readBuffer[index]) }
                    speechSamples += read
                    if (isSpeech) {
                        silenceSamples = 0
                    } else {
                        silenceSamples += read
                        if (silenceSamples >= SILENCE_SAMPLES) break
                    }
                }
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }

        if (!hasSpeech || captured.isEmpty()) {
            throw NoSpeechDetectedException()
        }

        val trimmed = trimSilence(captured)
        val samples = normalize(trimmed)
        if (samples.size < MIN_COMMAND_SAMPLES) {
            throw NoSpeechDetectedException()
        }

        RecordedAudio(
            samples = samples,
            durationMs = samples.size * 1000L / SAMPLE_RATE,
            sampleRate = SAMPLE_RATE
        )
    }

    private fun rms(buffer: ShortArray, size: Int): Float {
        var sum = 0.0
        for (i in 0 until size) {
            val value = buffer[i] / 32768.0
            sum += value * value
        }
        return sqrt(sum / max(1, size)).toFloat()
    }

    private fun trimSilence(samples: List<Short>): List<Short> {
        if (samples.isEmpty()) return samples
        val threshold = (32768 * TRIM_THRESHOLD).toInt()
        var start = 0
        while (start < samples.size && abs(samples[start].toInt()) < threshold) start++
        var end = samples.lastIndex
        while (end > start && abs(samples[end].toInt()) < threshold) end--
        val paddedStart = max(0, start - PRE_ROLL_SAMPLES / 2)
        val paddedEnd = minOf(samples.lastIndex, end + PRE_ROLL_SAMPLES / 2)
        return if (paddedStart <= paddedEnd) samples.subList(paddedStart, paddedEnd + 1) else emptyList()
    }

    private fun normalize(samples: List<Short>): FloatArray {
        if (samples.isEmpty()) return FloatArray(0)
        var peak = 1
        samples.forEach { peak = max(peak, abs(it.toInt())) }
        val gain = minOf(4.0f, 0.95f * 32768f / peak)
        return FloatArray(samples.size) { index ->
            (samples[index] * gain / 32768f).coerceIn(-1f, 1f)
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val READ_CHUNK_SAMPLES = 320
        private const val MAX_RECORD_MS = 3_000
        private const val MAX_RECORD_SAMPLES = SAMPLE_RATE * MAX_RECORD_MS / 1000
        private const val SILENCE_SAMPLES = SAMPLE_RATE
        private const val PRE_ROLL_SAMPLES = SAMPLE_RATE / 5
        private const val CALIBRATION_SAMPLES = SAMPLE_RATE / 5
        private const val ABSOLUTE_START_THRESHOLD = 0.025f
        private const val TRIM_THRESHOLD = 0.012f
        private const val MIN_COMMAND_SAMPLES = SAMPLE_RATE / 5
    }
}

class NoSpeechDetectedException : IllegalStateException("Không phát hiện âm thanh")
