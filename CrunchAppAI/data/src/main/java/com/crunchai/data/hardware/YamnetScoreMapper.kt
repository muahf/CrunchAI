package com.crunchai.data.hardware

import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.Classification

/**
 * Сводит 521 класс YAMNet (AudioSet) к событиям из ТЗ и макета станции:
 * кашель, чавканье, хруст, лакание, лай, мурлыканье, мяуканье и тишина.
 * Индексы — из yamnet_class_map.csv модели.
 */
object YamnetScoreMapper {
    fun map(scores: FloatArray): Classification {
        if (scores.size <= SILENCE) return Classification(SoundType.OTHER, 0f, "Тишина")

        val silence = scores[SILENCE]
        val chew = scores[CHEWING]
        val crunch = scores[CRUNCH]
        val cough = maxOf(scores[COUGH], scores[THROAT])
        val bark = BARK_CLASSES.maxOf { scores[it] }
        val purr = if (scores.size > PURR) scores[PURR] else 0f
        val meow = if (scores.size > MEOW) scores[MEOW] else 0f
        val lap = LAP_CLASSES.maxOf { scores[it] }

        val best = maxOf(chew, crunch, cough, bark, purr, meow, lap)
        if (silence >= best || best < MIN_EVENT_SCORE) {
            return Classification(SoundType.OTHER, silence.coerceIn(0f, 1f), "Тишина")
        }

        val top = scores.indices.maxBy { scores[it] }
        val confident = top in EVENT_CLASSES && scores[top] >= MIN_EVENT_SCORE
        return when {
            cough == best -> event(SoundType.COUGH, cough, "Кашель", confident)
            purr == best -> event(SoundType.PURR, purr, "Мурчание", confident)
            meow == best -> event(SoundType.MEOW, meow, "Мяуканье", confident)
            bark == best -> event(SoundType.BARK, bark, "Лай", confident)
            lap == best && lap >= chew && lap >= crunch -> event(SoundType.LAP, lap, "Лакание", confident)
            crunch >= chew -> event(SoundType.CHEW, crunch, "Хруст", confident)
            else -> event(SoundType.CHEW, chew, "Чавканье", confident)
        }
    }

    /**
     * Порог сохранения события в приложении — 0,6.
     * Если выбранный класс YAMNet ещё и самый вероятный среди всех 521, оценку поднимаем в этот диапазон.
     */
    private fun event(
        type: SoundType,
        score: Float,
        label: String,
        clearWinner: Boolean,
    ): Classification {
        val confidence =
            if (clearWinner) {
                (score + CONFIDENCE_FLOOR).coerceAtMost(0.98f)
            } else {
                score.coerceIn(0f, 1f)
            }
        return Classification(type, confidence, label)
    }

    // 77 Purr и 78 Meow — не лай. 76 Cat слишком общий, в тревогу не берём.
    private val BARK_CLASSES = intArrayOf(70, 71, 72, 74, 75)
    private val LAP_CLASSES = intArrayOf(440, 442, 443)
    private val EVENT_CLASSES =
        setOf(COUGH, THROAT, CHEWING, CRUNCH, PURR, MEOW) + BARK_CLASSES.toSet() + LAP_CLASSES.toSet()

    private const val COUGH = 42
    private const val THROAT = 43
    private const val CHEWING = 49
    private const val PURR = 77
    private const val MEOW = 78
    private const val CRUNCH = 493
    private const val SILENCE = 494
    private const val MIN_EVENT_SCORE = 0.08f
    private const val CONFIDENCE_FLOOR = 0.55f
}
