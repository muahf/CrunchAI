package com.crunchai.presentation.station

import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.LiveStationStatus
import com.example.crunchai.domain.model.SoundEvent
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.model.SyncReport
import com.example.crunchai.domain.port.AlertNotifier
import com.example.crunchai.domain.port.AudioChunk
import com.example.crunchai.domain.port.AudioClipEncoder
import com.example.crunchai.domain.port.AudioRecorder
import com.example.crunchai.domain.port.BackgroundSyncScheduler
import com.example.crunchai.domain.port.Classification
import com.example.crunchai.domain.port.SoundClassifier
import com.example.crunchai.domain.repository.EventSyncRepository
import com.example.crunchai.domain.repository.SoundEventRepository
import com.example.crunchai.domain.repository.SoundFeedRepository
import com.example.crunchai.domain.usecase.MonitorSoundsUseCase
import com.example.crunchai.domain.usecase.SyncPendingEventsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class StationViewModelTest {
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
     * У StationViewModel есть бесконечный цикл анимации волны, который останавливается
     * только когда isListening == false. Если ассерт упадёт раньше, runTest будет вечно
     * крутить виртуальное время, поэтому остановка гарантируется в finally.
     */
    private fun StationViewModel.shutdownForTest() = onHardwareBlocked("test teardown")

    @Test
    fun `startYamnet finishes loading after 1200ms and starts listening`() =
        runTest(dispatcher, timeout = 10.seconds) {
            val vm = createViewModel()
            try {
                runCurrent()
                assertTrue(vm.uiState.value.isModelLoading)
                assertFalse(vm.uiState.value.isListening)

                advanceTimeBy(1200.milliseconds)
                runCurrent()

                assertFalse(vm.uiState.value.isModelLoading)
                assertTrue(vm.uiState.value.isListening)
                assertFalse(vm.uiState.value.isOffline)
                assertNull(vm.uiState.value.syncError)
            } finally {
                vm.shutdownForTest()
            }
        }

    @Test
    fun `emitted sound events map to station ui events save locally and trigger sync`() =
        runTest(dispatcher, timeout = 10.seconds) {
            val chunksFlow = MutableSharedFlow<AudioChunk>()
            val classifications =
                ArrayDeque(
                    listOf(
                        Classification(type = SoundType.CHEW, confidence = 0.91f),
                        Classification(type = SoundType.BARK, confidence = 0.85f),
                    ),
                )
            val localRepo = FakeSoundEventRepository()
            val syncRepo =
                FakeEventSyncRepository { events ->
                    DomainResult.Success(SyncReport(accepted = events.size))
                }
            val vm =
                createViewModel(
                    chunksFlow = chunksFlow,
                    classifier = FakeSoundClassifier { classifications.removeFirst() },
                    localRepo = localRepo,
                    syncRepo = syncRepo,
                )
            try {
                advanceTimeBy(1200.milliseconds)
                runCurrent()

                chunksFlow.emit(sampleChunk("2026-12-04T08:30:00Z"))
                runCurrent()
                assertEquals(1, localRepo.saved.size)
                assertEquals(SoundType.CHEW, localRepo.saved.first().type)
                assertEquals(listOf(localRepo.saved.first().id), localRepo.markedSentIds)

                chunksFlow.emit(sampleChunk("2026-12-04T08:31:00Z"))
                runCurrent()

                val events = vm.uiState.value.events
                assertEquals(2, events.size)
                // Новые события добавляются в начало списка
                assertEquals(StationSoundKind.BARK, events[0].kind)
                assertEquals(StationSoundKind.CHEW, events[1].kind)
                assertEquals(0, vm.uiState.value.pendingEventsCount)
            } finally {
                vm.shutdownForTest()
            }
        }

    @Test
    fun `offline and server sync failures update state and retrySync recovers`() =
        runTest(dispatcher, timeout = 10.seconds) {
            val chunksFlow = MutableSharedFlow<AudioChunk>()
            var shouldFail = true
            val syncRepo =
                FakeEventSyncRepository {
                    if (shouldFail) {
                        DomainResult.Failure(DomainError.Offline)
                    } else {
                        DomainResult.Success(SyncReport(accepted = 1))
                    }
                }
            val vm =
                createViewModel(
                    chunksFlow = chunksFlow,
                    classifier = FakeSoundClassifier { Classification(type = SoundType.COUGH, confidence = 0.88f) },
                    syncRepo = syncRepo,
                )
            try {
                advanceTimeBy(1200.milliseconds)
                runCurrent()

                chunksFlow.emit(sampleChunk("2026-12-04T08:32:00Z"))
                runCurrent()

                assertTrue(vm.uiState.value.isOffline)
                assertNull(vm.uiState.value.syncError)
                assertEquals(1, vm.uiState.value.pendingEventsCount)

                shouldFail = false
                vm.onRetrySync()
                runCurrent()

                assertFalse(vm.uiState.value.isOffline)
                assertNull(vm.uiState.value.syncError)
                assertEquals(0, vm.uiState.value.pendingEventsCount)
            } finally {
                vm.shutdownForTest()
            }
        }

    @Test
    fun `toggleListening pauses and resumes monitoring and resets waveform when paused`() =
        runTest(dispatcher, timeout = 10.seconds) {
            val vm = createViewModel()
            try {
                advanceTimeBy(1200.milliseconds)
                runCurrent()
                assertTrue(vm.uiState.value.isListening)

                vm.toggleListening()
                runCurrent()
                assertFalse(vm.uiState.value.isListening)
                assertEquals(24, vm.uiState.value.waveformBars.size)
                assertTrue(vm.uiState.value.waveformBars.all { it == 0.12f })

                vm.toggleListening()
                runCurrent()
                assertTrue(vm.uiState.value.isListening)
            } finally {
                vm.shutdownForTest()
            }
        }

    private fun sampleChunk(isoTimestamp: String): AudioChunk =
        AudioChunk(
            samples = floatArrayOf(0.1f, -0.2f, 0.05f),
            recordedAt = Instant.parse(isoTimestamp),
        )

    private fun createViewModel(
        chunksFlow: Flow<AudioChunk> = MutableSharedFlow(),
        classifier: SoundClassifier = FakeSoundClassifier { Classification(type = SoundType.OTHER, confidence = 0.1f) },
        localRepo: FakeSoundEventRepository = FakeSoundEventRepository(),
        syncRepo: EventSyncRepository = FakeEventSyncRepository { DomainResult.Success(SyncReport(accepted = 0)) },
    ): StationViewModel {
        val monitorUseCase =
            MonitorSoundsUseCase(
                recorder = FakeAudioRecorder(chunksFlow),
                classifier = classifier,
                repository = localRepo,
                clipEncoder =
                    object : AudioClipEncoder {
                        override fun encodeWav(samples: FloatArray): ByteArray = ByteArray(0)
                    },
                soundFeed = NoOpSoundFeed(),
            )
        return StationViewModel(
            monitorSoundsUseCase = monitorUseCase,
            syncPendingEventsUseCase = SyncPendingEventsUseCase(localRepo, syncRepo),
            syncScheduler = NoOpSyncScheduler(),
            alertNotifier = NoOpAlertNotifier(),
        )
    }

    private class NoOpSoundFeed : SoundFeedRepository {
        override suspend fun uploadEventClip(
            event: SoundEvent,
            wav: ByteArray,
        ) = DomainResult.Success("")

        override suspend fun publishLiveChunk(wav: ByteArray) = DomainResult.Success(Unit)

        override suspend fun liveStatus() = DomainResult.Success(LiveStationStatus(online = true, audioUrl = null))

        override suspend fun listRecentSounds() = DomainResult.Success(emptyList<SoundEvent>())
    }

    private class FakeAudioRecorder(
        private val flow: Flow<AudioChunk>,
    ) : AudioRecorder {
        override fun chunks(): Flow<AudioChunk> = flow
    }

    private class FakeSoundClassifier(
        private val onClassify: (AudioChunk) -> Classification,
    ) : SoundClassifier {
        override suspend fun classify(chunk: AudioChunk): Classification = onClassify(chunk)
    }

    private class FakeSoundEventRepository : SoundEventRepository {
        val saved = mutableListOf<SoundEvent>()
        val markedSentIds = mutableListOf<String>()

        override suspend fun save(event: SoundEvent) {
            saved += event
        }

        override suspend fun getUnsent(limit: Int): List<SoundEvent> = saved.filter { it.id !in markedSentIds }.take(limit)

        override suspend fun markSent(ids: List<String>) {
            markedSentIds += ids
        }
    }

    private class NoOpSyncScheduler : BackgroundSyncScheduler {
        override fun enqueueNow() = Unit

        override fun ensurePeriodic() = Unit
    }

    private class NoOpAlertNotifier : AlertNotifier {
        override fun notifySound(
            type: SoundType,
            title: String,
            body: String,
            notificationId: Int,
        ) = Unit

        override fun notifyReminder(
            title: String,
            body: String,
        ) = Unit
    }

    private class FakeEventSyncRepository(
        private val onSend: suspend (List<SoundEvent>) -> DomainResult<SyncReport>,
    ) : EventSyncRepository {
        override suspend fun send(events: List<SoundEvent>): DomainResult<SyncReport> = onSend(events)
    }
}
