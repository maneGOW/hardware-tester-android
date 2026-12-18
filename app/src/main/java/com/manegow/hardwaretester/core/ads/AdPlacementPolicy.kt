package com.manegow.hardwaretester.core.ads

import com.manegow.hardwaretester.core.navigation.AppRoute

enum class AdScreenSlot {
    DASHBOARD,
    SETTINGS,
    SOLUTIONS,
}

object AdPlacementPolicy {

    /**
     * Determina si un slot de pantalla puede mostrar anuncios.
     * Por regla de producto, solo se permiten anuncios en Dashboard y Ajustes,
     * y nunca mientras el usuario tenga adsRemoved = true o esté en pruebas de hardware.
     */
    fun canShowBanner(
        slot: AdScreenSlot?,
        adsRemoved: Boolean
    ): Boolean {
        if (adsRemoved || slot == null) return false
        return when (slot) {
            AdScreenSlot.DASHBOARD,
            AdScreenSlot.SOLUTIONS,
            AdScreenSlot.SETTINGS -> true
        }
    }

    /**
     * Mapea una ruta de navegación a su slot permitido de anuncios.
     * Rutas como Splash o ModuleDetail (pantalla, táctil, audio, sensores, etc.)
     * devuelven null para bloquear anuncios por completo.
     */
    fun slotForRoute(route: AppRoute): AdScreenSlot? {
        return when (route) {
            is AppRoute.Dashboard -> AdScreenSlot.DASHBOARD
            is AppRoute.Settings -> AdScreenSlot.SETTINGS
            is AppRoute.SpeakerCleaner -> AdScreenSlot.DASHBOARD
            is AppRoute.Splash,
            is AppRoute.OnBoarding,
            is AppRoute.ModuleDetail,
            is AppRoute.OledRefresh,
            is AppRoute.PixelFixer -> null

            is AppRoute.Solutions -> AdScreenSlot.DASHBOARD
        }
    }
}
