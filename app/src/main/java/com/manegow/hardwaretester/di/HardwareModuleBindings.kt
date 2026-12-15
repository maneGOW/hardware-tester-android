package com.manegow.hardwaretester.di

import com.manegow.hardwaretester.feature.battery.AndroidBatteryReader
import com.manegow.hardwaretester.feature.battery.BatteryReader
import dagger.Binds
import dagger.Module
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
}