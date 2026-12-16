package com.crunchai.data.hardware

import com.example.crunchai.domain.port.AudioClipEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject

class PcmWavEncoder
    @Inject
    constructor() : AudioClipEncoder {
        override fun encodeWav(samples: FloatArray): ByteArray {
            val dataSize = samples.size * 2
            val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put(RIFF)
            buffer.putInt(36 + dataSize)
            buffer.put(WAVE)
            buffer.put(FMT)
            buffer.putInt(16)
            buffer.putShort(1)
            buffer.putShort(1)
            buffer.putInt(SAMPLE_RATE_HZ)
            buffer.putInt(SAMPLE_RATE_HZ * 2)
            buffer.putShort(2)
            buffer.putShort(16)
            buffer.put(DATA)
            buffer.putInt(dataSize)
            for (sample in samples) {
                val pcm = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                buffer.putShort(pcm)
            }
            return buffer.array()
        }

        private companion object {
            val RIFF = "RIFF".toByteArray()
            val WAVE = "WAVE".toByteArray()
            val FMT = "fmt ".toByteArray()
            val DATA = "data".toByteArray()
            const val SAMPLE_RATE_HZ = 16_000
        }
    }
