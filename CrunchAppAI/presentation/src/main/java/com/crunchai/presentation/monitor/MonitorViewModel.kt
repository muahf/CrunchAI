package com.crunchai.presentation.monitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.usecase.ListRecentSoundsUseCase
import com.example.crunchai.domain.usecase.ObservePetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

@HiltViewModel
class MonitorViewModel
    @Inject
    constructor(
        private val observePetUseCase: ObservePetUseCase,
        private val listRecentSounds: ListRecentSoundsUseCase? = null,
        private val appConfig: com.example.crunchai.domain.port.AppConfig? = null,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(MonitorUiState())
        val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

        private var connectJob: Job? = null
        private var timerJob: Job? = null
        private var waveJob: Job? = null
        private var pollJob: Job? = null
        private var lastServerLiveUrl: String? = null
        private var liveReplayNonce = 0

        init {
            observePet()
            startStream()
        }

        private fun observePet() {
            viewModelScope.launch {
                observePetUseCase().collect { pet ->
                    pet?.name?.takeIf { it.isNotBlank() }?.let { name ->
                        _uiState.update { it.copy(petName = name) }
                    }
                }
            }
        }

        fun startStream() {
            cancelStreamJobs()
            lastServerLiveUrl = null
            liveReplayNonce = 0
            val baseUrl = appConfig?.apiBaseUrl?.substringBefore("/api/v1")?.trimEnd('/') ?: "http://10.0.2.2:8000"
            _uiState.update {
                it.copy(
                    connectionState = MonitorConnectionState.CONNECTING,
                    elapsedSeconds = 0L,
                    serverBaseUrl = baseUrl,
                    liveAudioUrl = null,
                    isStationOnline = true,
                    errorMessage = null,
                    errorDetails = null,
                    showErrorDetails = false,
                )
            }
            startTimer()
            startWaveform()
            startLivePolling()
        }

        private fun startLivePolling() {
            pollJob?.cancel()
            pollJob =
                viewModelScope.launch {
                    while (true) {
                        val phase = _uiState.value.connectionState
                        val keepPolling =
                            phase == MonitorConnectionState.CONNECTING ||
                                phase == MonitorConnectionState.LIVE ||
                                phase == MonitorConnectionState.STATION_OFFLINE ||
                                phase == MonitorConnectionState.SERVER_ERROR ||
                                phase == MonitorConnectionState.NO_INTERNET
                        if (keepPolling && listRecentSounds != null) {
                            runCatching {
                                when (val status = listRecentSounds.liveStatus()) {
                                    is DomainResult.Success -> {
                                        val live = status.value
                                        val audioUrl = live.audioUrl
                                        if (live.online && audioUrl != null) {
                                            val playbackUrl = nextLivePlaybackUrl(audioUrl)
                                            _uiState.update {
                                                it.copy(
                                                    connectionState = MonitorConnectionState.LIVE,
                                                    isStationOnline = true,
                                                    liveAudioUrl = playbackUrl,
                                                    errorMessage = null,
                                                )
                                            }
                                        } else {
                                            lastServerLiveUrl = null
                                            _uiState.update {
                                                it.copy(
                                                    connectionState = MonitorConnectionState.STATION_OFFLINE,
                                                    isStationOnline = false,
                                                    liveAudioUrl = null,
                                                    waveformBars = List(24) { 0.12f },
                                                )
                                            }
                                        }
                                    }
                                    is DomainResult.Failure -> {
                                        val offline = status.error == DomainError.Offline
                                        lastServerLiveUrl = null
                                        _uiState.update {
                                            it.copy(
                                                connectionState =
                                                    if (offline) {
                                                        MonitorConnectionState.NO_INTERNET
                                                    } else {
                                                        MonitorConnectionState.SERVER_ERROR
                                                    },
                                                liveAudioUrl = null,
                                                errorMessage = "Сервер временно недоступен. Попробуйте ещё раз через минуту.",
                                                errorDetails = status.error.toString(),
                                                waveformBars = List(24) { 0.12f },
                                            )
                                        }
                                    }
                                }
                                when (val sounds = listRecentSounds()) {
                                    is DomainResult.Success -> {
                                        val events = sounds.value
                                        val insights =
                                            events.map { event ->
                                                MonitorAiAnalyzer.analyzeSoundEvent(
                                                    eventId = event.id,
                                                    rawType = event.type.name.lowercase(),
                                                    durationSeconds = event.durationSeconds,
                                                    confidence = event.confidence,
                                                    audioUrl = event.audioUrl,
                                                )
                                            }
                                        _uiState.update { it.copy(recentInsights = insights) }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                        delay(600L)
                    }
                }
        }

        fun stopStream() {
            cancelStreamJobs()
            _uiState.update {
                it.copy(
                    connectionState = MonitorConnectionState.STOPPED,
                    waveformBars = List(24) { 0.12f },
                )
            }
        }

        fun toggleMute() {
            _uiState.update { state ->
                val nextMuted = !state.isMuted
                state.copy(
                    isMuted = nextMuted,
                    waveformBars = if (nextMuted) List(24) { 0.12f } else defaultMonitorWaveform(),
                )
            }
        }

        fun toggleErrorDetails() {
            _uiState.update { it.copy(showErrorDetails = !it.showErrorDetails) }
        }

        fun simulateStationOffline() {
            cancelStreamJobs()
            _uiState.update {
                it.copy(
                    isStationOnline = false,
                    connectionState = MonitorConnectionState.STATION_OFFLINE,
                    waveformBars = List(24) { 0.12f },
                )
            }
        }

        fun simulateNoInternet() {
            cancelStreamJobs()
            _uiState.update {
                it.copy(
                    connectionState = MonitorConnectionState.NO_INTERNET,
                    waveformBars = List(24) { 0.12f },
                )
            }
        }

        fun simulateServerError(details: String = "WebRTC / audio relay timeout (503)") {
            cancelStreamJobs()
            _uiState.update {
                it.copy(
                    connectionState = MonitorConnectionState.SERVER_ERROR,
                    errorMessage = "Сервер временно недоступен. Попробуйте ещё раз через минуту.",
                    errorDetails = details,
                    waveformBars = List(24) { 0.12f },
                )
            }
        }

        /**
         * Сервер кладёт в ссылку ?v=seq. Пока номер растёт, плеер открывает новый фрагмент.
         * Если ссылка та же (файл перезаписан без seq), добавляем p=, иначе клип кончается и стоит тишина.
         */
        private fun nextLivePlaybackUrl(audioUrl: String): String {
            val changed = audioUrl != lastServerLiveUrl
            lastServerLiveUrl = audioUrl
            if (changed && (audioUrl.contains("?v=") || audioUrl.contains("&v="))) return audioUrl
            liveReplayNonce += 1
            val separator = if ('?' in audioUrl) "&" else "?"
            return "$audioUrl${separator}p=$liveReplayNonce"
        }

        private fun startTimer() {
            timerJob?.cancel()
            timerJob =
                viewModelScope.launch {
                    while (true) {
                        delay(1_000L)
                        if (_uiState.value.connectionState == MonitorConnectionState.LIVE) {
                            _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
                        }
                    }
                }
        }

        private fun startWaveform() {
            waveJob?.cancel()
            waveJob =
                viewModelScope.launch {
                    while (true) {
                        delay(300L)
                        val current = _uiState.value
                        if (current.connectionState == MonitorConnectionState.LIVE && !current.isMuted) {
                            _uiState.update {
                                it.copy(
                                    waveformBars = List(24) { Random.nextFloat().coerceIn(0.16f, 0.96f) },
                                )
                            }
                        }
                    }
                }
        }

        private fun cancelStreamJobs() {
            connectJob?.cancel()
            timerJob?.cancel()
            waveJob?.cancel()
            pollJob?.cancel()
        }

        private fun defaultMonitorWaveform(): List<Float> =
            listOf(
                0.22f, 0.38f, 0.65f, 0.45f, 0.80f, 0.55f, 0.30f, 0.72f,
                0.90f, 0.48f, 0.35f, 0.68f, 0.84f, 0.52f, 0.28f, 0.60f,
                0.76f, 0.42f, 0.25f, 0.58f, 0.70f, 0.40f, 0.32f, 0.20f,
            )
    }
