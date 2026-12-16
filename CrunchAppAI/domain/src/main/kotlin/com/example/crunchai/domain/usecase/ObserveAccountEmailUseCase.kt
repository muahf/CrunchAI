package com.example.crunchai.domain.usecase

import com.example.crunchai.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Почта текущего аккаунта для подписи на экранах. */
class ObserveAccountEmailUseCase
@Inject
constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Flow<String?> = authRepository.observeUserEmail()
}
