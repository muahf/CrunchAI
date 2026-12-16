package com.crunchai.presentation.common

import com.example.crunchai.domain.common.DomainError

fun DomainError.toUserMessage(): String =
    when (this) {
        is DomainError.Validation -> "$field: $reason"
        DomainError.Unauthorized -> "Сессия истекла. Войдите заново"
        DomainError.Forbidden -> "Недостаточно прав для этого действия"
        DomainError.NotFound -> "Данные не найдены"
        DomainError.Conflict -> "Конфликт данных"
        DomainError.PairingKeyExpired -> "Срок действия ключа сопряжения истёк"
        DomainError.TooLarge -> "Слишком большой объём данных"
        DomainError.RateLimited -> "Слишком много запросов. Попробуйте позже"
        DomainError.AiUnavailable -> "ИИ-сервис временно недоступен. Нажмите «Повторить»."
        DomainError.Offline -> "Нет интернета. Проверьте сеть и нажмите «Повторить»."
        is DomainError.Server ->
            message?.takeIf { it.isNotBlank() }
                ?: "Сервер временно недоступен (ошибка 5xx). Нажмите «Повторить»."
        is DomainError.Unknown -> cause?.localizedMessage ?: "Неизвестная ошибка. Нажмите «Повторить»."
    }
