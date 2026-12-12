package com.crunchai.presentation.food

import com.crunchai.presentation.navigation.FoodAnalysisMode
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.FoodAnalysis
import com.example.crunchai.domain.model.PhotoKind
import com.example.crunchai.domain.repository.FoodAnalysisRepository
import com.example.crunchai.domain.usecase.AnalyzeBowlPhotoUseCase
import com.example.crunchai.domain.usecase.AnalyzeFeedLabelUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class FoodAnalysisViewModelTest {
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
    fun `empty photo bytes are ignored`() =
        runTest(dispatcher) {
            val viewModel = createViewModel()

            viewModel.onPhotoCaptured(FoodAnalysisMode.LABEL, ByteArray(0))
            advanceUntilIdle()

            assertNull(viewModel.state.value.feedLabelPhoto)
            assertFalse(viewModel.state.value.isAnalyzing)
        }

    @Test
    fun `label photo runs analysis and stores feedResult on success`() =
        runTest(dispatcher) {
            val expectedLabel = sampleFeedLabelAnalysis()
            val fakeRepo =
                FakeFoodAnalysisRepository(
                    labelResult = { DomainResult.Success(expectedLabel) },
                )
            val viewModel = createViewModel(fakeRepo)

            viewModel.onPhotoCaptured(FoodAnalysisMode.LABEL, byteArrayOf(1, 2, 3))
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertFalse(ui.isAnalyzing)
            assertFalse(ui.isOfflinePending)
            assertNull(ui.serverError)
            assertNotNull(ui.feedLabelPhoto)
            assertEquals(expectedLabel, ui.feedResult)
        }

    @Test
    fun `bowl mode saves before photo first and triggers analysis after second photo`() =
        runTest(dispatcher) {
            val expectedBowl = sampleBowlAnalysis()
            var analyzeCalls = 0
            val fakeRepo =
                FakeFoodAnalysisRepository(
                    bowlResult = {
                        analyzeCalls++
                        DomainResult.Success(expectedBowl)
                    },
                )
            val viewModel = createViewModel(fakeRepo)

            viewModel.onPhotoCaptured(FoodAnalysisMode.BOWL, byteArrayOf(10, 20))
            advanceUntilIdle()

            assertNotNull(viewModel.state.value.bowlBeforePhoto)
            assertNull(viewModel.state.value.bowlAfterPhoto)
            assertNull(viewModel.state.value.bowlResult)
            assertEquals(0, analyzeCalls)

            viewModel.onPhotoCaptured(FoodAnalysisMode.BOWL, byteArrayOf(30, 40))
            advanceUntilIdle()

            assertNotNull(viewModel.state.value.bowlAfterPhoto)
            assertEquals(1, analyzeCalls)
            assertEquals(expectedBowl, viewModel.state.value.bowlResult)
        }

    @Test
    fun `offline error sets isOfflinePending and retryLastAnalysis replays request`() =
        runTest(dispatcher) {
            val expectedLabel = sampleFeedLabelAnalysis()
            var attempts = 0
            val fakeRepo =
                FakeFoodAnalysisRepository(
                    labelResult = {
                        attempts++
                        if (attempts == 1) {
                            DomainResult.Failure(DomainError.Offline)
                        } else {
                            DomainResult.Success(expectedLabel)
                        }
                    },
                )
            val viewModel = createViewModel(fakeRepo)

            viewModel.onPhotoCaptured(FoodAnalysisMode.LABEL, byteArrayOf(5, 6, 7))
            advanceUntilIdle()

            assertTrue(viewModel.state.value.isOfflinePending)
            assertNull(viewModel.state.value.serverError)

            viewModel.retryLastAnalysis()
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isOfflinePending)
            assertEquals(expectedLabel, viewModel.state.value.feedResult)
            assertEquals(2, attempts)
        }

    @Test
    fun `server error shows message and toggles error details`() =
        runTest(dispatcher) {
            val fakeRepo =
                FakeFoodAnalysisRepository(
                    labelResult = { DomainResult.Failure(DomainError.Server("timeout")) },
                )
            val viewModel = createViewModel(fakeRepo)

            viewModel.onPhotoCaptured(FoodAnalysisMode.LABEL, byteArrayOf(9, 8, 7))
            advanceUntilIdle()

            val ui = viewModel.state.value
            assertFalse(ui.isAnalyzing)
            assertNotNull(ui.serverError)
            assertNotNull(ui.serverErrorDetails)
            assertFalse(ui.showErrorDetails)

            viewModel.toggleErrorDetails()
            assertTrue(viewModel.state.value.showErrorDetails)
        }

    @Test
    fun `onModeChange switches mode and clears previous errors`() =
        runTest(dispatcher) {
            val fakeRepo =
                FakeFoodAnalysisRepository(
                    labelResult = { DomainResult.Failure(DomainError.Server("error")) },
                )
            val viewModel = createViewModel(fakeRepo)

            viewModel.onPhotoCaptured(FoodAnalysisMode.LABEL, byteArrayOf(1, 2))
            advanceUntilIdle()
            assertNotNull(viewModel.state.value.serverError)

            viewModel.onModeChange(FoodAnalysisMode.BOWL)

            val ui = viewModel.state.value
            assertEquals(FoodAnalysisMode.BOWL, ui.mode)
            assertNull(ui.serverError)
            assertNull(ui.serverErrorDetails)
            assertFalse(ui.showErrorDetails)
            assertFalse(ui.isOfflinePending)
        }

    private fun createViewModel(
        repo: FoodAnalysisRepository = FakeFoodAnalysisRepository(),
    ): FoodAnalysisViewModel =
        FoodAnalysisViewModel(
            analyzeBowlPhoto = AnalyzeBowlPhotoUseCase(repo),
            analyzeFeedLabel = AnalyzeFeedLabelUseCase(repo),
        )

    private fun sampleBowlAnalysis(): FoodAnalysis =
        FoodAnalysis(
            id = "bowl-1",
            kind = PhotoKind.BOWL_AFTER,
            eatenPercent = 65,
        )

    private fun sampleFeedLabelAnalysis(): FoodAnalysis =
        FoodAnalysis(
            id = "label-1",
            kind = PhotoKind.FEED_LABEL,
            composition = "Курица 35%, рис, витаминный комплекс",
            risks = listOf("Высокое содержание злаков"),
        )

    private class FakeFoodAnalysisRepository(
        private val bowlResult: suspend (ByteArray) -> DomainResult<FoodAnalysis> = {
            DomainResult.Failure(DomainError.Unknown(IllegalStateException("not stubbed")))
        },
        private val labelResult: suspend (ByteArray) -> DomainResult<FoodAnalysis> = {
            DomainResult.Failure(DomainError.Unknown(IllegalStateException("not stubbed")))
        },
    ) : FoodAnalysisRepository {
        override suspend fun analyze(
            kind: PhotoKind,
            photo: ByteArray,
        ): DomainResult<FoodAnalysis> =
            when (kind) {
                PhotoKind.BOWL_AFTER -> bowlResult(photo)
                PhotoKind.FEED_LABEL -> labelResult(photo)
            }
    }
}