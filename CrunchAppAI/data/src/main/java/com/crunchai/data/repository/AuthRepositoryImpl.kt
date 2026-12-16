package com.crunchai.data.repository

import com.crunchai.data.local.datastore.SessionPreferencesDataSource
import com.crunchai.data.local.db.CrunchDatabase
import com.crunchai.data.remote.api.CrunchApi
import com.crunchai.data.remote.dto.AuthRequestDto
import com.crunchai.data.remote.dto.AuthResponseDto
import com.crunchai.data.remote.network.safeApiCall
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.UserSession
import com.example.crunchai.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class AuthRepositoryImpl
    @Inject
    constructor(
        private val api: CrunchApi,
        private val session: SessionPreferencesDataSource,
        private val database: CrunchDatabase,
    ) : AuthRepository {
        override suspend fun signUp(
            email: String,
            password: String,
            role: DeviceRole,
            deviceName: String,
        ): DomainResult<UserSession> =
            auth(
                role = role,
                isSignUp = true,
                call = { api.signUp(AuthRequestDto(email, password, role.name.lowercase(), deviceName)) },
            )

        override suspend fun logIn(
            email: String,
            password: String,
            role: DeviceRole,
            deviceName: String,
        ): DomainResult<UserSession> =
            auth(
                role = role,
                isSignUp = false,
                call = { api.logIn(AuthRequestDto(email, password, role.name.lowercase(), deviceName)) },
            )

        override fun observeUserEmail(): Flow<String?> = session.userEmailFlow

        private suspend fun auth(
            role: DeviceRole,
            isSignUp: Boolean,
            call: suspend () -> AuthResponseDto,
        ): DomainResult<UserSession> {
            val result = safeApiCall { call() }
            if (result is DomainResult.Success) {
                val dto = result.value
                val previousEmail = session.userEmailFlow.firstOrNull()?.trim()?.lowercase()
                val nextEmail = dto.user.email.trim().lowercase()
                val isAccountSwitch = previousEmail != null && previousEmail != nextEmail

                if (isSignUp || isAccountSwitch) {
                    database.clearAccountData()
                }

                session.saveAuth(token = dto.token, role = role, email = dto.user.email)
                return DomainResult.Success(
                    UserSession(
                        userId = dto.user.id,
                        email = dto.user.email,
                        deviceId = dto.device.id,
                        role = role,
                        token = dto.token,
                        accountType = dto.user.accountType,
                    ),
                )
            }
            @Suppress("UNCHECKED_CAST")
            return result as DomainResult.Failure
        }
    }
