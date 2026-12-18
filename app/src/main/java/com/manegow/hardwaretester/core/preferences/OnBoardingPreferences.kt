package com.manegow.hardwaretester.core.preferences

import android.content.Context
import androidx.core.content.edit

class OnBoardingPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_COMPLETED, false)
    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit { putBoolean(KEY_COMPLETED, completed) }
    }

    private companion object {
        const val PREFS_NAME = "hardware_tester_onboarding_prefs"
        const val KEY_COMPLETED = "onboarding_complete"
    }
}