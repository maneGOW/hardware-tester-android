package com.manegow.hardwaretester.feature.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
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
    fun observeBattery(): Flow<BatteryReading>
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
        intent.toBatteryReading()
    }

    override fun observeBattery(): Flow<BatteryReading> = callbackFlow {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

        context.registerReceiver(null, filter)?.toBatteryReading()?.let { initial ->
            trySend(initial)
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val reading = intent?.toBatteryReading() ?: return
                trySend(reading)
            }
        }

        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
        .distinctUntilChanged()
        .flowOn(dispatchers.io)

    private fun Intent.toBatteryReading(): BatteryReading {
        val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val levelPercent = if (level >= 0) ((level * 100f) / scale).toInt() else 0

        val voltageMv = getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val voltageVolts = if (voltageMv > 0) voltageMv / 1000f else 0f

        val tempDeciC = getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureCelsius = if (tempDeciC != Int.MIN_VALUE) tempDeciC / 10f else 0f

        val status = getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> context.getString(R.string.battery_status_charging)
            BatteryManager.BATTERY_STATUS_FULL -> context.getString(R.string.battery_status_full)
            BatteryManager.BATTERY_STATUS_DISCHARGING -> context.getString(R.string.battery_status_discharging)
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> context.getString(R.string.battery_status_not_charging)
            else -> context.getString(R.string.battery_status_unknown)
        }

        val health = getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> context.getString(R.string.battery_health_good)
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> context.getString(R.string.battery_health_overheat)
            BatteryManager.BATTERY_HEALTH_DEAD -> context.getString(R.string.battery_health_dead)
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> context.getString(R.string.battery_health_over_voltage)
            BatteryManager.BATTERY_HEALTH_COLD -> context.getString(R.string.battery_health_cold)
            else -> context.getString(R.string.battery_health_unknown)
        }

        return BatteryReading(
            levelPercent = levelPercent,
            voltageVolts = voltageVolts,
            temperatureCelsius = temperatureCelsius,
            isCharging = isCharging,
            statusLabel = statusLabel,
            healthLabel = healthLabel
        )
    }
}
