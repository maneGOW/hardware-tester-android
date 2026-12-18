package com.manegow.hardwaretester.feature.sensors

import android.hardware.SensorManager

data class SensorThresholdsConfig(
    val accelDeltaThreshold: Float = 2.5f,
    val gyroSpeedThreshold: Float = 1.5f,
    val lightDeltaThreshold: Float = 25.0f,
    val proxDeltaThreshold: Float = 2.5f,
    val samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_UI,
    val guidedSensorTimeoutMs: Long = 8_000L
)
