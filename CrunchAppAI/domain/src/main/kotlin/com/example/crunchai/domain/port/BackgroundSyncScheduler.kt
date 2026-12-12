package com.example.crunchai.domain.port

/**
 * Планировщик фоновой отправки событий.
 *
 * Реализация в слое data использует WorkManager, чтобы не держать Android API в domain.
 */
interface BackgroundSyncScheduler {
    /** Ставит одноразовую задачу синхронизации сразу. */
    fun enqueueNow()

    /** Гарантирует периодическую синхронизацию (минимум раз в 15 минут). */
    fun ensurePeriodic()
}
