package com.base50.admintaxi.sensors

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@JsFun("""(onSuccess) => {
    if (navigator.geolocation) {
        return navigator.geolocation.watchPosition(
            (pos) => onSuccess(pos.coords.latitude, pos.coords.longitude, pos.coords.speed || 0, pos.coords.heading || 0),
            (err) => {},
            { enableHighAccuracy: true }
        );
    }
    return -1;
}""")
private external fun startBrowserGeo(onSuccess: (Double, Double, Double, Double) -> Unit): Int

@JsFun("(watchId) => { if (navigator.geolocation && watchId >= 0) navigator.geolocation.clearWatch(watchId); }")
private external fun stopBrowserGeo(watchId: Int)

@JsFun("() => window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches")
private external fun isBrowserDarkMode(): Boolean

actual class TaxiSensorManager actual constructor() {
    private val _telemetry = MutableStateFlow(TaxiTelemetry())
    actual val telemetry: StateFlow<TaxiTelemetry> = _telemetry.asStateFlow()

    private var watchId: Int = -1
    private var targetLat: Double? = null
    private var targetLon: Double? = null

    actual fun startMonitoring() {
        _telemetry.update { it.copy(suggestDarkTheme = isBrowserDarkMode()) }
        watchId = startBrowserGeo { lat, lon, speedMs, heading ->
            val near = if (targetLat != null && targetLon != null) {
                calculateDistanceMeters(lat, lon, targetLat!!, targetLon!!) <= 35.0
            } else false

            _telemetry.update {
                it.copy(
                    latitude = lat,
                    longitude = lon,
                    speedKmh = (speedMs * 3.6).toFloat(),
                    headingDegrees = heading.toFloat(),
                    nearPickupPoint = near
                )
            }
        }
    }

    actual fun stopMonitoring() {
        stopBrowserGeo(watchId)
        watchId = -1
    }

    actual fun setTargetPickupLocation(lat: Double?, lon: Double?) {
        targetLat = lat
        targetLon = lon
    }

    actual fun resetCrashAlert() {
        _telemetry.update { it.copy(crashAlertTriggered = false) }
    }
}