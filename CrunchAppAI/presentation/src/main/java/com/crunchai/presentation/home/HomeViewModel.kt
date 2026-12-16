package com.crunchai.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crunchai.presentation.common.toUserMessage
import com.example.crunchai.domain.common.DomainResult
import com.example.crunchai.domain.model.DiaryPeriod
import com.example.crunchai.domain.usecase.GetDiaryUseCase
import com.example.crunchai.domain.usecase.ObserveAccountEmailUseCase
import com.example.crunchai.domain.usecase.ObservePetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val observePetUseCase: ObservePetUseCase,
        private val getDiaryUseCase: GetDiaryUseCase,
        private val observeAccountEmail: ObserveAccountEmailUseCase? = null,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(HomeUiState())
        val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

        init {
            observePet()
            observeEmail()
            loadDiary(_uiState.value.selectedPeriod)
        }

        private fun observeEmail() {
            if (observeAccountEmail != null) {
                viewModelScope.launch {
                    observeAccountEmail().collect { email ->
                        _uiState.update { it.copy(userEmail = email) }
                    }
                }
            }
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
