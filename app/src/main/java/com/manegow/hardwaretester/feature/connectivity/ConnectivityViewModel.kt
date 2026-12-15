package com.manegow.hardwaretester.feature.connectivity

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ConnectivityViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConnectivityUiState())
    val uiState: StateFlow<ConnectivityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.CONNECTIVITY]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun runAllChecks() {
        _uiState.update { it.copy(isScanning = true, statusMessage = null) }
        checkWifi()
        checkBluetooth()
        checkCellular()
        checkGps()
        _uiState.update { it.copy(isScanning = false) }
    }

    fun checkSubTest(type: ConnectivitySubTestType) {
        _uiState.update { it.copy(statusMessage = null) }
        when (type) {
            ConnectivitySubTestType.WIFI -> checkWifi()
            ConnectivitySubTestType.BLUETOOTH -> checkBluetooth()
            ConnectivitySubTestType.CELLULAR -> checkCellular()
            ConnectivitySubTestType.GPS -> checkGps()
        }
    }

    fun overrideSubTestStatus(type: ConnectivitySubTestType, status: ConnectivitySubTestStatus) {
        val label = if (status == ConnectivitySubTestStatus.PASSED) {
            "Marcado manualmente: OK"
        } else {
            "Marcado manualmente: Falla"
        }
        _uiState.update { state ->
            when (type) {
                ConnectivitySubTestType.WIFI -> state.copy(wifiStatus = status, wifiDetail = label)
                ConnectivitySubTestType.BLUETOOTH -> state.copy(bluetoothStatus = status, bluetoothDetail = label)
                ConnectivitySubTestType.CELLULAR -> state.copy(cellularStatus = status, cellularDetail = label)
                ConnectivitySubTestType.GPS -> state.copy(gpsStatus = status, gpsDetail = label)
            }
        }
    }

    fun resetAllTests() {
        _uiState.update {
            it.copy(
                wifiStatus = ConnectivitySubTestStatus.PENDING,
                wifiDetail = "Sin comprobar",
                bluetoothStatus = ConnectivitySubTestStatus.PENDING,
                bluetoothDetail = "Sin comprobar",
                cellularStatus = ConnectivitySubTestStatus.PENDING,
                cellularDetail = "Sin comprobar",
                gpsStatus = ConnectivitySubTestStatus.PENDING,
                gpsDetail = "Sin comprobar",
                isScanning = false,
                statusMessage = null
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current = _uiState.value
        val total = ConnectivitySubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED -> "Conectividad aprobada (${current.passedCount}/$total subpruebas)"
            TestStatus.FAILED -> "Falla detectada en conectividad"
            TestStatus.UNTESTED -> "Prueba de conectividad pendiente"
        }
        val details = mapOf(
            "wifi" to current.wifiStatus.name,
            "bluetooth" to current.bluetoothStatus.name,
            "datos_moviles" to current.cellularStatus.name,
            "gps" to current.gpsStatus.name
        )

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.CONNECTIVITY,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
        }
    }

    private fun checkWifi() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
            _uiState.update {
                it.copy(
                    wifiStatus = ConnectivitySubTestStatus.FAILED,
                    wifiDetail = "Hardware Wi-Fi no reportado"
                )
            }
            return
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val isWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = wifiManager?.isWifiEnabled == true

        val (status, detail) = when {
            isWifiConnected -> ConnectivitySubTestStatus.PASSED to "Wi-Fi activo y conectado"
            isWifiEnabled -> ConnectivitySubTestStatus.PASSED to "Wi-Fi encendido (sin red asociada)"
            else -> ConnectivitySubTestStatus.FAILED to "Wi-Fi desactivado o sin enlace"
        }

        _uiState.update { it.copy(wifiStatus = status, wifiDetail = detail) }
    }

    private fun checkBluetooth() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)) {
            _uiState.update {
                it.copy(
                    bluetoothStatus = ConnectivitySubTestStatus.FAILED,
                    bluetoothDetail = "Hardware Bluetooth no reportado"
                )
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                _uiState.update {
                    it.copy(
                        bluetoothStatus = ConnectivitySubTestStatus.PENDING,
                        bluetoothDetail = "Permiso BLUETOOTH_CONNECT pendiente"
                    )
                }
                return
            }
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        val enabled = adapter?.isEnabled == true

        val (status, detail) = if (adapter != null && enabled) {
            ConnectivitySubTestStatus.PASSED to "Bluetooth activo (${adapter.name ?: "Adaptador listo"})"
        } else if (adapter != null) {
            ConnectivitySubTestStatus.FAILED to "Bluetooth desactivado"
        } else {
            ConnectivitySubTestStatus.FAILED to "Adaptador Bluetooth no disponible"
        }

        _uiState.update { it.copy(bluetoothStatus = status, bluetoothDetail = detail) }
    }

    private fun checkCellular() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            _uiState.update {
                it.copy(
                    cellularStatus = ConnectivitySubTestStatus.FAILED,
                    cellularDetail = "Sin radio celular (FEATURE_TELEPHONY)"
                )
            }
            return
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val hasCellularTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val (status, detail) = if (hasCellularTransport) {
            ConnectivitySubTestStatus.PASSED to "Datos móviles activos"
        } else {
            ConnectivitySubTestStatus.FAILED to "Sin conexión celular activa (revisa SIM/datos)"
        }

        _uiState.update { it.copy(cellularStatus = status, cellularDetail = detail) }
    }

    private fun checkGps() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsProviderEnabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        val locationEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm?.isLocationEnabled == true
        } else {
            gpsProviderEnabled || lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        }

        val (status, detail) = when {
            gpsProviderEnabled -> ConnectivitySubTestStatus.PASSED to "GPS habilitado y proveedor activo"
            locationEnabled -> ConnectivitySubTestStatus.PASSED to "Ubicación activa"
            else -> ConnectivitySubTestStatus.FAILED to "GPS / Ubicación desactivada"
        }

        _uiState.update { it.copy(gpsStatus = status, gpsDetail = detail) }
    }
}
