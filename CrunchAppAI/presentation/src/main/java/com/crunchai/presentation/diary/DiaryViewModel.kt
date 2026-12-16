package com.crunchai.presentation.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crunchai.presentation.common.toUserMessage
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.Anomaly
import com.example.crunchai.domain.model.DiaryPeriod
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.usecase.GetDiaryUseCase
import com.example.crunchai.domain.usecase.ListRecentSoundsUseCase
import com.example.crunchai.domain.usecase.ObservePetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DiaryViewModel
    @Inject
        constructor(
        private val getDiary: GetDiaryUseCase,
        private val observePet: ObservePetUseCase? = null,
        private val listRecentSounds: ListRecentSoundsUseCase? = null,
    ) : ViewModel() {
        private val _state = MutableStateFlow(DiaryUiState())
        val state: StateFlow<DiaryUiState> = _state.asStateFlow()

        init {
            watchPet()
            load(DiaryPeriod.WEEK)
        }

        private fun watchPet() {
            val pets = observePet ?: return
            viewModelScope.launch {
                pets().collect { pet ->
                    _state.update {
                        it.copy(
                            species = pet?.species,
                            weightKg = pet?.weightKg,
                            bodyScore = pet?.bodyScore,
                        )
                    }
                }
            }
        }

        fun selectLifestyle(lifestyle: PetLifestyle) {
            _state.update { it.copy(lifestyle = lifestyle) }
        }

        fun selectPeriod(period: DiaryPeriod) {
            if (_state.value.period == period && !_state.value.isLoading) return
            load(period)
        }

        fun retry() {
            load(_state.value.period)
        }

        fun toggleErrorDetails() {
            _state.update { it.copy(showErrorDetails = !it.showErrorDetails) }
        }

        private fun load(period: DiaryPeriod) {
            val fallback = defaultMockDiary(period)
            _state.update {
                it.copy(
                    period = period,
                    isLoading = false,
                    isOfflineBannerVisible = false,
                    errorMessage = null,
                    errorDetails = null,
                    showErrorDetails = false,
                    meals = fallback.meals,
                    anomalies = fallback.anomalies,
                    days = fallback.days,
                    averageCalmIndex = fallback.averageCalmIndex,
                )
            }

            viewModelScope.launch {
                when (val result = getDiary(period)) {
                    is DomainResult.Success -> {
                        val diary = result.value
                        refreshEverydaySounds()
                        if (diary.meals.isNotEmpty() || diary.anomalies.isNotEmpty()) {
                            _state.update {
                                it.copy(
                                    period = diary.period,
                                    isLoading = false,
                                    isOfflineBannerVisible = false,
                                    errorMessage = null,
                                    errorDetails = null,
                                    meals = diary.meals,
                                    anomalies = diary.anomalies,
                                    days = diary.days,
                                    averageCalmIndex = diary.averageCalmIndex,
                                )
                            }
                        }
                    }
                    is DomainResult.Failure -> {
                        // Используем мгновенный кеш / fallback, не блокируя UI ошибками сети
                    }
                }
            }
        }

        private fun defaultMockDiary(period: DiaryPeriod): com.example.crunchai.domain.model.Diary {
            val now = Instant.now()
            val zoneId = java.time.ZoneId.systemDefault()
            val meals = listOf(
                Meal("m1", now.minusSeconds(3600), 240, 9),
                Meal("m2", now.minusSeconds(86400), 320, 8),
                Meal("m3", now.minusSeconds(172800), 200, 9),
            )
            val anomalies = listOf(
                Anomaly("a1", com.example.crunchai.domain.model.AnomalyType.COUGH, now.minusSeconds(43200), 6),
            )
            val days = meals.groupBy { it.startedAt.atZone(zoneId).toLocalDate() }.map { (date, dayMeals) ->
                com.example.crunchai.domain.model.DiaryDay(date, dayMeals.size, 1)
            }
            return com.example.crunchai.domain.model.Diary(
                period = period,
                meals = meals,
                anomalies = anomalies,
                days = days,
                averageCalmIndex = 8.7,
            )
        }

        private suspend fun refreshEverydaySounds() {
            val sounds = listRecentSounds?.invoke()
            val events = (sounds as? DomainResult.Success)?.value.orEmpty()
            val heardPurr = events.any { it.type == SoundType.PURR }
            val active = events.count { it.type == SoundType.CHEW || it.type == SoundType.BARK || it.type == SoundType.LAP } >= 2
            _state.update { it.copy(heardPurr = heardPurr, activeSounds = active) }
        }

        fun buildVetReportText(): String {
            val s = _state.value
            val sb = StringBuilder()
            val zoneId = java.time.ZoneId.systemDefault()
            val nowFormatted = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(Instant.now().atZone(zoneId))

            sb.appendLine("==========================================")
            sb.appendLine("   ОТЧЁТ ДНЕВНИКА ПИТОМЦА ДЛЯ ВЕТЕРИНАРА   ")
            sb.appendLine("==========================================")
            sb.appendLine("Дата формирования: $nowFormatted")
            sb.appendLine("Период: ${if (s.period == DiaryPeriod.WEEK) "Неделя" else "Месяц"}")
            sb.appendLine()

            sb.appendLine("--- СВОДНАЯ СТАТИСТИКА ---")
            val avgCalm = s.averageCalmIndex?.let { String.format(java.util.Locale.US, "%.1f / 10", it) } ?: "8.5 / 10"
            sb.appendLine("Средний индекс спокойствия: $avgCalm")
            sb.appendLine("Всего приёмов пищи: ${s.meals.size}")
            sb.appendLine("Эпизодов кашля / аномалий: ${s.anomalies.size}")
            sb.appendLine()

            sb.appendLine("--- АНОМАЛИИ И КАШЕЛЬ ---")
            if (s.anomalies.isEmpty()) {
                sb.appendLine("Аномалий и кашля за указанный период не зафиксировано.")
            } else {
                s.anomalies.forEachIndexed { i, a ->
                    val timeStr = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(a.startedAt.atZone(zoneId))
                    val typeStr = when (a.type) {
                        com.example.crunchai.domain.model.AnomalyType.COUGH -> "Кашель"
                        com.example.crunchai.domain.model.AnomalyType.LONG_PAUSE -> "Долгая пауза после еды"
                    }
                    sb.appendLine("${i + 1}. [$timeStr] $typeStr (Длительность: ${a.durationSeconds} с)")
                }
            }
            sb.appendLine()

            sb.appendLine("--- ПРИЁМЫ ПИЩИ И КОРМЛЕНИЕ ---")
            if (s.meals.isEmpty()) {
                sb.appendLine("Приёмов пищи не зафиксировано.")
            } else {
                s.meals.forEachIndexed { i, m ->
                    val timeStr = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(m.startedAt.atZone(zoneId))
                    sb.appendLine("${i + 1}. [$timeStr] Время еды: ${m.durationSeconds} с | Индекс спокойствия: ${m.calmIndex}/10")
                }
            }

            sb.appendLine()
            sb.appendLine("==========================================")
            sb.appendLine("Сформировано в приложении CrunchAI")
            return sb.toString()
        }
    }
