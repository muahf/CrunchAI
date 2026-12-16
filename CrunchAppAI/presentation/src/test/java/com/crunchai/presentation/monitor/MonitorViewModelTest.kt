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
import kotlin.time.Duration.Companion.milliseconds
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

    @Test
    fun `initial startStream connects to LIVE updates petName and ticks elapsedSeconds`() =
        runTest(dispatcher) {
            val petFlow = MutableStateFlow<Pet?>(null)
            val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(petFlow)))

            // Сразу после создания идёт подключение
            runCurrent()
            assertEquals(MonitorConnectionState.CONNECTING, viewModel.uiState.value.connectionState)
            assertEquals(0L, viewModel.uiState.value.elapsedSeconds)

            // Обновление имени питомца из потока
            petFlow.value = samplePet(name = "Мурзик")
            runCurrent()
            assertEquals("Мурзик", viewModel.uiState.value.petName)

            // После 900 мс стрим переходит в LIVE
            advanceTimeBy(900.milliseconds)
            runCurrent()
            assertEquals(MonitorConnectionState.LIVE, viewModel.uiState.value.connectionState)

            // Через 2 секунды LIVE счётчик времени увеличивается
            advanceTimeBy(2.seconds)
            runCurrent()
            assertEquals(2L, viewModel.uiState.value.elapsedSeconds)

            viewModel.stopStream()
            runCurrent()
        }

    @Test
    fun `stopStream sets STOPPED and resets waveform bars`() =
        runTest(dispatcher) {
            val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(MutableStateFlow(null))))
            advanceTimeBy(900.milliseconds)
            runCurrent()
            assertEquals(MonitorConnectionState.LIVE, viewModel.uiState.value.connectionState)

            viewModel.stopStream()
            runCurrent()

            val ui = viewModel.uiState.value
            assertEquals(MonitorConnectionState.STOPPED, ui.connectionState)
            assertEquals(24, ui.waveformBars.size)
            assertTrue(ui.waveformBars.all { it == 0.12f })
        }

    @Test
    fun `toggleMute mutes waveform and unmutes back to default waveform`() =
        runTest(dispatcher) {
            val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(MutableStateFlow(null))))
            advanceTimeBy(900.milliseconds)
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

            viewModel.stopStream()
            runCurrent()
        }

    @Test
    fun `simulateStationOffline stops stream and blocks reconnection until online`() =
        runTest(dispatcher) {
            val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(MutableStateFlow(null))))
            advanceTimeBy(900.milliseconds)
            runCurrent()

            viewModel.simulateStationOffline()
            runCurrent()
            assertFalse(viewModel.uiState.value.isStationOnline)
            assertEquals(MonitorConnectionState.STATION_OFFLINE, viewModel.uiState.value.connectionState)

            // Повторный запуск стрима при оффлайн-станции снова вернёт STATION_OFFLINE
            viewModel.startStream()
            advanceTimeBy(900.milliseconds)
            runCurrent()
            assertEquals(MonitorConnectionState.STATION_OFFLINE, viewModel.uiState.value.connectionState)

            viewModel.stopStream()
            runCurrent()
        }

    @Test
    fun `simulateNoInternet and simulateServerError update state and toggle error details`() =
        runTest(dispatcher) {
            val viewModel = MonitorViewModel(ObservePetUseCase(FakePetRepository(MutableStateFlow(null))))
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

            viewModel.stopStream()
            runCurrent()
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
