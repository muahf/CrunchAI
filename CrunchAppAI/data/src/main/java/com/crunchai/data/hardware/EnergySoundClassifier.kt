package com.crunchai.data.hardware

import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.AudioChunk
import com.example.crunchai.domain.port.Classification
import com.example.crunchai.domain.port.SoundClassifier
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Локальная классификация без YAMNet: по энергии и частоте пересечения нуля.
 * Тихий чанк отбрасывается (OTHER), иначе chew / lap / cough.
 */
class EnergySoundClassifier
    @Inject
    constructor() : SoundClassifier {
        override suspend fun classify(chunk: AudioChunk): Classification {
            val samples = chunk.samples
            if (samples.isEmpty()) return Classification(SoundType.OTHER, 0f)

            var energy = 0.0
            var peak = 0f
            var crossings = 0
            var previous = 0f
            for (sample in samples) {
                val a = abs(sample)
                if (a > peak) peak = a
                energy += sample * sample
                if (previous != 0f && sample != 0f && previous * sample < 0f) crossings++
                previous = sample
            }
            val rms = sqrt(energy / samples.size).toFloat()
            val zcr = crossings.toFloat() / samples.size
            val crestFactor = if (rms > 0.001f) peak / rms else 0f

            if (rms < SILENCE_RMS && peak < 0.10f) return Classification(SoundType.OTHER, 0f)

            return when {
                // Кашель: резкий импульс (высокий пик-фактор > 2.8 или пик > 0.15f)
                (peak > 0.15f && crestFactor > 2.8f) || (peak > 0.20f && zcr > 0.05f) ->
                    Classification(SoundType.COUGH, (0.70f + peak * 0.25f).coerceAtMost(0.98f))

                // Лай / резкий громкий звук
                peak > 0.45f && zcr < 0.10f ->
                    Classification(SoundType.BARK, (0.72f + peak * 0.25f).coerceAtMost(0.98f))

                // Мурлыканье: ровный тихий гул без резкого пика. Громкий пик остаётся лаем.
                rms in 0.02f..0.12f && zcr < 0.08f && crestFactor < 2.0f && peak < 0.20f ->
                    Classification(SoundType.PURR, (0.68f + rms).coerceAtMost(0.9f), "Мурчание")

                // Жевание: средняя энергия, умеренный ZCR
                rms in 0.025f..0.25f && zcr < 0.15f ->
                    Classification(SoundType.CHEW, (0.65f + rms).coerceAtMost(0.93f))

                // Лакание: специфические тихие всплески
                rms in 0.015f..0.04f && zcr in 0.03f..0.09f ->
                    Classification(SoundType.LAP, (0.63f + rms * 0.8f).coerceAtMost(0.90f))

                // Все остальные фоновые шумы комнаты отбрасываются (OTHER)
                else ->
                    Classification(SoundType.OTHER, 0f)
            }
        }

        private companion object {
            const val SILENCE_RMS = 0.012f
        }
    }
