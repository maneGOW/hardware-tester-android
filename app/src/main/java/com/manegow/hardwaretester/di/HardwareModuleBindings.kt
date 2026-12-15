package com.manegow.hardwaretester.di

import com.manegow.hardwaretester.feature.battery.AndroidBatteryReader
import com.manegow.hardwaretester.feature.battery.BatteryReader
import com.manegow.hardwaretester.feature.sensors.AndroidSensorsReader
import com.manegow.hardwaretester.feature.sensors.SensorThresholdsConfig
import com.manegow.hardwaretester.feature.sensors.SensorsReader
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HardwareModuleBindings {

    @Binds
    @Singleton
    abstract fun bindBatteryReader(
        impl: AndroidBatteryReader
    ): BatteryReader

    @Binds
    @Singleton
    abstract fun bindSensorsReader(
        impl: AndroidSensorsReader
    ): SensorsReader

    companion object {
        @Provides
        @JvmStatic
        fun provideSensorThresholdsConfig(): SensorThresholdsConfig = SensorThresholdsConfig()
    }
}
