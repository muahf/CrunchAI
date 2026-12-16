package com.crunchai.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crunchai.presentation.common.toUserMessage
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DiaryPeriod
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.usecase.GetDiaryUseCase
import com.example.crunchai.domain.usecase.ObservePetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class ObserverDailyStats(
    val todayMealsCount: Int,
    val calmIndexText: String,
    val averageCalmIndex: Int?,
)

object ObserverMealsCalculator {
    fun computeStats(
        meals: List<Meal>,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): ObserverDailyStats {
        val todayMeals =
            meals.filter { meal ->
                meal.startedAt.atZone(zone).toLocalDate() == today
            }
        val count = todayMeals.size
        val sourceForCalm = if (todayMeals.isNotEmpty()) todayMeals else meals
        val avg =
            if (sourceForCalm.isEmpty()) {
                null
            } else {
                sourceForCalm.map { it.calmIndex }.average().toInt().coerceIn(1, 10)
            }
        val calmText = if (avg == null) "—" else "$avg из 10"
        return ObserverDailyStats(
            todayMealsCount = count,
            calmIndexText = calmText,
            averageCalmIndex = avg,
        )
    }

    fun appendMealAndRecalculate(
        currentMeals: List<Meal>,
        newMeal: Meal,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<List<Meal>, ObserverDailyStats> {
        val updated =
            (listOf(newMeal) + currentMeals)
                .distinctBy { it.id }
                .sortedByDescending { it.startedAt }
        return updated to computeStats(updated, zone)
    }

    fun createMealFromAnalysis(
        id: String,
        startedAt: Instant = Instant.now(),
        durationSeconds: Int = 240,
        eatenPercent: Int? = 75,
        aiComment: String? = null,
    ): Meal {
        val calmIndex =
            when {
                aiComment?.contains("тревог", ignoreCase = true) == true ||
                    aiComment?.contains("риск", ignoreCase = true) == true -> 7
                (eatenPercent ?: 75) >= 50 -> 9
                else -> 8
            }
        return Meal(
            id = id,
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            calmIndex = calmIndex,
        )
    }
}

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val observePetUseCase: ObservePetUseCase,
        private val getDiaryUseCase: GetDiaryUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(HomeUiState())
        val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

        init {
            observePet()
            loadDiary(_uiState.value.selectedPeriod)
        }

        fun onPeriodSelected(period: DiaryPeriod) {
            if (_uiState.value.selectedPeriod == period) return
            _uiState.update { it.copy(selectedPeriod = period) }
            loadDiary(period)
        }

        fun onRetry() {
            loadDiary(_uiState.value.selectedPeriod)
        }

        fun setStationPaired(isPaired: Boolean) {
            _uiState.update { it.copy(isStationPaired = isPaired) }
        }

        fun onMealAdded(
            newMeal: Meal,
            zone: ZoneId = ZoneId.systemDefault(),
        ) {
            _uiState.update { state ->
                val existingMeals =
                    when (val current = state.contentState) {
                        is HomeContentState.Content -> current.meals
                        else -> emptyList()
                    }
                val existingAnomalies =
                    when (val current = state.contentState) {
                        is HomeContentState.Content -> current.anomalies
                        else -> emptyList()
                    }
                val (updatedMeals, _) =
                    ObserverMealsCalculator.appendMealAndRecalculate(
                        currentMeals = existingMeals,
                        newMeal = newMeal,
                        zone = zone,
                    )
                state.copy(
                    contentState =
                        HomeContentState.Content(
                            meals = updatedMeals,
                            anomalies = existingAnomalies,
                        ),
                )
            }
        }

        private fun observePet() {
            viewModelScope.launch {
                observePetUseCase().collect { pet ->
                    _uiState.update { it.copy(pet = pet) }
                }
            }
        }

        private var diaryJob: Job? = null

        private fun loadDiary(period: DiaryPeriod) {
            diaryJob?.cancel()
            diaryJob =
                viewModelScope.launch {
                    _uiState.update { it.copy(contentState = HomeContentState.Loading) }
                    val newState =
                        when (val result = getDiaryUseCase(period)) {
                            is DomainResult.Failure ->
                                HomeContentState.Error(result.error.toUserMessage())

                            is DomainResult.Success -> {
                                val diary = result.value
                                if (diary.meals.isEmpty() && diary.anomalies.isEmpty()) {
                                    HomeContentState.Empty
                                } else {
                                    HomeContentState.Content(
                                        meals = diary.meals,
                                        anomalies = diary.anomalies,
                                    )
                                }
                            }
                        }

                    _uiState.update { it.copy(contentState = newState) }
                }
        }
    }
