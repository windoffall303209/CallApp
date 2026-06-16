package com.example.touchapplauncher.voice.mfcc

import java.nio.ByteBuffer
import java.nio.ByteOrder

object MfccCodec {
    private const val VERSION = 1

    fun encode(frames: Array<FloatArray>): ByteArray {
        val frameCount = frames.size
        val coefficientCount = frames.firstOrNull()?.size ?: 0
        val buffer = ByteBuffer
            .allocate(12 + frameCount * coefficientCount * 4)
            .order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(VERSION)
        buffer.putInt(frameCount)
        buffer.putInt(coefficientCount)
        frames.forEach { frame ->
            require(frame.size == coefficientCount) { "All MFCC frames must have the same coefficient count" }
            frame.forEach { value -> buffer.putFloat(value) }
        }
        return buffer.array()
    }

    fun decode(blob: ByteArray): Array<FloatArray> {
        if (blob.size < 12) return emptyArray()
        val buffer = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
        val version = buffer.int
        require(version == VERSION) { "Unsupported MFCC blob version: $version" }
        val frameCount = buffer.int.coerceAtLeast(0)
        val coefficientCount = buffer.int.coerceAtLeast(0)
        if (frameCount == 0 || coefficientCount == 0) return emptyArray()
        return Array(frameCount) {
            FloatArray(coefficientCount) {
                if (buffer.remaining() >= 4) buffer.float else 0f
            }
        }
    }
}
