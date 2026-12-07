package com.base50.admintaxi.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Looper
import android.os.PowerManager
import com.google.android.gms.location.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.sqrt

object AndroidSensorContextHolder {
    lateinit var appContext: Context
}

actual class TaxiSensorManager actual constructor() : SensorEventListener {

    private val context: Context get() = AndroidSensorContextHolder.appContext
    private val sensorManager by lazy { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    private val powerManager by lazy { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    private val fusedLocationClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    private val _telemetry = MutableStateFlow(TaxiTelemetry())
    actual val telemetry: StateFlow<TaxiTelemetry> = _telemetry.asStateFlow()

    private var targetLat: Double? = null
    private var targetLon: Double? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val speedKmh = loc.speed * 3.6f
            val isNear = if (targetLat != null && targetLon != null) {
                calculateDistanceMeters(loc.latitude, loc.longitude, targetLat!!, targetLon!!) <= 35.0
            } else false

            _telemetry.update {
                it.copy(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    speedKmh = speedKmh,
                    nearPickupPoint = isNear
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    actual fun startMonitoring() {
        // 1. GPS (cada 3 segundos)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(1500L)
            .build()
        runCatching {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
        }

        // 2. Acelerómetro (detección de impacto / sacudida)
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }

        // 3. Sensor de Luz Ambiental
        sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        // 4. Sensor de Proximidad
        sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        // 5. Magnetómetro / Vector de rotación (Brújula)
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    actual fun stopMonitoring() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        sensorManager.unregisterListener(this)
        releaseProximityLock()
    }

    actual fun setTargetPickupLocation(lat: Double?, lon: Double?) {
        targetLat = lat
        targetLon = lon
    }

    actual fun resetCrashAlert() {
        _telemetry.update { it.copy(crashAlertTriggered = false) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                val impact = gForce > 3.2f // Umbral de impacto fuerte o sacudida de emergencia
                _telemetry.update {
                    it.copy(
                        gForce = gForce,
                        crashAlertTriggered = it.crashAlertTriggered || impact
                    )
                }
            }
            Sensor.TYPE_LIGHT -> {
                val lux = event.values[0]
                _telemetry.update {
                    it.copy(
                        ambientLux = lux,
                        suggestDarkTheme = lux < 25f // Oscuro si baja de 25 lux (noche/túnel)
                    )
                }
            }
            Sensor.TYPE_PROXIMITY -> {
                val distanceCm = event.values[0]
                val maxRange = event.sensor.maximumRange
                val nearEar = distanceCm < minOf(maxRange, 5f)
                if (nearEar) acquireProximityLock() else releaseProximityLock()
                _telemetry.update { it.copy(isPhoneNearEar = nearEar) }
            }
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val azimuthRad = orientationAngles[0]
                val degrees = ((Math.toDegrees(azimuthRad.toDouble()) + 360.0) % 360.0).toFloat()
                _telemetry.update { it.copy(headingDegrees = degrees) }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @SuppressLint("WakelockTimeout")
    private fun acquireProximityLock() {
        if (proximityWakeLock == null && powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            proximityWakeLock = powerManager.newWakeLock(
                PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                "AdminTaxi:ProximityLock"
            )
        }
        if (proximityWakeLock?.isHeld == false) proximityWakeLock?.acquire()
    }

    private fun releaseProximityLock() {
        if (proximityWakeLock?.isHeld == true) proximityWakeLock?.release()
    }
}