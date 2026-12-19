package com.manegow.hardwaretester.feature.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface SensorsReader {
    fun observeGuidedSensors(): Flow<GuidedSensorsSnapshot>
    fun resetMeasurements(type: SensorTestType? = null)
}

class AndroidSensorsReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val thresholds: SensorThresholdsConfig = SensorThresholdsConfig()
) : SensorsReader {

    private val resetEvents = MutableSharedFlow<SensorTestType?>(extraBufferCapacity = 1)

    override fun resetMeasurements(type: SensorTestType?) {
        resetEvents.tryEmit(type)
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
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.UNAVAILABLE,
                            lastEventTimestampMs = null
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

        val accelTarget = thresholds.accelDeltaThreshold.coerceAtLeast(0.1f)
        val gyroTarget = thresholds.gyroSpeedThreshold.coerceAtLeast(0.1f)
        val lightTarget = thresholds.lightDeltaThreshold.coerceAtLeast(0.1f)
        val proxTarget = thresholds.proxDeltaThreshold.coerceAtLeast(0.1f)

        var accelBaselineMag: Float? = null
        var accelMaxDelta = 0f
        var accelReadingText = ""
        var accelLastEventMs: Long? = null

        var gyroMaxSpeed = 0f
        var gyroReadingText = ""
        var gyroLastEventMs: Long? = null

        var lightBaseline: Float? = null
        var lightMaxDelta = 0f
        var lightReadingText = ""
        var lightLastEventMs: Long? = null

        var proxBaseline: Float? = null
        var proxMaxDelta = 0f
        var proxReadingText = ""
        var proxLastEventMs: Long? = null

        fun buildSnapshot(): GuidedSensorsSnapshot {
            val items = SensorTestType.entries.map { type ->
                val sensor = sensorsByType[type]
                if (sensor == null) {
                    GuidedSensorItem(
                        type = type,
                        isAvailable = false,
                        latestReadingText = "",
                        progressFraction = 0f,
                        thresholdDescription = "",
                        status = IndividualSensorStatus.UNAVAILABLE,
                        lastEventTimestampMs = null
                    )
                } else {
                    when (type) {
                        SensorTestType.ACCELEROMETER -> {
                            val progress = (accelMaxDelta / accelTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = accelReadingText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Δ %.1f m/s² (máx: %.2f)",
                                    accelTarget,
                                    accelMaxDelta
                                ),
                                status = if (accelMaxDelta >= accelTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                },
                                lastEventTimestampMs = accelLastEventMs
                            )
                        }

                        SensorTestType.GYROSCOPE -> {
                            val progress = (gyroMaxSpeed / gyroTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = gyroReadingText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "%.1f rad/s (máx: %.2f)",
                                    gyroTarget,
                                    gyroMaxSpeed
                                ),
                                status = if (gyroMaxSpeed >= gyroTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                },
                                lastEventTimestampMs = gyroLastEventMs
                            )
                        }

                        SensorTestType.LIGHT -> {
                            val progress = (lightMaxDelta / lightTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = lightReadingText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Δ %.0f lx (máx: %.1f)",
                                    lightTarget,
                                    lightMaxDelta
                                ),
                                status = if (lightMaxDelta >= lightTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                },
                                lastEventTimestampMs = lightLastEventMs
                            )
                        }

                        SensorTestType.PROXIMITY -> {
                            val progress = (proxMaxDelta / proxTarget).coerceIn(0f, 1f)
                            GuidedSensorItem(
                                type = type,
                                isAvailable = true,
                                latestReadingText = proxReadingText,
                                progressFraction = progress,
                                thresholdDescription = String.format(
                                    Locale.US,
                                    "Δ %.1f cm (máx: %.1f)",
                                    proxTarget,
                                    proxMaxDelta
                                ),
                                status = if (proxMaxDelta >= proxTarget) {
                                    IndividualSensorStatus.PASSED
                                } else {
                                    IndividualSensorStatus.PENDING
                                },
                                lastEventTimestampMs = proxLastEventMs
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
                val nowMs = SystemClock.elapsedRealtime()
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> if (event.values.size >= 3) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
                        accelLastEventMs = nowMs
                        val mag = sqrt(x * x + y * y + z * z)
                        val base = accelBaselineMag ?: mag.also { accelBaselineMag = it }
                        val delta = abs(mag - base)
                        if (delta.isFinite() && delta > accelMaxDelta) accelMaxDelta = delta
                        accelReadingText = String.format(
                            Locale.US,
                            "X: %.2f • Y: %.2f • Z: %.2f m/s²",
                            x, y, z
                        )
                    }

                    Sensor.TYPE_GYROSCOPE -> if (event.values.size >= 3) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
                        gyroLastEventMs = nowMs
                        val speed = maxOf(abs(x), abs(y), abs(z))
                        if (speed.isFinite() && speed > gyroMaxSpeed) gyroMaxSpeed = speed
                        gyroReadingText = String.format(
                            Locale.US,
                            "X: %.2f • Y: %.2f • Z: %.2f rad/s",
                            x, y, z
                        )
                    }

                    Sensor.TYPE_LIGHT -> if (event.values.isNotEmpty()) {
                        val lux = event.values[0]
                        if (!lux.isFinite()) return
                        lightLastEventMs = nowMs
                        val base = lightBaseline ?: lux.also { lightBaseline = it }
                        val delta = abs(lux - base)
                        if (delta.isFinite() && delta > lightMaxDelta) lightMaxDelta = delta
                        lightReadingText = String.format(Locale.US, "%.1f lx", lux)
                    }

                    Sensor.TYPE_PROXIMITY -> if (event.values.isNotEmpty()) {
                        val cm = event.values[0]
                        if (!cm.isFinite()) return
                        proxLastEventMs = nowMs
                        val base = proxBaseline ?: cm.also { proxBaseline = it }
                        val delta = abs(cm - base)
                        if (delta.isFinite() && delta > proxMaxDelta) proxMaxDelta = delta
                        proxReadingText = String.format(Locale.US, "%.1f cm", cm)
                    }
                }
                trySend(buildSnapshot())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val resetJob = launch {
            resetEvents.collect { targetType ->
                if (targetType == null || targetType == SensorTestType.ACCELEROMETER) {
                    accelBaselineMag = null
                    accelMaxDelta = 0f
                    accelReadingText = ""
                    accelLastEventMs = null
                }
                if (targetType == null || targetType == SensorTestType.GYROSCOPE) {
                    gyroMaxSpeed = 0f
                    gyroReadingText = ""
                    gyroLastEventMs = null
                }
                if (targetType == null || targetType == SensorTestType.LIGHT) {
                    lightBaseline = null
                    lightMaxDelta = 0f
                    lightReadingText = ""
                    lightLastEventMs = null
                }
                if (targetType == null || targetType == SensorTestType.PROXIMITY) {
                    proxBaseline = null
                    proxMaxDelta = 0f
                    proxReadingText = ""
                    proxLastEventMs = null
                }
                trySend(buildSnapshot())
            }
        }

        var registeredCount = 0
        sensorsByType.values.filterNotNull().forEach { sensor ->
            val registered = runCatching {
                sensorManager.registerListener(listener, sensor, thresholds.samplingPeriodUs)
            }.getOrDefault(false)
            if (registered) registeredCount++
        }

        if (registeredCount == 0 && sensorsByType.values.any { it != null }) {
            close(IllegalStateException("Failed to register any sensor listener"))
            return@callbackFlow
        }

        awaitClose {
            resetJob.cancel()
            runCatching {
                kotlinx.coroutines.runBlocking(NonCancellable) {
                    withContext(NonCancellable) {
                        sensorManager.unregisterListener(listener)
                    }
                }
            }.onFailure {
                sensorManager.unregisterListener(listener)
            }
        }
    }.flowOn(dispatchers.io)
}
