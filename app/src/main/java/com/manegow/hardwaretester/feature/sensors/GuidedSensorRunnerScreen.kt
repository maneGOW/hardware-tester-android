package com.manegow.hardwaretester.feature.sensors

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedSensorRunnerScreen(
    item: GuidedSensorItem,
    onBackToSensorsList: () -> Unit,
    onRestartSensors: () -> Unit,
    onMarkFailed: () -> Unit,
    onClearOverride: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPassed = item.status == IndividualSensorStatus.PASSED
    val isFailed = item.status == IndividualSensorStatus.FAILED
    val isUnavailable = item.status == IndividualSensorStatus.UNAVAILABLE

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Vamos a probar ${item.type.title.lowercase()}") },
                navigationIcon = {
                    IconButton(onClick = onBackToSensorsList) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar a pruebas de sensores"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRestartSensors) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar lectura"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SensorTutorialIllustration(
                    type = item.type,
                    isPassed = isPassed,
                    modifier = Modifier.size(160.dp)
                )

                Text(
                    text = when {
                        isPassed -> "¡${item.type.title} aprobado!"
                        isFailed -> "${item.type.title} marcado con falla"
                        isUnavailable -> "${item.type.title} no disponible"
                        else -> "Vamos a probar ${item.type.title.lowercase()}"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = item.type.instruction,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (item.latestReadingText.isNotBlank()) {
                            "Lectura actual: ${item.latestReadingText}"
                        } else {
                            "Esperando señal del sensor..."
                        },
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (!isUnavailable) {
                        LinearProgressIndicator(
                            progress = { if (isPassed) 1f else item.progressFraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (item.thresholdDescription.isNotBlank()) {
                            Text(
                                text = item.thresholdDescription,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    when {
                        isPassed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Umbral alcanzado automáticamente. Ya puedes regresar.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        isFailed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Marcado manualmente con falla (sin resultado o lectura no esperada).",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBackToSensorsList,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Regresar a pruebas de sensores")
                }

                if (!isUnavailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestartSensors,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reintentar")
                        }

                        if (isFailed) {
                            OutlinedButton(
                                onClick = onClearOverride,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Usar auto")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onMarkFailed,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Marcar falla")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorTutorialIllustration(
    type: SensorTestType,
    isPassed: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = if (isPassed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val accentColor = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        when (type) {
            SensorTestType.LIGHT -> {
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.15f),
                    topLeft = Offset(w * 0.28f, h * 0.14f),
                    size = Size(w * 0.44f, h * 0.72f),
                    cornerRadius = CornerRadius(24f, 24f)
                )
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(w * 0.28f, h * 0.14f),
                    size = Size(w * 0.44f, h * 0.72f),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 6f)
                )
                drawCircle(
                    color = accentColor,
                    radius = 12f,
                    center = Offset(w * 0.5f, h * 0.22f)
                )
                drawCircle(
                    color = accentColor,
                    radius = 22f,
                    center = Offset(w * 0.8f, h * 0.22f)
                )
                drawLine(
                    color = accentColor,
                    start = Offset(w * 0.72f, h * 0.28f),
                    end = Offset(w * 0.56f, h * 0.23f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            SensorTestType.PROXIMITY -> {
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(w * 0.18f, h * 0.16f),
                    size = Size(w * 0.36f, h * 0.68f),
                    cornerRadius = CornerRadius(22f, 22f),
                    style = Stroke(width = 6f)
                )
                drawCircle(
                    color = accentColor,
                    radius = 10f,
                    center = Offset(w * 0.36f, h * 0.24f)
                )
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.62f, h * 0.20f),
                    size = Size(w * 0.22f, h * 0.16f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                drawLine(
                    color = primaryColor,
                    start = Offset(w * 0.60f, h * 0.28f),
                    end = Offset(w * 0.45f, h * 0.25f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            SensorTestType.GYROSCOPE -> {
                rotate(degrees = if (isPassed) 0f else -18f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.18f),
                        topLeft = Offset(w * 0.32f, h * 0.22f),
                        size = Size(w * 0.36f, h * 0.56f),
                        cornerRadius = CornerRadius(20f, 20f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.32f, h * 0.22f),
                        size = Size(w * 0.36f, h * 0.56f),
                        cornerRadius = CornerRadius(20f, 20f),
                        style = Stroke(width = 6f)
                    )
                }
                drawArc(
                    color = accentColor,
                    startAngle = 20f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.14f, h * 0.14f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }

            SensorTestType.ACCELEROMETER -> {
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(w * 0.32f, h * 0.20f),
                    size = Size(w * 0.36f, h * 0.60f),
                    cornerRadius = CornerRadius(20f, 20f),
                    style = Stroke(width = 6f)
                )
                val leftWave = Path().apply {
                    moveTo(w * 0.20f, h * 0.32f)
                    lineTo(w * 0.12f, h * 0.42f)
                    lineTo(w * 0.20f, h * 0.52f)
                    lineTo(w * 0.12f, h * 0.62f)
                }
                val rightWave = Path().apply {
                    moveTo(w * 0.80f, h * 0.32f)
                    lineTo(w * 0.88f, h * 0.42f)
                    lineTo(w * 0.80f, h * 0.52f)
                    lineTo(w * 0.88f, h * 0.62f)
                }
                drawPath(leftWave, color = accentColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
                drawPath(rightWave, color = accentColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
            }
        }
    }
}

@Preview(showBackground = true, name = "Pasarela - Luz ambiental")
@Composable
private fun GuidedSensorRunnerLightPreview() {
    HardwareTesterTheme {
        GuidedSensorRunnerScreen(
            item = GuidedSensorItem(
                type = SensorTestType.LIGHT,
                isAvailable = true,
                latestReadingText = "12.0 lx",
                progressFraction = 0.6f,
                thresholdDescription = "Meta: Δ 20 lx (máx: 12.0)",
                status = IndividualSensorStatus.PENDING
            ),
            onBackToSensorsList = {},
            onRestartSensors = {},
            onMarkFailed = {},
            onClearOverride = {}
        )
    }
}
