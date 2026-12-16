package com.crunchai.presentation.food

import com.crunchai.presentation.navigation.FoodAnalysisMode
import com.example.crunchai.domain.model.FoodAnalysis
import java.time.Instant

data class PhotoSlot(
    val bytes: ByteArray,
    val capturedAt: Instant,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PhotoSlot

        if (!bytes.contentEquals(other.bytes)) return false
        if (capturedAt != other.capturedAt) return false

        return true
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + capturedAt.hashCode()
        return result
    }
}

data class FoodAnalysisUiState(
    val mode: FoodAnalysisMode = FoodAnalysisMode.BOWL,
    val bowlBeforePhoto: PhotoSlot? = null,
    val bowlAfterPhoto: PhotoSlot? = null,
    val feedLabelPhoto: PhotoSlot? = null,
    val isAnalyzing: Boolean = false,
    val isOfflinePending: Boolean = false,
    val serverError: String? = null,
    val serverErrorDetails: String? = null,
    val showErrorDetails: Boolean = false,
    val bowlResult: FoodAnalysis? = null,
    val feedResult: FoodAnalysis? = null,
) {
    val hasAnyPhotoForCurrentMode: Boolean
        get() =
            when (mode) {
                FoodAnalysisMode.BOWL -> bowlBeforePhoto != null || bowlAfterPhoto != null
                FoodAnalysisMode.LABEL -> feedLabelPhoto != null
            }

    val currentResult: FoodAnalysis?
        get() =
            when (mode) {
                FoodAnalysisMode.BOWL -> bowlResult
                FoodAnalysisMode.LABEL -> feedResult
            }
}
