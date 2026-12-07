package com.base50.admintaxi.sensors

import kotlinx.coroutines.flow.StateFlow
import kotlin.math.*

data class TaxiTelemetry(
    // 1. GPS / Geocercas
    val latitude: Double = 20.0833,   // Tulancingo por defecto
    val longitude: Double = -98.3667,
    val speedKmh: Float = 0f,
    val nearPickupPoint: Boolean = false,

    // 2. Acelerómetro (Impacto / Emergencia)
    val gForce: Float = 1.0f,
    val crashAlertTriggered: Boolean = false,

    // 3. Sensor de Luz Ambiental
    val ambientLux: Float = 150f,
    val suggestDarkTheme: Boolean = true,

    // 4. Sensor de Proximidad
    val isPhoneNearEar: Boolean = false,

    // 5. Magnetómetro / Brújula
    val headingDegrees: Float = 0f
)

expect class TaxiSensorManager() {
    val telemetry: StateFlow<TaxiTelemetry>

    fun startMonitoring()
    fun stopMonitoring()
    fun setTargetPickupLocation(lat: Double?, lon: Double?)
    fun resetCrashAlert()
}

/** Utilidad compartida para calcular distancia en metros (Haversine) */
fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371000.0
    val dLat = (lat2 - lat1) * PI / 180.0
    val dLon = (lon2 - lon1) * PI / 180.0
    val a = sin(dLat / 2).pow(2) +
            cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) * sin(dLon / 2).pow(2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}