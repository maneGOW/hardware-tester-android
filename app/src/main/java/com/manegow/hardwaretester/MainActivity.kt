package com.manegow.hardwaretester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.navigation.AppRoute
import com.manegow.hardwaretester.feature.audio.AudioTestScreen
import com.manegow.hardwaretester.feature.battery.BatteryTestScreen
import com.manegow.hardwaretester.feature.cameras.CamerasScreen
import com.manegow.hardwaretester.feature.connectivity.ConnectivityScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardContent
import com.manegow.hardwaretester.feature.dashboard.DashboardScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardUiState
import com.manegow.hardwaretester.feature.display.DisplayTestScreen
import com.manegow.hardwaretester.feature.sensors.SensorsTestScreen
import com.manegow.hardwaretester.feature.settings.SettingsScreen
import com.manegow.hardwaretester.feature.splash.SplashScreen
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import com.manegow.hardwaretester.ui.theme.ThemeMode
import com.manegow.hardwaretester.ui.theme.ThemePreferences
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePreferences = remember(context) { ThemePreferences(context) }
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as ComponentActivity).window
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkTheme
                }
            }

            HardwareTesterTheme(
                themeMode = themeMode,
                darkTheme = isDarkTheme
            ) {
                HardwareTesterNavHost(
                    selectedThemeMode = themeMode,
                    onSelectThemeMode = themePreferences::setThemeMode
                )
            }
        }
    }
}

@Composable
fun HardwareTesterNavHost(
    selectedThemeMode: ThemeMode = ThemeMode.SYSTEM,
    onSelectThemeMode: (ThemeMode) -> Unit = {}
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = AppRoute.Splash
    ) {
        composable<AppRoute.Splash> {
            SplashScreen(
                onFinished = {
                    navController.navigate(AppRoute.Dashboard) {
                        popUpTo<AppRoute.Splash> { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<AppRoute.Dashboard> {
            DashboardScreen(
                onModuleClick = { module ->
                    navController.navigate(AppRoute.ModuleDetail(module.id))
                },
                onSettingsClick = {
                    navController.navigate(AppRoute.Settings)
                }
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(
                selectedThemeMode = selectedThemeMode,
                onSelectThemeMode = onSelectThemeMode,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.ModuleDetail> { backStackEntry ->
            val route: AppRoute.ModuleDetail = backStackEntry.toRoute()
            when (route.moduleId) {
                HardwareModule.BATTERY.id -> {
                    BatteryTestScreen(onNavigateBack = { navController.popBackStack() })
                }

                HardwareModule.SENSORS.id -> {
                    SensorsTestScreen(onNavigateBack = { navController.popBackStack() })
                }

                HardwareModule.DISPLAY.id -> {
                    DisplayTestScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                HardwareModule.CONNECTIVITY.id -> {
                    ConnectivityScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                HardwareModule.CAMERAS.id -> {
                    CamerasScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                HardwareModule.AUDIO.id -> {
                    AudioTestScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                else -> {
                    ModulePlaceholderScreen(moduleId = route.moduleId)
                }
            }
        }
    }
}

@Composable
private fun ModulePlaceholderScreen(moduleId: String) {
    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "Módulo en construcción: $moduleId")
        }
    }
}

@Preview(showBackground = true, name = "Main Shell Preview")
@Composable
private fun MainActivityPreview() {
    HardwareTesterTheme {
        DashboardContent(
            state = DashboardUiState.fromResults(emptyMap()),
            onModuleClick = {},
            onSettingsClick = {},
            onResetClick = {}
        )
    }
}
