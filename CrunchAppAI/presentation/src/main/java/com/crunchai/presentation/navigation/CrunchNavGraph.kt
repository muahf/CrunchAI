package com.crunchai.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.crunchai.presentation.auth.AuthRoute
import com.crunchai.presentation.diary.DiaryRoute
import com.crunchai.presentation.food.FoodAnalysisRoute
import com.crunchai.presentation.home.HomeRoute
import com.crunchai.presentation.home.HomeViewModel
import com.crunchai.presentation.monitor.MonitorRoute
import com.crunchai.presentation.pairing.PairingRoute
import com.crunchai.presentation.pet.PetProfileRoute
import com.crunchai.presentation.splash.SplashScreen
import com.crunchai.presentation.station.StationRoute
import com.example.crunchai.domain.model.DeviceRole

@Composable
fun CrunchNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = CrunchDestination.Splash,
        modifier = modifier,
    ) {
        composable<CrunchDestination.Splash> {
            SplashScreen(
                onSplashFinished = {
                    navController.navigate(CrunchDestination.Auth) {
                        popUpTo(CrunchDestination.Splash) { inclusive = true }
                    }
                },
            )
        }
        composable<CrunchDestination.Home> { backStackEntry ->
            val homeViewModel: HomeViewModel = hiltViewModel(backStackEntry)
            val pairedFlag by backStackEntry.savedStateHandle
                .getStateFlow("station_paired", false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(pairedFlag) {
                if (pairedFlag) {
                    homeViewModel.setStationPaired(true)
                }
            }

            HomeRoute(
                onNavigateToDiary = { navController.navigate(CrunchDestination.Diary) },
                onNavigateToPairing = {
                    navController.navigate(CrunchDestination.Pairing(DeviceRole.OBSERVER))
                },
                onNavigateToFoodAnalysis = {
                    navController.navigate(CrunchDestination.FoodAnalysis(FoodAnalysisMode.BOWL))
                },
                onNavigateToPetProfile = { navController.navigate(CrunchDestination.PetProfile) },
                onNavigateToMonitor = { navController.navigate(CrunchDestination.Monitor) },
                viewModel = homeViewModel,
            )
        }

        composable<CrunchDestination.Station> {
            StationRoute(
                onNavigateToPairing = {
                    navController.navigate(CrunchDestination.Pairing(DeviceRole.STATION))
                },
            )
        }

        composable<CrunchDestination.Diary> {
            DiaryRoute(
                onNavigateToHome = {
                    navController.navigate(CrunchDestination.Home) {
                        popUpTo(CrunchDestination.Home) { inclusive = true }
                    }
                },
                onNavigateToPet = {
                    navController.navigate(CrunchDestination.PetProfile) {
                        popUpTo(CrunchDestination.Home)
                    }
                },
            )
        }

        composable<CrunchDestination.Pairing> { entry ->
            val args = entry.toRoute<CrunchDestination.Pairing>()
            PairingRoute(
                role = args.role,
                onBack = { navController.popBackStack() },
                onPairedDone = {
                    runCatching {
                        navController.getBackStackEntry<CrunchDestination.Home>()
                            .savedStateHandle["station_paired"] = true
                    }
                    navController.navigate(CrunchDestination.Home) {
                        popUpTo(CrunchDestination.Home) { inclusive = true }
                    }
                },
            )
        }

        composable<CrunchDestination.FoodAnalysis> { entry ->
            val args = entry.toRoute<CrunchDestination.FoodAnalysis>()
            FoodAnalysisRoute(
                initialMode = args.mode,
                onBack = { navController.popBackStack() },
            )
        }

        composable<CrunchDestination.PetProfile> {
            PetProfileRoute(
                onNavigateToHome = {
                    navController.navigate(CrunchDestination.Home) {
                        popUpTo(CrunchDestination.Home) { inclusive = true }
                    }
                },
                onNavigateToDiary = {
                    navController.navigate(CrunchDestination.Diary) {
                        popUpTo(CrunchDestination.Home)
                    }
                },
            )
        }

        composable<CrunchDestination.Monitor> {
            MonitorRoute(
                onBack = { navController.popBackStack() },
            )
        }

        composable<CrunchDestination.Auth> {
            AuthRoute(
                onAuthenticated = { role, isNewRegistration ->
                    val destination: CrunchDestination =
                        when {
                            isNewRegistration && role == DeviceRole.OBSERVER -> CrunchDestination.PetProfile
                            role == DeviceRole.STATION -> CrunchDestination.Station
                            else -> CrunchDestination.Home
                        }
                    navController.navigate(destination) {
                        popUpTo(CrunchDestination.Auth) { inclusive = true }
                    }
                },
            )
        }
    }
}
