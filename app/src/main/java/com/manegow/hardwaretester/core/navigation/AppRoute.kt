package com.manegow.hardwaretester.core.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {

    @Serializable
    data object PrivacyPolicy: AppRoute
    @Serializable
    data object OledRefresh: AppRoute
    @Serializable
    data object PixelFixer: AppRoute
    @Serializable
    data object SpeakerCleaner: AppRoute
    @Serializable
    data object Solutions: AppRoute

    @Serializable
    data object OnBoarding: AppRoute

    @Serializable
    data object Settings: AppRoute

    @Serializable
    data object Splash: AppRoute
    @Serializable
    data object Dashboard: AppRoute
    @Serializable
    data class ModuleDetail(val moduleId: String): AppRoute
}