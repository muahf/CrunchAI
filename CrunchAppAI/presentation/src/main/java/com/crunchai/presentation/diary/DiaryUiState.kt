package com.crunchai.presentation.diary

import com.example.crunchai.domain.model.Anomaly
import com.example.crunchai.domain.model.DiaryDay
import com.example.crunchai.domain.model.DiaryPeriod
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.model.Species

data class DiaryUiState(
    val period: DiaryPeriod = DiaryPeriod.WEEK,
    val isLoading: Boolean = true,
    val isOfflineBannerVisible: Boolean = false,
    val errorMessage: String? = null,
    val errorDetails: String? = null,
    val showErrorDetails: Boolean = false,
    val meals: List<Meal> = emptyList(),
    val anomalies: List<Anomaly> = emptyList(),
    val days: List<DiaryDay> = emptyList(),
    val averageCalmIndex: Double? = null,
    val species: Species? = null,
    val weightKg: Double? = null,
    val bodyScore: Int? = null,
    val heardPurr: Boolean = false,
    val activeSounds: Boolean = false,
    val lifestyle: PetLifestyle = PetLifestyle.TYPICAL,
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && meals.isEmpty() && anomalies.isEmpty()
}
