package com.manegow.hardwaretester.feature.connectivity

import com.manegow.hardwaretester.core.model.TestStatus

enum class ConnectivitySubTestType(
    val title: String,
    val instruction: String
) {
    WIFI(
        title = "Wi-Fi",
        instruction = "Verifica si el adaptador Wi-Fi está disponible y si hay Wi-Fi activo o conectado."
    ),
    BLUETOOTH(
        title = "Bluetooth",
        instruction = "Comprueba si el hardware Bluetooth existe y si el adaptador está encendido."
    ),
    CELLULAR(
        title = "Datos móviles",
        instruction = "Revisa si el dispositivo cuenta con telefonía/datos móviles y si hay conexión celular activa."
    ),
    GPS(
        title = "GPS y Ubicación",
        instruction = "Comprueba si el proveedor GPS o la ubicación del sistema están habilitados."
    )
}

enum class ConnectivitySubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

data class ConnectivitySubTestItem(
    val type: ConnectivitySubTestType,
    val status: ConnectivitySubTestStatus,
    val detailText: String
)


