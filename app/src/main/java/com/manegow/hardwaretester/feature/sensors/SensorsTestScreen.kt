package com.manegow.hardwaretester.feature.sensors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun SensorsTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: SensorsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeGuidedSensor by remember { mutableStateOf<SensorTestType?>(null) }

    val selectedItem = activeGuidedSensor?.let { type ->
        state.resolvedItems.find { it.type == type }
    }

    if (selectedItem != null) {
        GuidedSensorRunnerScreen(
            item = selectedItem,
            onBackToSensorsList = { activeGuidedSensor = null },
            onRestartSensors = viewModel::startObserving,
            onMarkFailed = { viewModel.markSensorFailed(selectedItem.type) },
            onClearOverride = { viewModel.clearSensorOverride(selectedItem.type) }
        )
        return
    }

    SensorsTestContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRestartObserving = viewModel::startObserving,
        onStartGuidedSensor = { type -> activeGuidedSensor = type },
        onMarkModulePassed = { viewModel.markModuleResult(TestStatus.PASSED) },
        onMarkModuleFailed = { viewModel.markModuleResult(TestStatus.FAILED) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorsTestContent(
    state: SensorsUiState,
    onNavigateBack: () -> Unit,
    onRestartObserving: () -> Unit,
    onStartGuidedSensor: (SensorTestType) -> Unit,
    onMarkModulePassed: () -> Unit,
    onMarkModuleFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Pruebas de Sensores") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRestartObserving) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar pruebas de sensores"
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
            when {
                state.isLoading -> {
                    CircularProgressIndicator()
                }
                state.errorMessage != null -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = state.errorMessage,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    val items = state.resolvedItems
                    val allPassed = state.availableCount > 0 && state.passedCount == state.availableCount

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Aprobados: ${state.passedCount}/${state.availableCount} • Fallas: ${state.failedCount}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (allPassed) {
                                            "Todos los sensores disponibles superaron su umbral automático."
                                        } else {
                                            "Toca Probar en cada sensor para abrir su guía paso a paso."
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }

                        items(items, key = { it.type.name }) { item ->
                            SensorSelectorCard(
                                item = item,
                                onStartGuided = { onStartGuidedSensor(item.type) }
                            )
                        }

                        item {
                            Text(
                                text = "Registro general del módulo: ${state.lastRecordedStatus.name}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkModuleFailed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar falla")
                }
                Button(
                    onClick = onMarkModulePassed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar aprobado")
                }
            }
        }
    }
}

@Composable
private fun SensorSelectorCard(
    item: GuidedSensorItem,
    onStartGuided: () -> Unit
) {
    val statusLabel = when (item.status) {
        IndividualSensorStatus.PASSED -> "Aprobado"
        IndividualSensorStatus.FAILED -> "Con falla"
        IndividualSensorStatus.PENDING -> "Pendiente"
        IndividualSensorStatus.UNAVAILABLE -> "No disponible"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.type.title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = onStartGuided,
                enabled = item.isAvailable,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp)
                )
                Text("Probar")
            }
        }
    }
}

@Preview(showBackground = true, name = "Sensores - Selector limpio")
@Composable
private fun SensorsTestPreview() {
    HardwareTesterTheme {
        SensorsTestContent(
            state = SensorsUiState(
                isLoading = false,
                snapshot = GuidedSensorsSnapshot(
                    items = listOf(
                        GuidedSensorItem(
                            type = SensorTestType.ACCELEROMETER,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 1f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PASSED
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.GYROSCOPE,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PENDING
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.LIGHT,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PENDING
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.PROXIMITY,
                            isAvailable = false,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.UNAVAILABLE
                        )
                    )
                ),
                lastRecordedStatus = TestStatus.UNTESTED
            ),
            onNavigateBack = {},
            onRestartObserving = {},
            onStartGuidedSensor = {},
            onMarkModulePassed = {},
            onMarkModuleFailed = {}
        )
    }
}
