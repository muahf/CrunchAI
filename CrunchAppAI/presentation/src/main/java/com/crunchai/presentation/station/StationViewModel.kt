package com.crunchai.presentation.station

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crunchai.presentation.common.toUserMessage
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.SoundEvent
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.AlertNotifier
import com.example.crunchai.domain.port.BackgroundSyncScheduler
import com.example.crunchai.domain.port.BatteryStatusReader
import com.example.crunchai.domain.usecase.MonitorSoundsUseCase
import com.example.crunchai.domain.usecase.SyncPendingEventsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

/** Экран станции: запись звука, локальная классификация и отправка событий. */
@HiltViewModel
class StationViewModel
    @Inject
    constructor(
        private val monitorSoundsUseCase: MonitorSoundsUseCase,
        private val syncPendingEventsUseCase: SyncPendingEventsUseCase,
        private val syncScheduler: BackgroundSyncScheduler,
        private val alertNotifier: AlertNotifier,
        private val batteryStatusReader: BatteryStatusReader = BatteryStatusReader.Unknown,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(StationUiState(isModelLoading = true))
        val uiState: StateFlow<StationUiState> = _uiState.asStateFlow()

        private var monitorJob: Job? = null
        private var syncJob: Job? = null
        private var waveformJob: Job? = null
        private var hardwareAllowed: Boolean = true

        init {
            syncScheduler.ensurePeriodic()
            loadBatteryStatus()
            startYamnet()
        }

        private fun loadBatteryStatus() {
            val status = batteryStatusReader.read()
            _uiState.update { it.copy(batteryPercent = status.percent, isCharging = status.charging) }
        }

        private fun startYamnet() {
            viewModelScope.launch {
                _uiState.update { it.copy(isModelLoading = true) }
                delay(200)
                _uiState.update {
                    it.copy(
                        isModelLoading = false,
                        isListening = hardwareAllowed,
                    )
                }
                startWaveformAnimation()
                if (hardwareAllowed) {
                    startSoundMonitoring()
                    syncPendingEvents()
                }
            }
        }

        private fun startSoundMonitoring() {
            monitorJob?.cancel()
            monitorJob =
                viewModelScope.launch {
                    monitorSoundsUseCase()
                        .catch { cause ->
                            _uiState.update {
                                it.copy(
                                    isListening = false,
                                    syncError = cause.localizedMessage ?: "Ошибка записи звука",
                                )
                            }
                        }
                        .collect { domainEvent ->
                            val uiEvent = domainEvent.toStationUiEvent()
                            _uiState.update { state ->
                                state.copy(
                                    events = (listOf(uiEvent) + state.events).take(MAX_VISIBLE_EVENTS),
                                    pendingEventsCount = state.pendingEventsCount + 1,
                                )
                            }
                            syncPendingEvents()
                            when (domainEvent.type) {
                                SoundType.COUGH -> {
                                    alertNotifier.notifySound(
                                        type = SoundType.COUGH,
                                        title = "⚠️ Кашель у питомца!",
                                        body =
                                            "Зафиксирован кашлевой звук " +
                                                "(уверенность ${(domainEvent.confidence * 100).toInt()}%). " +
                                                "Рекомендуется проверить питомца.",
                                    )
                                }
                                SoundType.BARK -> {
                                    alertNotifier.notifySound(
                                        type = SoundType.BARK,
                                        title = "⚠️ Нехарактерный звук / Вокализация!",
                                        body =
                                            "Зафиксирован громкий звук или вокализация " +
                                                "(уверенность ${(domainEvent.confidence * 100).toInt()}%).",
                                    )
                                }
                                else -> Unit
                            }
                        }
                }
        }

        /** Нет микрофона или отказано в разрешении: не слушаем и не падаем. */
        fun onHardwareBlocked(message: String) {
            hardwareAllowed = false
            monitorJob?.cancel()
            _uiState.update {
                it.copy(
                    isListening = false,
                    syncError = message,
                    waveformBars = List(24) { 0.12f },
                )
            }
        }

        fun onHardwareReady() {
            hardwareAllowed = true
            _uiState.update { it.copy(syncError = null) }
            if (_uiState.value.isModelLoading || _uiState.value.isListening) return
            toggleListeningTo(true)
        }

        private fun syncPendingEvents() {
            if (syncJob?.isActive == true) return
            syncJob =
                viewModelScope.launch {
                    when (val result = syncPendingEventsUseCase()) {
                        is DomainResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    isOffline = false,
                                    syncError = null,
                                    pendingEventsCount = 0,
                                )
                            }
                        }

                        is DomainResult.Failure -> {
                            when (result.error) {
                                DomainError.Offline ->
                                    _uiState.update {
                                        it.copy(
                                            isOffline = true,
                                            syncError = null,
                                        )
                                    }

                                else ->
                                    _uiState.update { state ->
                                        state.copy(
                                            isOffline = false,
                                            syncError = result.error.toUserMessage(),
                                        )
                                    }
                            }
                        }
                    }
                }
        }

        private fun startWaveformAnimation() {
            waveformJob?.cancel()
            if (!_uiState.value.isListening) return
            waveformJob =
                viewModelScope.launch {
                    while (true) {
                        delay(450)
                        if (!_uiState.value.isListening) break
                        _uiState.update { state ->
                            state.copy(
                                waveformBars = List(24) { Random.nextFloat().coerceIn(0.14f, 0.95f) },
                            )
                        }
                    }
                }
        }

        fun toggleListening() {
            toggleListeningTo(!_uiState.value.isListening)
        }

        private fun toggleListeningTo(nextListening: Boolean) {
            _uiState.update { state ->
                state.copy(
                    isListening = nextListening,
                    waveformBars = if (nextListening) state.waveformBars else List(24) { 0.12f },
                )
            }
            if (nextListening) {
                startSoundMonitoring()
                syncPendingEvents()
                syncScheduler.enqueueNow()
                startWaveformAnimation()
            } else {
                monitorJob?.cancel()
                waveformJob?.cancel()
            }
        }

        fun onRetrySync() {
            syncPendingEvents()
            syncScheduler.enqueueNow()
        }

        fun simulateTestCoughRecord() {
            val testEvent =
                StationSoundEvent(
                    id = java.util.UUID.randomUUID().toString(),
                    timestamp = java.time.Instant.now(),
                    kind = StationSoundKind.COUGH,
                    durationSeconds = 3,
                    confidence = 0.92f,
                )
            _uiState.update { state ->
                state.copy(
                    events = (listOf(testEvent) + state.events).take(MAX_VISIBLE_EVENTS),
                    pendingEventsCount = state.pendingEventsCount + 1,
                )
            }
            alertNotifier.notifySound(
                type = SoundType.COUGH,
                title = "⚠️ Кашель у питомца (Тест)!",
                body = "Зафиксирован кашлевой звук (уверенность 92%). Рекомендуется проверить питомца.",
            )
            syncPendingEvents()
        }

        private fun SoundEvent.toStationUiEvent(): StationSoundEvent {
            val kind =
                when (type) {
                    SoundType.COUGH -> StationSoundKind.COUGH
                    SoundType.BARK -> StationSoundKind.BARK
                    SoundType.PURR -> StationSoundKind.PURR
                    SoundType.MEOW -> StationSoundKind.MEOW
                    SoundType.CHEW -> if (summary == "Хруст") StationSoundKind.CRUNCH else StationSoundKind.CHEW
                    SoundType.LAP -> StationSoundKind.LAP
                    SoundType.OTHER -> StationSoundKind.SILENCE
                }
            return StationSoundEvent(
                id = id,
                timestamp = startedAt,
                kind = kind,
                durationSeconds = durationSeconds,
                confidence = confidence,
            )
        }

        private companion object {
            const val MAX_VISIBLE_EVENTS = 30
        }
    }
