package com.crunchai.presentation.monitor

import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.model.Species
import com.example.crunchai.domain.repository.PetRepository
import com.example.crunchai.domain.usecase.ObservePetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * У MonitorViewModel есть бесконечные циклы (опрос, таймер, волна) в viewModelScope.
     * Если тест упадёт раньше stopStream(), runTest будет вечно крутить виртуальное время.
     * Поэтому остановка стрима гарантируется в finally.
     */
    private suspend fun TestScope.withMonitor(
        petFlow: MutableStateFlow<Pet?> = MutableStateFlow(null),
        block: suspend (MonitorViewModel) -> Unit,
    ) {
        val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(petFlow)))
        try {
            block(viewModel)
        } finally {
            viewModel.stopStream()
            runCurrent()
        }
    }

    @Test
    fun `initial startStream is CONNECTING and updates petName`() =
        runTest(dispatcher, timeout = 10.seconds) {
            val petFlow = MutableStateFlow<Pet?>(null)
            withMonitor(petFlow) { viewModel ->
                runCurrent()
                assertEquals(MonitorConnectionState.CONNECTING, viewModel.uiState.value.connectionState)
                assertEquals(0L, viewModel.uiState.value.elapsedSeconds)

                petFlow.value = samplePet(name = "Мурзик")
                runCurrent()
                assertEquals("Мурзик", viewModel.uiState.value.petName)
            }
        }

    @Test
    fun `without live source the stream stays CONNECTING and does not tick`() =
        runTest(dispatcher, timeout = 10.seconds) {
            withMonitor { viewModel ->
                runCurrent()
                advanceTimeBy(3.seconds)
                runCurrent()
                assertEquals(MonitorConnectionState.CONNECTING, viewModel.uiState.value.connectionState)
                assertEquals(0L, viewModel.uiState.value.elapsedSeconds)
            }
        }

    @Test
    fun `stopStream sets STOPPED and resets waveform bars`() =
        runTest(dispatcher, timeout = 10.seconds) {
            withMonitor { viewModel ->
                runCurrent()

                viewModel.stopStream()
                runCurrent()

                val ui = viewModel.uiState.value
                assertEquals(MonitorConnectionState.STOPPED, ui.connectionState)
                assertEquals(24, ui.waveformBars.size)
                assertTrue(ui.waveformBars.all { it == 0.12f })
            }
        }

    @Test
    fun `toggleMute mutes waveform and unmutes back to default waveform`() =
        runTest(dispatcher, timeout = 10.seconds) {
            withMonitor { viewModel ->
                runCurrent()
                assertFalse(viewModel.uiState.value.isMuted)

                viewModel.toggleMute()
                runCurrent()
                assertTrue(viewModel.uiState.value.isMuted)
                assertTrue(viewModel.uiState.value.waveformBars.all { it == 0.12f })

                viewModel.toggleMute()
                runCurrent()
                assertFalse(viewModel.uiState.value.isMuted)
                assertEquals(24, viewModel.uiState.value.waveformBars.size)
                assertTrue(viewModel.uiState.value.waveformBars.any { it != 0.12f })
            }
        }

    @Test
    fun `simulateStationOffline sets offline state and startStream restarts connection`() =
        runTest(dispatcher, timeout = 10.seconds) {
            withMonitor { viewModel ->
                runCurrent()

                viewModel.simulateStationOffline()
                runCurrent()
                assertFalse(viewModel.uiState.value.isStationOnline)
                assertEquals(MonitorConnectionState.STATION_OFFLINE, viewModel.uiState.value.connectionState)

                viewModel.startStream()
                runCurrent()
                assertTrue(viewModel.uiState.value.isStationOnline)
                assertEquals(MonitorConnectionState.CONNECTING, viewModel.uiState.value.connectionState)
            }
        }

    @Test
    fun `simulateNoInternet and simulateServerError update state and toggle error details`() =
        runTest(dispatcher, timeout = 10.seconds) {
            withMonitor { viewModel ->
                runCurrent()

                viewModel.simulateNoInternet()
                runCurrent()
                assertEquals(MonitorConnectionState.NO_INTERNET, viewModel.uiState.value.connectionState)

                viewModel.simulateServerError("Custom 502 error")
                runCurrent()
                val errorUi = viewModel.uiState.value
                assertEquals(MonitorConnectionState.SERVER_ERROR, errorUi.connectionState)
                assertNotNull(errorUi.errorMessage)
                assertEquals("Custom 502 error", errorUi.errorDetails)
                assertFalse(errorUi.showErrorDetails)

                viewModel.toggleErrorDetails()
                assertTrue(viewModel.uiState.value.showErrorDetails)
            }
        }

    private fun samplePet(
        id: String = "pet-1",
        name: String = "Мурзик",
        species: Species = Species.CAT,
    ): Pet =
        Pet(
            id = id,
            name = name,
            species = species,
        )

    private class FakePetRepository(
        private val flow: Flow<Pet?>,
        private val onSavePet: suspend (Pet) -> DomainResult<Unit> = { DomainResult.Success(Unit) },
    ) : PetRepository {
        var lastSavedPet: Pet? = null
            private set

        override fun observePet(): Flow<Pet?> = flow

        override suspend fun savePet(pet: Pet): DomainResult<Unit> {
            lastSavedPet = pet
            return onSavePet(pet)
        }
    }
}
