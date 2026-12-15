package com.manegow.hardwaretester.feature.sensors

import android.hardware.SensorManager

data class SensorThresholdsConfig(
    val accelDeltaThreshold: Float = 1.5f,
    val gyroSpeedThreshold: Float = 0.8f,
    val lightDeltaThreshold: Float = 20.0f,
    val proxDeltaThreshold: Float = 2.0f,
    val samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_UI
)
