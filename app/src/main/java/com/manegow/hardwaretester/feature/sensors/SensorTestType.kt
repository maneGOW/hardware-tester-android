package com.manegow.hardwaretester.feature.sensors

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class SensorTestType(
    @StringRes val titleRes: Int,
    @StringRes val instructionRes: Int
) {
    ACCELEROMETER(
        titleRes = R.string.sensor_type_accelerometer_title,
        instructionRes = R.string.sensor_type_accelerometer_instruction
    ),
    GYROSCOPE(
        titleRes = R.string.sensor_type_gyroscope_title,
        instructionRes = R.string.sensor_type_gyroscope_instruction
    ),
    LIGHT(
        titleRes = R.string.sensor_type_light_title,
        instructionRes = R.string.sensor_type_light_instruction
    ),
    PROXIMITY(
        titleRes = R.string.sensor_type_proximity_title,
        instructionRes = R.string.sensor_type_proximity_instruction
    )
}
