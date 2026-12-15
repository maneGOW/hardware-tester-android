package com.manegow.hardwaretester.feature.battery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import java.util.Locale

@Composable
fun BatteryTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: BatteryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BatteryTestContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRefresh = viewModel::refreshReading,
        onMarkPassed = { viewModel.markResult(TestStatus.PASSED) },
        onMarkFailed = { viewModel.markResult(TestStatus.FAILED) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryTestContent(
    state: BatteryUiState,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkPassed: () -> Unit,
    onMarkFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Batería y Carga") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar lectura"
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator()
                    }
                    state.errorMessage != null -> {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.errorMessage,
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                    state.reading != null -> {
                        val r = state.reading
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Nivel: ${r.levelPercent}%",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Text("Voltaje: ${String.format(Locale.US, "%.2f V", r.voltageVolts)}")
                                Text("Temperatura: ${String.format(Locale.US, "%.1f °C", r.temperatureCelsius)}")
                                Text("Estado: ${r.statusLabel}")
                                Text("Salud: ${r.healthLabel}")
                            }
                        }
                    }
                }

                Text(
                    text = "Registro actual: ${state.lastRecordedStatus.name}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Con falla")
                }
                Button(
                    onClick = onMarkPassed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Funcionó")
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Batería - Lectura activa")
@Composable
private fun BatteryTestPreview() {
    HardwareTesterTheme {
        BatteryTestContent(
            state = BatteryUiState(
                isLoading = false,
                reading = BatteryReading(
                    levelPercent = 84,
                    voltageVolts = 4.12f,
                    temperatureCelsius = 32.5f,
                    isCharging = true,
                    statusLabel = "Cargando",
                    healthLabel = "Buena"
                ),
                lastRecordedStatus = TestStatus.PASSED
            ),
            onNavigateBack = {},
            onRefresh = {},
            onMarkPassed = {},
            onMarkFailed = {}
        )
    }
}
