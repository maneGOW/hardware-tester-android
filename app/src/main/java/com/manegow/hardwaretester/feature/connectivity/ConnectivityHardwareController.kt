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
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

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

    suspend fun runAllChecksWithTimeout(timeoutMs: Long = 4_000L): Result<ConnectivityScanReport>
}

class AndroidConnectivityHardwareController @Inject constructor(
    @ApplicationContext private val context: Context
) : ConnectivityHardwareController {

    override fun checkWifi(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_wifi_no_hardware)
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
                detail = context.getString(R.string.connectivity_wifi_connected)
            )
            isWifiEnabled -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = context.getString(R.string.connectivity_wifi_enabled_no_net)
            )
            else -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = context.getString(R.string.connectivity_wifi_disabled_detail),
                message = context.getString(R.string.connectivity_wifi_disabled_msg)
            )
        }
    }

    override fun checkBluetooth(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_bt_no_hardware)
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
                    detail = context.getString(R.string.connectivity_bt_permission_detail),
                    message = context.getString(R.string.connectivity_bt_permission_msg)
                )
            }
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return SubTestCheckResult(
            status = ConnectivitySubTestStatus.FAILED,
            detail = context.getString(R.string.connectivity_bt_unavailable)
        )

        val enabled = try {
            adapter.isEnabled
        } catch (e: SecurityException) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_bt_permission_detail),
                message = e.message ?: context.getString(R.string.connectivity_bt_permission_msg)
            )
        } catch (_: Exception) {
            false
        }

        return if (enabled) {
            val adapterName = runCatching { adapter.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.connectivity_bt_adapter_ready)
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = context.getString(R.string.connectivity_bt_active, adapterName)
            )
        } else {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = context.getString(R.string.connectivity_bt_disabled_detail),
                message = context.getString(R.string.connectivity_bt_disabled_msg)
            )
        }
    }

    override fun checkCellular(): SubTestCheckResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_cell_no_hardware)
            )
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val hasCellularTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        return if (hasCellularTransport) {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = context.getString(R.string.connectivity_cell_active)
            )
        } else {
            SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = context.getString(R.string.connectivity_cell_inactive_detail),
                message = context.getString(R.string.connectivity_cell_inactive_msg)
            )
        }
    }

    override fun checkGps(): SubTestCheckResult {
        val hasGpsFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_gps_service_unavailable)
            )
        }

        val gpsProviderEnabled = try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (e: SecurityException) {
            return SubTestCheckResult(
                status = ConnectivitySubTestStatus.FAILED,
                detail = context.getString(R.string.connectivity_gps_service_unavailable),
                message = e.message
            )
        } catch (_: Exception) {
            false
        }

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
                detail = context.getString(R.string.connectivity_gps_provider_active)
            )
            locationEnabled && hasGpsFeature -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = context.getString(R.string.connectivity_gps_location_available)
            )
            locationEnabled -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PASSED,
                detail = context.getString(R.string.connectivity_gps_location_no_hw)
            )
            else -> SubTestCheckResult(
                status = ConnectivitySubTestStatus.PENDING,
                detail = context.getString(R.string.connectivity_gps_disabled_detail),
                message = context.getString(R.string.connectivity_gps_disabled_msg)
            )
        }
    }

    override suspend fun runAllChecksWithTimeout(timeoutMs: Long): Result<ConnectivityScanReport> {
        return try {
            val report = withTimeoutOrNull(timeoutMs.milliseconds) {
                withContext(Dispatchers.IO) {
                    runAllChecks()
                }
            }
            if (report != null) {
                Result.success(report)
            } else {
                Result.failure(
                    java.util.concurrent.TimeoutException(
                        "${DiagnosticFailureCode.TIMEOUT.name}: connectivity scan exceeded ${timeoutMs}ms"
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
