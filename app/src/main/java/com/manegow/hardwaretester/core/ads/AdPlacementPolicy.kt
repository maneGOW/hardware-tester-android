package com.manegow.hardwaretester.core.ads

import com.manegow.hardwaretester.core.navigation.AppRoute

enum class AdScreenSlot {
    DASHBOARD,
    SETTINGS,
    SOLUTIONS,
}

object AdPlacementPolicy {
    fun canShowBanner(
        slot: AdScreenSlot?,
        adsRemoved: Boolean
    ): Boolean {
        return !(adsRemoved || slot == null) && when (slot) {
            AdScreenSlot.DASHBOARD,
            AdScreenSlot.SOLUTIONS,
            AdScreenSlot.SETTINGS -> true
        }
    }

    fun slotForRoute(route: AppRoute): AdScreenSlot? {
        return when (route) {
            is AppRoute.Dashboard -> AdScreenSlot.DASHBOARD
            is AppRoute.Settings -> AdScreenSlot.SETTINGS
            is AppRoute.SpeakerCleaner -> AdScreenSlot.DASHBOARD
            is AppRoute.Splash,
            is AppRoute.OnBoarding,
            is AppRoute.ModuleDetail,
            is AppRoute.OledRefresh,
            is AppRoute.PrivacyPolicy,
            is AppRoute.PixelFixer -> null

            is AppRoute.Solutions -> AdScreenSlot.DASHBOARD
        }
    }
}
