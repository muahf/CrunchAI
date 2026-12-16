package com.crunchai.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crunchai.presentation.auth.AuthScreen
import com.crunchai.presentation.auth.AuthUiState
import com.crunchai.presentation.diary.DiaryScreen
import com.crunchai.presentation.diary.DiaryUiState
import com.crunchai.presentation.food.FoodAnalysisScreen
import com.crunchai.presentation.food.FoodAnalysisUiState
import com.crunchai.presentation.home.HomeContentState
import com.crunchai.presentation.home.HomeScreen
import com.crunchai.presentation.home.HomeUiState
import com.crunchai.presentation.monitor.MonitorConnectionState
import com.crunchai.presentation.monitor.MonitorScreen
import com.crunchai.presentation.monitor.MonitorUiState
import com.crunchai.presentation.pairing.ObserverPairingScreen
import com.crunchai.presentation.pairing.ObserverScanState
import com.crunchai.presentation.pairing.PairingUiState
import com.crunchai.presentation.pet.PetProfileScreen
import com.crunchai.presentation.pet.PetProfileUiState
import com.crunchai.presentation.splash.SplashScreen
import com.crunchai.presentation.station.StationScreen
import com.crunchai.presentation.station.StationUiState
import com.crunchai.presentation.ui.theme.CrunchAiTheme
import com.example.crunchai.domain.model.DeviceRole
import com.example.crunchai.domain.model.Pet
import com.example.crunchai.domain.model.Species
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreensUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authErrorOffersRetry() {
        var retries = 0
        render {
            AuthScreen(
                state = AuthUiState(formError = "Сервер временно недоступен"),
                onEmailChange = {},
                onPasswordChange = {},
                onRepeatPasswordChange = {},
                onRoleChange = {},
                onModeChange = {},
                onSubmit = { retries++ },
            )
        }
        composeRule.onNodeWithText("Сервер временно недоступен").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun homeErrorOffersRetry() {
        var retries = 0
        render {
            HomeScreen(
                state = HomeUiState(contentState = HomeContentState.Error("Нет интернета")),
                onRetry = { retries++ },
                onNavigateToPairing = {},
                onNavigateToFoodAnalysis = {},
                onNavigateToPetProfile = {},
                onNavigateToDiary = {},
                onNavigateToMonitor = {},
            )
        }
        composeRule.onNodeWithText("Нет интернета").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun diaryErrorOffersRetry() {
        var retries = 0
        render {
            DiaryScreen(
                state = DiaryUiState(isLoading = false, errorMessage = "Ошибка загрузки дневника"),
                onSelectPeriod = {},
                onRetry = { retries++ },
                onToggleErrorDetails = {},
                onOpenHome = {},
                onNavigateToPet = {},
                onExportClick = {},
            )
        }
        composeRule.onNodeWithText("Ошибка загрузки дневника").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun foodAnalysisErrorOffersRetry() {
        var retries = 0
        render {
            FoodAnalysisScreen(
                state = FoodAnalysisUiState(serverError = "ИИ временно недоступен"),
                onBack = {},
                onModeChange = {},
                onCaptureBowl = {},
                onCaptureFeed = {},
                onPickFromGallery = {},
                onRetry = { retries++ },
                onToggleDetails = {},
            )
        }
        composeRule.onNodeWithText("ИИ временно недоступен").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun monitorOfflineStateOffersRetry() {
        var retries = 0
        render {
            MonitorScreen(
                state = MonitorUiState(connectionState = MonitorConnectionState.NO_INTERNET),
                onBack = {},
                onStartStream = { retries++ },
                onStopStream = {},
                onToggleErrorDetails = {},
            )
        }
        composeRule.onNodeWithText("Нет подключения").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun pairingOfflineStateOffersRetry() {
        var retries = 0
        render {
            ObserverPairingScreen(
                state = PairingUiState(role = DeviceRole.OBSERVER, observerState = ObserverScanState.OFFLINE),
                hasCameraPermission = false,
                onBack = {},
                onCodeScanned = {},
                onOpenManualInput = {},
                onScanAgain = { retries++ },
                onToggleDetails = {},
                onPairedDone = {},
            )
        }
        composeRule.onNodeWithText("Нет подключения").assertExists()
        composeRule.onNodeWithText("Проверить снова").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun petProfileErrorOffersRetry() {
        var retries = 0
        render {
            PetProfileScreen(
                state = PetProfileUiState(serverError = "Не удалось сохранить профиль"),
                onAddPhotoClick = {},
                onNameChange = {},
                onSpeciesChange = { _: Species -> },
                onAgeChange = {},
                onAgeUnitChange = {},
                onWeightChange = {},
                onBodyScoreChange = {},
                onSave = { retries++ },
                onNavigateToHome = {},
                onNavigateToDiary = {},
            )
        }
        composeRule.onNodeWithText("Не удалось сохранить профиль").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun stationSyncErrorOffersRetry() {
        var retries = 0
        render {
            StationScreen(
                state = StationUiState(syncError = "Не удалось отправить события"),
                hasMicPermission = false,
                onToggleListening = {},
                onRetrySync = { retries++ },
                onInfoClick = {},
            )
        }
        composeRule.onNodeWithText("Не удалось отправить события на сервер. Ждут отправки: 0.").assertExists()
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun homeContentShowsPetName() {
        render {
            HomeScreen(
                state =
                    HomeUiState(
                        pet = Pet(id = "1", name = "Рекс", species = Species.DOG),
                        contentState = HomeContentState.Empty,
                        isStationPaired = true,
                    ),
                onRetry = {},
                onNavigateToPairing = {},
                onNavigateToFoodAnalysis = {},
                onNavigateToPetProfile = {},
                onNavigateToDiary = {},
                onNavigateToMonitor = {},
            )
        }
        composeRule.onNodeWithText("Рекс").assertExists()
    }

    @Test
    fun stationWithoutMicrophoneExplainsDenial() {
        render {
            StationScreen(
                state = StationUiState(isModelLoading = false, isListening = false),
                hasMicPermission = false,
                onToggleListening = {},
                onRetrySync = {},
                onInfoClick = {},
            )
        }
        composeRule.onNodeWithText("Нет доступа к микрофону. Распознавание звуков недоступно.").assertExists()
    }

    @Test
    fun splashScreenShowsTitleAndFinishes() {
        render {
            SplashScreen(onSplashFinished = {})
        }
        composeRule.onNodeWithText("CrunchAI").assertExists()
    }

    private fun render(content: @Composable () -> Unit) {
        composeRule.setContent {
            CrunchAiTheme {
                content()
            }
        }
    }
}
