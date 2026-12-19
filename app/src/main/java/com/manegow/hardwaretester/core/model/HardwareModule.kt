package com.manegow.hardwaretester.core.model

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class HardwareModule(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int
) {
    BATTERY(
        id = "battery",
        titleRes = R.string.module_battery_title,
        descriptionRes = R.string.module_battery_desc
    ),
    DISPLAY(
        id = "display",
        titleRes = R.string.module_display_title,
        descriptionRes = R.string.module_display_desc
    ),
    AUDIO(
        id = "audio",
        titleRes = R.string.module_audio_title,
        descriptionRes = R.string.module_audio_desc
    ),
    SENSORS(
        id = "sensors",
        titleRes = R.string.module_sensors_title,
        descriptionRes = R.string.module_sensors_desc
    ),
    CONNECTIVITY(
        id = "connectivity",
        titleRes = R.string.module_connectivity_title,
        descriptionRes = R.string.module_connectivity_desc
    ),
    CAMERAS(
        id = "cameras",
        titleRes = R.string.module_cameras_title,
        descriptionRes = R.string.module_cameras_desc
    )
}
