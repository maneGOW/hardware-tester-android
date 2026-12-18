package com.manegow.hardwaretester.feature.battery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import java.util.Locale

@Composable
fun BatteryTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: BatteryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.navigateBackEvent.collect {
            onNavigateBack()
        }
    }

    BatteryTestContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRefresh = viewModel::refreshReading,
        onRestartCycle = viewModel::restartAutoCycle,
        onMarkPassed = { viewModel.markResult(TestStatus.PASSED, navigateAfterSave = true) },
        onMarkFailed = { viewModel.markResult(TestStatus.FAILED, navigateAfterSave = false) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryTestContent(
    state: BatteryUiState,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onRestartCycle: () -> Unit,
    onMarkPassed: () -> Unit,
    onMarkFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recordedLabel = when (state.lastRecordedStatus) {
        TestStatus.UNTESTED -> "Sin registrar"
        TestStatus.PASSED -> "Aprobado"
        TestStatus.FAILED -> "Con falla"
    }

    val testStateBadgeText = when (state.testState) {
        HardwareTestState.IDLE -> "En espera"
        HardwareTestState.RUNNING -> "En curso"
        HardwareTestState.PASSED -> "Aprobado"
        HardwareTestState.FAILED -> "Con falla"
        HardwareTestState.UNSUPPORTED -> "No soportado"
    }

    val errorText = state.errorReason?.toUserMessage()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Column {
                        Text(
                            text = "Batería y Carga",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Prueba: $testStateBadgeText • Sesión: $recordedLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Regresar"
                        )
                    }
                },
                actions = {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isRefreshing
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refrescar lectura ahora"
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
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "auto_guide_card") {
                    AutoGuidedPromptCard(
                        state = state,
                        onRestartCycle = onRestartCycle
                    )
                }

                if (errorText != null) {
                    item(key = "error_banner_card") {
                        val isUnsupported = state.testState == HardwareTestState.UNSUPPORTED ||
                                state.errorReason == BatteryErrorReason.UNSUPPORTED_HARDWARE
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUnsupported) {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isUnsupported) {
                                        "Lectura no soportada"
                                    } else {
                                        "Error de lectura"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isUnsupported) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isUnsupported) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                                OutlinedButton(onClick = onRefresh) {
                                    Text("Reintentar")
                                }
                            }
                        }
                    }
                }

                item(key = "telemetry_card") {
                    when {
                        state.isInitialLoading && state.reading == null -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    Text(
                                        text = "Leyendo sensores de batería en tiempo real...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }

                        state.reading != null -> {
                            BatteryTelemetryCard(
                                state = state,
                                reading = state.reading
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Con falla")
                }
                Button(
                    onClick = onMarkPassed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Funcionó")
                }
            }
        }
    }
}

private fun BatteryErrorReason.toUserMessage(): String = when (this) {
    BatteryErrorReason.READ_FAILED -> "No se pudo leer el estado de la batería."
    BatteryErrorReason.OBSERVATION_INTERRUPTED -> "Se interrumpió la lectura continua de la batería."
    BatteryErrorReason.UNSUPPORTED_HARDWARE -> "Este dispositivo no expone lectura completa de batería."
}

@Composable
private fun AutoGuidedPromptCard(
    state: BatteryUiState,
    onRestartCycle: () -> Unit
) {
    val (title, instruction, containerColor, contentColor) = when (state.autoPhase) {
        BatteryAutoPhase.WAITING_UNPLUG -> QuadPromptStyle(
            title = "Desconecta el cable USB",
            instruction = "El equipo está conectado. Desconéctalo para verificar que detecte la desconexión y actualice el estado automáticamente.",
            container = MaterialTheme.colorScheme.secondaryContainer,
            content = MaterialTheme.colorScheme.onSecondaryContainer
        )
        BatteryAutoPhase.WAITING_PLUG -> QuadPromptStyle(
            title = "Conecta el cable USB",
            instruction = "El equipo está sin carga. Conecta el cargador o cable USB para verificar que detecte la carga y refresque voltaje y temperatura.",
            container = MaterialTheme.colorScheme.secondaryContainer,
            content = MaterialTheme.colorScheme.onSecondaryContainer
        )
        BatteryAutoPhase.COMPLETED -> QuadPromptStyle(
            title = "Ciclo USB detectado automáticamente",
            instruction = "Se registraron cambios de conexión y desconexión, junto con lecturas de voltaje y temperatura en vivo.",
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Usb,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            }

            Text(
                text = instruction,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AutoCheckBadge(
                    label = "Desconectar",
                    done = state.unpluggedDetected,
                    modifier = Modifier.weight(1f)
                )
                AutoCheckBadge(
                    label = "Conectar",
                    done = state.pluggedDetected,
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.unpluggedDetected || state.pluggedDetected) {
                OutlinedButton(
                    onClick = onRestartCycle,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Repetir prueba automática USB")
                }
            }
        }
    }
}

@Composable
private fun AutoCheckBadge(
    label: String,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (done) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (done) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (done) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun BatteryTelemetryCard(
    state: BatteryUiState,
    reading: BatteryReading
) {
    val clampedLevel = reading.levelPercent.coerceIn(0, 100)
    val chargeBadgeContainer = if (reading.isCharging) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val chargeBadgeContent = if (reading.isCharging) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.BatteryChargingFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "$clampedLevel%",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.isRefreshing) {
                                "Actualizando lectura..."
                            } else {
                                "Lectura automática en vivo"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = chargeBadgeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = chargeBadgeContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = reading.statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = chargeBadgeContent
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { clampedLevel / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            val voltageRangeText = if (state.minVoltageVolts != null && state.maxVoltageVolts != null) {
                String.format(
                    Locale.US,
                    "Rango: %.2f V – %.2f V",
                    state.minVoltageVolts,
                    state.maxVoltageVolts
                )
            } else {
                null
            }

            val tempRangeText = state.maxTemperatureCelsius?.let {
                String.format(Locale.US, "Máx: %.1f °C", it)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    icon = Icons.Outlined.Bolt,
                    label = "Voltaje",
                    value = String.format(Locale.US, "%.2f V", reading.voltageVolts),
                    subtitle = voltageRangeText,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Outlined.Thermostat,
                    label = "Temperatura",
                    value = String.format(Locale.US, "%.1f °C", reading.temperatureCelsius),
                    subtitle = tempRangeText,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Salud: ${reading.healthLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class QuadPromptStyle(
    val title: String,
    val instruction: String,
    val container: Color,
    val content: Color
)

@Preview(showBackground = true, name = "Batería - Guía automática")
@Composable
private fun BatteryTestPreview() {
    HardwareTesterTheme {
        BatteryTestContent(
            state = BatteryUiState(
                isInitialLoading = false,
                isRefreshing = false,
                testState = HardwareTestState.RUNNING,
                reading = BatteryReading(
                    levelPercent = 84,
                    voltageVolts = 4.12f,
                    temperatureCelsius = 32.5f,
                    isCharging = true,
                    statusLabel = "Cargando",
                    healthLabel = "Buena"
                ),
                autoPhase = BatteryAutoPhase.WAITING_UNPLUG,
                pluggedDetected = true,
                minVoltageVolts = 3.88f,
                maxVoltageVolts = 4.12f,
                maxTemperatureCelsius = 32.5f,
                lastRecordedStatus = TestStatus.PASSED
            ),
            onNavigateBack = {},
            onRefresh = {},
            onRestartCycle = {},
            onMarkPassed = {},
            onMarkFailed = {}
        )
    }
}
