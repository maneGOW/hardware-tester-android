package com.manegow.hardwaretester.core.ads

import android.content.Context
import com.google.android.gms.ads.MobileAds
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
            // IDs de prueba oficiales de Google Mobile Ads para Banner
            AdScreenSlot.DASHBOARD -> TEST_BANNER_AD_UNIT_ID
            AdScreenSlot.SETTINGS -> TEST_BANNER_AD_UNIT_ID
            AdScreenSlot.SOLUTIONS -> TEST_BANNER_AD_UNIT_ID
        }
    }

    companion object {
        const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    }
}
