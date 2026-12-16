package com.example.crunchai.domain.port

import com.example.crunchai.domain.model.SoundType

/**
 * Показывает локальное уведомление о важном звуке (кашель и т.п.).
 *
 * Контракт принадлежит domain, чтобы экраны и use case не зависели от NotificationManager.
 */
interface AlertNotifier {
    fun notifySound(
        type: SoundType,
        title: String,
        body: String,
        notificationId: Int = type.ordinal + 100,
    )

    /** Напоминание, не привязанное к звуковому событию (например, взвешивание). */
    fun notifyReminder(title: String, body: String)
}
