package com.base50.admintaxi.sensors

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

actual class TaxiSensorManager actual constructor() {
    private val _telemetry = MutableStateFlow(TaxiTelemetry())
    actual val telemetry: StateFlow<TaxiTelemetry> = _telemetry.asStateFlow()

    actual fun startMonitoring() = Unit
    actual fun stopMonitoring() = Unit
    actual fun setTargetPickupLocation(lat: Double?, lon: Double?) = Unit
    actual fun resetCrashAlert() = _telemetry.update { it.copy(crashAlertTriggered = false) }
}