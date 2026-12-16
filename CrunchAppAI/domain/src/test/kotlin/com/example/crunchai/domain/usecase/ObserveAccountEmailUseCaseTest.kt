package com.example.crunchai.domain.usecase

import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.UserSession
import com.example.crunchai.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ObserveAccountEmailUseCaseTest {
    @Test
    fun `отдаёт почту из репозитория`() = runTest {
        val auth = object : AuthRepository {
            override suspend fun signUp(email: String, password: String, role: DeviceRole, deviceName: String) =
                DomainResult.Success(UserSession("u", email, "d", role, "t"))

            override suspend fun logIn(email: String, password: String, role: DeviceRole, deviceName: String) =
                DomainResult.Success(UserSession("u", email, "d", role, "t"))

            override fun observeUserEmail(): Flow<String?> = flowOf("owner@example.com")
        }
        val emails = ObserveAccountEmailUseCase(auth)().toList()
        assertEquals(listOf("owner@example.com"), emails)
    }
}
