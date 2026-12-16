package com.example.crunchai.domain.port

/** Напоминание взвесить питомца примерно раз в неделю. */
interface WeightReminderScheduler {
    fun ensureWeekly()
}
