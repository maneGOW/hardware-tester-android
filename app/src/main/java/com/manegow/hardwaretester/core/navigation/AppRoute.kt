package com.manegow.hardwaretester.core.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Dashboard: AppRoute
    @Serializable
    data class ModuleDetail(val moduleId: String): AppRoute
}