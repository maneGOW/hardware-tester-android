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
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface ConnectivityHardwareController {
    fun checkWifi(): SubTestCheckResult
    fun checkBluetooth(): SubTestCheckResult
    fun checkCellular(): SubTestCheckResult
    fun checkGps(): SubTestCheckResult
    fun runAllChecks(): ConnectivityScanReport = ConnectivityScanReport(
        wifi = checkWifi(),
        bluetooth = checkBluetooth(),
        cellular = checkCellular(),
        gps = checkGps()
    )
}

class AndroidConnectivityHardwareController @Inject constructor(
    @ApplicationContext private val context: Context
) : ConnectivityHardwareController {

    override fun checkWifi(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = "Hardware Wi-Fi no reportado"
            )
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val isWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = wifiManager?.isWifiEnabled == true

        return when {
            isWifiConnected -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Wi-Fi activo y conectado"
            )
            isWifiEnabled -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Wi-Fi encendido (sin red asociada)"
            )
            else -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = "Wi-Fi desactivado — enciéndelo y vuelve a probar",
                message = "Wi-Fi está apagado; actívalo para comprobar su enlace."
            )
        }
    }

    override fun checkBluetooth(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = "Hardware Bluetooth no reportado"
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return SubTestCheckResult(
                    status = ConnectivitySubTestStatus.PENDING,
                    detail = "Permiso BLUETOOTH_CONNECT pendiente",
                    message = "Concede el permiso de Bluetooth para consultar el adaptador."
                )
            }
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return SubTestCheckResult(
            status = ConnectivitySubTestStatus.FAILED,
            detail = "Adaptador Bluetooth no disponible"
        )

        val enabled = runCatching { adapter.isEnabled }.getOrDefault(false)
        return if (enabled) {
            val adapterName = runCatching { adapter.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "Adaptador listo"
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Bluetooth activo ($adapterName)"
            )
        } else {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = "Bluetooth desactivado — enciéndelo y vuelve a probar",
                message = "Bluetooth está apagado; actívalo para comprobar su estado."
            )
        }
    }

    override fun checkCellular(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = "Sin radio celular (FEATURE_TELEPHONY)"
            )
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val hasCellularTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        return if (hasCellularTransport) {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Datos móviles activos"
            )
        } else {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = "Sin conexión celular activa (revisa SIM o datos)",
                message = "No hay enlace celular activo; verifica SIM, señal o datos móviles."
            )
        }
    }

    override fun checkGps(): SubTestCheckResult {
        val hasGpsFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = "Servicio de ubicación no disponible"
            )
        }

        val gpsProviderEnabled = runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        }.getOrDefault(false)
        val locationEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { lm.isLocationEnabled }.getOrDefault(false)
        } else {
            gpsProviderEnabled || runCatching {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }

        return when {
            gpsProviderEnabled -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "GPS habilitado y proveedor activo"
            )
            locationEnabled && hasGpsFeature -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Ubicación activa (GPS disponible)"
            )
            locationEnabled -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = "Ubicación activa (sin receptor GPS dedicado)"
            )
            else -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = "Ubicación/GPS desactivada — actívala y vuelve a probar",
                message = "La ubicación del sistema está desactivada."
            )
        }
    }
}

