package com.manegow.hardwaretester.feature.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.withContext

data class BatteryReading(
    val levelPercent: Int,
    val voltageVolts: Float,
    val temperatureCelsius: Float,
    val isCharging: Boolean,
    val statusLabel: String,
    val healthLabel: String
)

interface BatteryReader {
    suspend fun readBattery(): BatteryReading?
}

class AndroidBatteryReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers
) : BatteryReader {

    override suspend fun readBattery(): BatteryReading? = withContext(dispatchers.io) {
        val intent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return@withContext null

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val levelPercent = if (level >= 0) ((level * 100f) / scale).toInt() else 0

        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val voltageVolts = if (voltageMv > 0) voltageMv / 1000f else 0f

        val tempDeciC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureCelsius = if (tempDeciC != Int.MIN_VALUE) tempDeciC / 10f else 0f

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Cargando"
            BatteryManager.BATTERY_STATUS_FULL -> "Carga completa"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Descargando"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Sin cargar"
            else -> "Desconocido"
        }

        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Buena"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Sobrecalentamiento"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dañada"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Sobrevoltaje"
            BatteryManager.BATTERY_HEALTH_COLD -> "Fría"
            else -> "Desconocida"
        }

        BatteryReading(
            levelPercent = levelPercent,
            voltageVolts = voltageVolts,
            temperatureCelsius = temperatureCelsius,
            isCharging = isCharging,
            statusLabel = statusLabel,
            healthLabel = healthLabel
        )
    }
}
