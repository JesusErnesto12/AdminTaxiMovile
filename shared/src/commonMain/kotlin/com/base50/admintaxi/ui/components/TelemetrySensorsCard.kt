package com.base50.admintaxi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.base50.admintaxi.sensors.TaxiSensorManager
import kotlin.math.roundToInt

@Composable
fun TelemetrySensorsCard(
    onEmergencyImpactDetected: (lat: Double, lon: Double) -> Unit,
    onLocationUpdated: (lat: Double, lon: Double) -> Unit
) {
    val sensorManager = remember { TaxiSensorManager() }
    val data by sensorManager.telemetry.collectAsState()

    DisposableEffect(Unit) {
        sensorManager.startMonitoring()
        onDispose { sensorManager.stopMonitoring() }
    }

    // Dispara alerta automática al backend si el acelerómetro detecta impacto (> 3.2G)
    LaunchedEffect(data.crashAlertTriggered) {
        if (data.crashAlertTriggered) {
            onEmergencyImpactDetected(data.latitude, data.longitude)
        }
    }

    // Envía coordenadas GPS al backend
    LaunchedEffect(data.latitude, data.longitude) {
        onLocationUpdated(data.latitude, data.longitude)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
        border = BorderStroke(1.dp, if (data.crashAlertTriggered) Color.Red else Color(0xFFFFC107).copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "TELEMETRÍA Y SENSORES DE UNIDAD",
                color = Color(0xFFFFC107),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )

            // 1. GPS y Velocidad
            Text(
                text = "GPS: ${((data.latitude * 10000).roundToInt() / 10000.0)}, ${((data.longitude * 10000).roundToInt() / 10000.0)} · ${data.speedKmh.roundToInt()} km/h",
                color = Color.White,
                fontSize = 13.sp
            )

            // 5. Brújula y 3. Luz Ambiental
            Text(
                text = "Rumbo: ${data.headingDegrees.roundToInt()}° · Luz: ${data.ambientLux.roundToInt()} lx (${if (data.suggestDarkTheme) "Modo Noche" else "Modo Día"})",
                color = Color(0xFFB0B7C3),
                fontSize = 12.sp
            )

            // 4. Proximidad
            if (data.isPhoneNearEar) {
                Text("Llamada de radio activa (pantalla bloqueada por proximidad)", color = Color(0xFF4FC3F7), fontSize = 12.sp)
            }

            // 2. Alerta de Impacto (Acelerómetro)
            if (data.crashAlertTriggered) {
                Button(
                    onClick = { sensorManager.resetCrashAlert() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ALERTA DE IMPACTO (${((data.gForce * 10).roundToInt() / 10.0)}G) - CANCELAR", color = Color.White)
                }
            }
        }
    }
}