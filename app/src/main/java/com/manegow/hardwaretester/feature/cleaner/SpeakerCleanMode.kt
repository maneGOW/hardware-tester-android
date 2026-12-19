package com.manegow.hardwaretester.feature.cleaner

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class SpeakerCleanMode(
    @StringRes val labelRes: Int,
    @StringRes val detailRes: Int
) {
    PULSE_165_HZ(
        labelRes = R.string.cleaner_mode_pulse_165_label,
        detailRes = R.string.cleaner_mode_pulse_165_detail
    ),
    SWEEP_100_400_HZ(
        labelRes = R.string.cleaner_mode_sweep_100_400_label,
        detailRes = R.string.cleaner_mode_sweep_100_400_detail
    ),
    CONTINUOUS_165_HZ(
        labelRes = R.string.cleaner_mode_continuous_165_label,
        detailRes = R.string.cleaner_mode_continuous_165_detail
    )
}