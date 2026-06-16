package com.example.touchapplauncher.voice.audio

data class RecordedAudio(
    val samples: FloatArray,
    val durationMs: Long,
    val sampleRate: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as RecordedAudio
        if (!samples.contentEquals(other.samples)) return false
        if (durationMs != other.durationMs) return false
        return sampleRate == other.sampleRate
    }

    override fun hashCode(): Int {
        var result = samples.contentHashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + sampleRate
        return result
    }
}
