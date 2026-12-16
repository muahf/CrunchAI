package com.example.crunchai.domain.usecase

import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.fakes.FakeSoundFeedRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class ListRecentSoundsUseCaseTest {
    @Test
    fun `статус эфира и список звуков читаются из репозитория`() = runTest {
        val useCase = ListRecentSoundsUseCase(FakeSoundFeedRepository())
        assertTrue(useCase.liveStatus() is DomainResult.Success)
        assertTrue(useCase() is DomainResult.Success)
    }
}
