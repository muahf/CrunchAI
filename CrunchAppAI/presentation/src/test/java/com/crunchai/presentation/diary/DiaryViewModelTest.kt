package com.crunchai.presentation.diary

import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.Anomaly
import com.example.crunchai.domain.model.AnomalyType
import com.example.crunchai.domain.model.DiaryDay
import com.example.crunchai.domain.model.DiaryPeriod
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.repository.DiaryRepository
import com.example.crunchai.domain.usecase.GetDiaryUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load populates week diary and clears loading`() =
        runTest(dispatcher) {
            val expectedMeal =
                Meal(
                    id = "m1",
                    startedAt = Instant.parse("2026-12-04T08:00:00Z"),
                    durationSeconds = 300,
                    calmIndex = 85,
                )
            val expectedAnomaly =
                Anomaly(
                    id = "a1",
                    type = AnomalyType.COUGH,
                    startedAt = Instant.parse("2026-12-04T09:00:00Z"),
                    durationSeconds = 5,
                )
            val day = DiaryDay(date = LocalDate.of(2026, 12, 4), mealsCount = 1, anomaliesCount = 1)
            val fakeRepo =
                FakeDiaryRepository(
                    mealsForPeriod = { DomainResult.Success(listOf(expectedMeal)) },
                    anomaliesForPeriod = { DomainResult.Success(listOf(expectedAnomaly)) },
                )

            val viewModel = DiaryViewModel(GetDiaryUseCase(fakeRepo))
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertFalse(ui.isLoading)
            assertFalse(ui.isOfflineBannerVisible)
            assertNull(ui.errorMessage)
            assertEquals(DiaryPeriod.WEEK, ui.period)
            assertEquals(listOf(expectedMeal), ui.meals)
            assertEquals(listOf(expectedAnomaly), ui.anomalies)
            assertEquals(85.0, ui.averageCalmIndex)
            assertEquals(1, day.mealsCount)
        }

    @Test
    fun `selectPeriod switches to month and reloads`() =
        runTest(dispatcher) {
            var lastRequestedPeriod: DiaryPeriod? = null
            val fakeRepo =
                FakeDiaryRepository(
                    mealsForPeriod = { period ->
                        lastRequestedPeriod = period
                        DomainResult.Success(emptyList())
                    },
                    anomaliesForPeriod = { DomainResult.Success(emptyList()) },
                )

            val viewModel = DiaryViewModel(GetDiaryUseCase(fakeRepo))
            advanceUntilIdle()

            viewModel.selectPeriod(DiaryPeriod.MONTH)
            advanceUntilIdle()

            assertEquals(DiaryPeriod.MONTH, lastRequestedPeriod)
            assertEquals(DiaryPeriod.MONTH, viewModel.state.value.period)
            assertTrue(viewModel.state.value.isEmpty)
        }

    @Test
    fun `offline without cache shows offline banner and error message`() =
        runTest(dispatcher) {
            val fakeRepo =
                FakeDiaryRepository(
                    mealsForPeriod = { DomainResult.Failure(DomainError.Offline) },
                    anomaliesForPeriod = { DomainResult.Failure(DomainError.Offline) },
                )

            val viewModel = DiaryViewModel(GetDiaryUseCase(fakeRepo))
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertFalse(ui.isLoading)
            assertTrue(ui.isOfflineBannerVisible)
            assertNotNull(ui.errorMessage)
        }

    @Test
    fun `offline with cached meals keeps data and shows banner without blocking error`() =
        runTest(dispatcher) {
            val cachedMeal =
                Meal(
                    id = "m1",
                    startedAt = Instant.parse("2026-12-04T08:00:00Z"),
                    durationSeconds = 180,
                    calmIndex = 75,
                )
            var callCount = 0
            val fakeRepo =
                FakeDiaryRepository(
                    mealsForPeriod = {
                        callCount++
                        if (callCount == 1) {
                            DomainResult.Success(listOf(cachedMeal))
                        } else {
                            DomainResult.Failure(DomainError.Offline)
                        }
                    },
                    anomaliesForPeriod = { DomainResult.Success(emptyList()) },
                )

            val viewModel = DiaryViewModel(GetDiaryUseCase(fakeRepo))
            advanceUntilIdle()

            viewModel.retry()
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertTrue(ui.isOfflineBannerVisible)
            assertNull(ui.errorMessage)
            assertEquals(listOf(cachedMeal), ui.meals)
        }

    @Test
    fun `server error allows toggling error details`() =
        runTest(dispatcher) {
            val fakeRepo =
                FakeDiaryRepository(
                    mealsForPeriod = { DomainResult.Failure(DomainError.Server("unavailable")) },
                    anomaliesForPeriod = { DomainResult.Failure(DomainError.Server("unavailable")) },
                )

            val viewModel = DiaryViewModel(GetDiaryUseCase(fakeRepo))
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showErrorDetails)
            viewModel.toggleErrorDetails()
            assertTrue(viewModel.state.value.showErrorDetails)
            assertNotNull(viewModel.state.value.errorDetails)
        }

    private class FakeDiaryRepository(
        private val mealsForPeriod: suspend (DiaryPeriod) -> DomainResult<List<Meal>>,
        private val anomaliesForPeriod: suspend (DiaryPeriod) -> DomainResult<List<Anomaly>>,
    ) : DiaryRepository {
        override suspend fun getMeals(period: DiaryPeriod): DomainResult<List<Meal>> = mealsForPeriod(period)

        override suspend fun getAnomalies(period: DiaryPeriod): DomainResult<List<Anomaly>> = anomaliesForPeriod(period)
    }
}
