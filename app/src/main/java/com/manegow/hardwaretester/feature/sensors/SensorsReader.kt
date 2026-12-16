package com.manegow.hardwaretester.feature.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

data class GuidedSensorsSnapshot(
    val items: List<GuidedSensorItem>
) {
    val availableCount: Int get() = items.count { it.isAvailable }
    val passedCount: Int get() = items.count { it.status == IndividualSensorStatus.PASSED }
    val allAvailablePassed: Boolean
        get() = availableCount > 0 && items.filter { it.isAvailable }.all { it.status == IndividualSensorStatus.PASSED }
}

interface SensorsReader {
    fun observeGuidedSensors(): Flow<GuidedSensorsSnapshot>
    fun resetMeasurements()
}

class AndroidSensorsReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val thresholds: SensorThresholdsConfig = SensorThresholdsConfig()
) : SensorsReader {

    private val resetEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun resetMeasurements() {
        resetEvents.tryEmit(Unit)
    }

    override fun observeGuidedSensors(): Flow<GuidedSensorsSnapshot> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            trySend(
                GuidedSensorsSnapshot(
                    items = SensorTestType.entries.map { type ->
                        GuidedSensorItem(
                            type = type,
                            isAvailable = false,
                            latestReadingText = "SensorManager no disponible",
                            progressFraction = 0f,
                            thresholdDescription = "No disponible",
                            status = IndividualSensorStatus.UNAVAILABLE
                        )
                    }
                )
            )
            close()
            return@callbackFlow
        }

        val sensorsByType = mapOf(
            SensorTestType.ACCELEROMETER to sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorTestType.GYROSCOPE to sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE),
            SensorTestType.LIGHT to sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT),
            SensorTestType.PROXIMITY to sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        )

        // Umbrales más graduales para evitar que la barra se llene con un micro-movimiento
        val accelTarget = maxOf(thresholds.accelDeltaThreshold, 4.5f)
        val gyroTarget = maxOf(thresholds.gyroSpeedThreshold, 2.5f)
        val lightTarget = maxOf(thresholds.lightDeltaThreshold, 35f)
        val proxTarget = maxOf(thresholds.proxDeltaThreshold, 4.0f)

        var accelBaselineMag: Float? = null
        var accelMaxDelta = 0f
        var accelText = if (sensorsByType[SensorTestType.ACCELEROMETER] != null) {
            "Inclina o agita el celular..."
        } else {
            "No disponible"
        }

        var gyroMaxSpeed = 0f
        var gyroText = if (sensorsByType[SensorTestType.GYROSCOPE] != null) {
            "Gira el celular..."
        } else {
            "No disponible"
        }

        var lightBaseline: Float? = null
        var lightMaxDelta = 0f
        var lightText = if (sensorsByType[SensorTestType.LIGHT] != null) {
            "Cambia la luz sobre el sensor..."
        } else {
            "No disponible"
        }

        var proxBaseline: Float? = null
        var proxMaxDelta = 0f
        var proxText = if (sensorsByType[SensorTestType.PROXIMITY] != null) {
            "Acerca la mano al sensor..."
        } else {
            "No disponible"
        }

        fun buildSnapshot(): GuidedSensorsSnapshot {
            val items = SensorTestType.entries.map { type ->
                val sensor = sensorsByType[type]
                if (sensor == null) {
                    GuidedSensorItem(
                        type = type,
                        isAvailable = false,
                        latestReadingText = "No disponible en este equipo",
                        progressFraction = 0f,
                        thresholdDescription = "Sensor ausente",
                        status = IndividualSensorStatus.UNAVAILABLE
                    )
                } else {
                    when (type) {
                        SensorTestType.ACCELEROMETER -> {
                            val progress = (accelMaxDelta / accelTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = accelText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Meta: Δ %.1f m/s² (máx: %.2f)",
                                    accelTarget,
                                    accelMaxDelta
                                ),
                                status = if (accelMaxDelta >= accelTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                }
                            )
                        }

                        SensorTestType.GYROSCOPE -> {
                            val progress = (gyroMaxSpeed / gyroTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = gyroText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Meta: %.1f rad/s (máx: %.2f)",
                                    gyroTarget,
                                    gyroMaxSpeed
                                ),
                                status = if (gyroMaxSpeed >= gyroTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                }
                            )
                        }

                        SensorTestType.LIGHT -> {
                            val progress = (lightMaxDelta / lightTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = lightText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Meta: Δ %.0f lx (máx: %.1f)",
                                    lightTarget,
                                    lightMaxDelta
                                ),
                                status = if (lightMaxDelta >= lightTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                }
                            )
                        }

                        SensorTestType.PROXIMITY -> {
                            val progress = (proxMaxDelta / proxTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = proxText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Meta: Δ %.1f cm (máx: %.1f)",
                                    proxTarget,
                                    proxMaxDelta
                                ),
                                status = if (proxMaxDelta >= proxTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                }
                            )
                        }
                    }
                }
            }
            return GuidedSensorsSnapshot(items = items)
        }

        trySend(buildSnapshot())

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> if (event.values.size >= 3) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val mag = sqrt(x * x + y * y + z * z)
                        val base = accelBaselineMag ?: mag.also { accelBaselineMag = it }
                        val delta = abs(mag - base)
                        if (delta > accelMaxDelta) accelMaxDelta = delta
                        accelText = String.format(
                            Locale.US,
                            "X: %.2f • Y: %.2f • Z: %.2f m/s²",
                            x, y, z
                        )
                    }

                    Sensor.TYPE_GYROSCOPE -> if (event.values.size >= 3) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val speed = maxOf(abs(x), abs(y), abs(z))
                        if (speed > gyroMaxSpeed) gyroMaxSpeed = speed
                        gyroText = String.format(
                            Locale.US,
                            "X: %.2f • Y: %.2f • Z: %.2f rad/s",
                            x, y, z
                        )
                    }

                    Sensor.TYPE_LIGHT -> if (event.values.isNotEmpty()) {
                        val lux = event.values[0]
                        val base = lightBaseline ?: lux.also { lightBaseline = it }
                        val delta = abs(lux - base)
                        if (delta > lightMaxDelta) lightMaxDelta = delta
                        lightText = String.format(Locale.US, "%.1f lx", lux)
                    }

                    Sensor.TYPE_PROXIMITY -> if (event.values.isNotEmpty()) {
                        val cm = event.values[0]
                        val base = proxBaseline ?: cm.also { proxBaseline = it }
                        val delta = abs(cm - base)
                        if (delta > proxMaxDelta) proxMaxDelta = delta
                        proxText = String.format(Locale.US, "%.1f cm", cm)
                    }
                }
                trySend(buildSnapshot())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val resetJob = launch {
            resetEvents.collect {
                accelBaselineMag = null
                accelMaxDelta = 0f
                accelText = if (sensorsByType[SensorTestType.ACCELEROMETER] != null) {
                    "Inclina o agita el celular..."
                } else {
                    "No disponible"
                }

                gyroMaxSpeed = 0f
                gyroText = if (sensorsByType[SensorTestType.GYROSCOPE] != null) {
                    "Gira el celular..."
                } else {
                    "No disponible"
                }

                lightBaseline = null
                lightMaxDelta = 0f
                lightText = if (sensorsByType[SensorTestType.LIGHT] != null) {
                    "Cambia la luz sobre el sensor..."
                } else {
                    "No disponible"
                }

                proxBaseline = null
                proxMaxDelta = 0f
                proxText = if (sensorsByType[SensorTestType.PROXIMITY] != null) {
                    "Acerca la mano al sensor..."
                } else {
                    "No disponible"
                }

                trySend(buildSnapshot())
            }
        }

        sensorsByType.values.filterNotNull().forEach { sensor ->
            sensorManager.registerListener(listener, sensor, thresholds.samplingPeriodUs)
        }

        awaitClose {
            resetJob.cancel()
            sensorManager.unregisterListener(listener)
        }
    }.flowOn(dispatchers.io)
}
