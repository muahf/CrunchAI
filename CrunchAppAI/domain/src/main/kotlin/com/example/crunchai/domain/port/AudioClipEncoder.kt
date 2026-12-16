package com.example.crunchai.domain.port

/** PCM float −1..1 → WAV 16 kHz mono. */
interface AudioClipEncoder {
    fun encodeWav(samples: FloatArray): ByteArray
}
