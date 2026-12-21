package com.manegow.hardwaretester

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.manegow.hardwaretester.core.ads.AdScreenSlot
import com.manegow.hardwaretester.core.ads.AdsManager
import com.manegow.hardwaretester.core.ads.HardwareAdBanner
import com.manegow.hardwaretester.core.billing.BillingManager
import com.manegow.hardwaretester.core.billing.UserEntitlements
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.navigation.AppRoute
import com.manegow.hardwaretester.core.preferences.OnBoardingPreferences
import com.manegow.hardwaretester.feature.audio.AudioTestScreen
import com.manegow.hardwaretester.feature.battery.BatteryTestScreen
import com.manegow.hardwaretester.feature.burnin.OledBurnInScreen
import com.manegow.hardwaretester.feature.cameras.CamerasScreen
import com.manegow.hardwaretester.feature.cleaner.SpeakerCleanerScreen
import com.manegow.hardwaretester.feature.cleaner.SpeakerCleanerViewModel
import com.manegow.hardwaretester.feature.connectivity.ConnectivityScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardContent
import com.manegow.hardwaretester.feature.dashboard.DashboardScreen
import com.manegow.hardwaretester.feature.dashboard.DashboardUiState
import com.manegow.hardwaretester.feature.display.DisplayTestScreen
import com.manegow.hardwaretester.feature.legal.PrivacyPolicyScreen
import com.manegow.hardwaretester.feature.onboarding.OnboardingScreen
import com.manegow.hardwaretester.feature.pixel.PixelFixerScreen
import com.manegow.hardwaretester.feature.sensors.SensorsTestScreen
import com.manegow.hardwaretester.feature.settings.SettingsScreen
import com.manegow.hardwaretester.feature.solutions.SolutionsScreen
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import com.manegow.hardwaretester.ui.theme.ThemeMode
import com.manegow.hardwaretester.ui.theme.ThemePreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var billingManager: BillingManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        adsManager.initializeIfNeeded()
        billingManager.startConnectionIfNeeded()

        setContent {
            val context = LocalContext.current
            val themePreferences = remember(context) { ThemePreferences(context) }
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()
            val entitlements by billingManager.entitlements.collectAsStateWithLifecycle()
            val billingMessage by billingManager.billingMessage.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = view.context.findActivity()?.window ?: return@SideEffect
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkTheme
                }
            }

            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            LaunchedEffect(billingMessage) {
                val message = billingMessage
                if (!message.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(message)
                    billingManager.clearMessage()
                }
            }

            HardwareTesterTheme(
                themeMode = themeMode,
                darkTheme = isDarkTheme
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HardwareTesterNavHost(
                        selectedThemeMode = themeMode,
                        onSelectThemeMode = themePreferences::setThemeMode,
                        entitlements = entitlements,
                        dashboardAdUnitId = adsManager.bannerAdUnitId(AdScreenSlot.DASHBOARD),
                        solutionsAdUnitId = adsManager.bannerAdUnitId(AdScreenSlot.SOLUTIONS),
                        settingsAdUnitId = adsManager.bannerAdUnitId(AdScreenSlot.SETTINGS),
                        onRemoveAdsClick = {
                            billingManager.launchRemoveAdsPurchase(this@MainActivity)
                        },
                        onRestorePurchasesClick = {
                            scope.launch {
                                billingManager.refreshPurchases()
                            }
                        }
                    )

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::billingManager.isInitialized) {
            billingManager.startConnectionIfNeeded()
        }
    }
}

@Composable
fun HardwareTesterNavHost(
    selectedThemeMode: ThemeMode = ThemeMode.SYSTEM,
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    entitlements: UserEntitlements = UserEntitlements(),
    dashboardAdUnitId: String = AdsManager.BANNER_AD_UNIT_ID,
    solutionsAdUnitId: String = AdsManager.BANNER_AD_UNIT_ID,
    settingsAdUnitId: String = AdsManager.BANNER_AD_UNIT_ID,
    onRemoveAdsClick: () -> Unit = {},
    onRestorePurchasesClick: () -> Unit = {},
    privacyUrl: String = "https://manegow.github.io/hardware-tester-privacy/",
    termsUrl: String = "https://manegow.github.io/hardware-tester-terms-and-conditions/"
) {
    val context = LocalContext.current
    val onboardingPreferences = remember(context) { OnBoardingPreferences(context) }
    val onboardingCompleted = remember(onboardingPreferences) {
        onboardingPreferences.isOnboardingCompleted()
    }
    val startDestination = if (onboardingCompleted) {
        AppRoute.Dashboard
    } else {
        AppRoute.OnBoarding
    }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isDashboardSelected = currentDestination?.hierarchy?.any {
        it.hasRoute<AppRoute.Dashboard>()
    } == true
    val isSolutionsSelected = currentDestination?.hierarchy?.any {
        it.hasRoute<AppRoute.Solutions>()
    } == true
    val showBottomBar = isDashboardSelected || isSolutionsSelected

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(windowInsets = WindowInsets.navigationBars) {
                    NavigationBarItem(
                        selected = isDashboardSelected,
                        onClick = {
                            navController.navigate(AppRoute.Dashboard) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_tester)) }
                    )

                    NavigationBarItem(
                        selected = isSolutionsSelected,
                        onClick = {
                            navController.navigate(AppRoute.Solutions) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_solutions)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable<AppRoute.OnBoarding> {
                OnboardingScreen(
                    onFinish = {
                        onboardingPreferences.setOnboardingCompleted(true)
                        navController.navigate(AppRoute.Dashboard) {
                            popUpTo<AppRoute.OnBoarding> { inclusive = true }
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
                    },
                    adsRemoved = entitlements.adsRemoved,
                    bannerAdUnitId = dashboardAdUnitId
                )
            }

            composable<AppRoute.Solutions> {
                SolutionsScreen(
                    onOpenSpeakerCleaner = {
                        navController.navigate(AppRoute.SpeakerCleaner)
                    },
                    onOpenPixelFixer = {
                        navController.navigate(AppRoute.PixelFixer)
                    },
                    onOpenOledRefresh = {
                        navController.navigate(AppRoute.OledRefresh)
                    },
                    onSettingsClick = {
                        navController.navigate(AppRoute.Settings)
                    },
                    adsRemoved = entitlements.adsRemoved,
                    bannerAdUnitId = solutionsAdUnitId
                )
            }

            composable<AppRoute.PixelFixer> {
                PixelFixerScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable<AppRoute.OledRefresh> {
                OledBurnInScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable<AppRoute.SpeakerCleaner> {
                val viewModel: SpeakerCleanerViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SpeakerCleanerScreen(
                    uiState = uiState,
                    onSelectMode = viewModel::selectMode,
                    onSelectDuration = viewModel::selectDuration,
                    onStartCleaning = viewModel::startCleaning,
                    onStopCleaning = viewModel::stopCleaning,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Settings> {
                SettingsScreen(
                    selectedThemeMode = selectedThemeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    onNavigateBack = { navController.popBackStack() },
                    adsRemoved = entitlements.adsRemoved,
                    onRemoveAdsClick = onRemoveAdsClick,
                    onRestorePurchasesClick = onRestorePurchasesClick,
                    onPrivacyPolicyClick = {
                        openExternalUrl(context, privacyUrl)
                    },
                    onTermsClick = {
                        openExternalUrl(context, termsUrl)
                    },
                    bannerAdUnitId = settingsAdUnitId
                )
            }

            composable<AppRoute.PrivacyPolicy> {
                PrivacyPolicyScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenExternal = { url -> openExternalUrl(context, url) }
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
}

private fun openExternalUrl(context: Context, url: String) {
    val uri = android.net.Uri.parse(url)
    runCatching {
        androidx.browser.customtabs.CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    }.onFailure {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
        )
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
            Text(text = stringResource(R.string.module_under_construction, moduleId))        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, name = "Main Shell Preview")
@Composable
private fun MainActivityPreview() {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        HardwareTesterTheme {
            DashboardContent(
                state = DashboardUiState.fromResults(emptyMap()),
                onModuleClick = {},
                onSettingsClick = {},
                onResetClick = {},
                adsRemoved = true
            )
        }
    }
}
