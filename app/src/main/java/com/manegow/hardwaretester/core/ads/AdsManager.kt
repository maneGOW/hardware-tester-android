package com.manegow.hardwaretester.core.ads

import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.manegow.hardwaretester.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val isInitialized = AtomicBoolean(false)

    private val _sdkReady = MutableStateFlow(false)
    val sdkReady: StateFlow<Boolean> = _sdkReady.asStateFlow()

    fun initializeIfNeeded() {
        if (isInitialized.compareAndSet(false, true)) {
            MobileAds.initialize(context) {
                _sdkReady.value = true
            }
        }
    }

    fun bannerAdUnitId(slot: AdScreenSlot): String {
        return when (slot) {
            AdScreenSlot.DASHBOARD,
            AdScreenSlot.SETTINGS,
            AdScreenSlot.SOLUTIONS -> BANNER_AD_UNIT_ID
        }
    }

    companion object {
        const val BANNER_AD_UNIT_ID = BuildConfig.ADMOB_BANNER_ID
    }
}
