package com.manegow.hardwaretester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.navigation.AppRoute
import com.manegow.hardwaretester.feature.battery.BatteryTestScreen
import com.manegow.hardwaretester.feature.audio.AudioTestScreen
import com.manegow.hardwaretester.feature.cameras.CamerasScreen
import com.manegow.hardwaretester.feature.connectivity.ConnectivityScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardContent
import com.manegow.hardwaretester.feature.dashboard.DashboardScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardUiState
import com.manegow.hardwaretester.feature.display.DisplayTestScreen
import com.manegow.hardwaretester.feature.sensors.SensorsTestScreen
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HardwareTesterTheme {
                HardwareTesterNavHost()
            }
        }
    }
}

@Composable
fun HardwareTesterNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = AppRoute.Dashboard
    ) {
        composable<AppRoute.Dashboard> {
            DashboardScreen(
                onModuleClick = { module ->
                    navController.navigate(AppRoute.ModuleDetail(module.id))
                }
            )
        }
        composable<AppRoute.ModuleDetail> { backStackEntry ->
            val route: AppRoute.ModuleDetail = backStackEntry.toRoute()
            when(route.moduleId) {
                HardwareModule.BATTERY.id -> {
                    BatteryTestScreen(onNavigateBack = { navController.popBackStack()} )
                }

                HardwareModule.SENSORS.id -> {
                    SensorsTestScreen(onNavigateBack = { navController.popBackStack()} )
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
            onResetClick = {}
        )
    }
}
