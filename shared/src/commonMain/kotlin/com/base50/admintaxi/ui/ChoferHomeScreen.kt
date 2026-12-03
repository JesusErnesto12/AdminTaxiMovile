package com.base50.admintaxi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.base50.admintaxi.models.NotificacionSistema
import com.base50.admintaxi.models.RolSalidaResponse
import com.base50.admintaxi.models.ServicioActivo
import com.base50.admintaxi.network.TaxiApiService
import com.base50.admintaxi.platform.CoordenadasGps
import com.base50.admintaxi.platform.PlatformServices
import com.base50.admintaxi.storage.AccionPendiente
import com.base50.admintaxi.storage.OfflineQueue
import com.base50.admintaxi.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EstadoBadge(texto: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            text = texto.uppercase(),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ChoferHomeScreen(
    token: String,
    nombreChofer: String,
    api: TaxiApiService,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val deviceServices = remember { PlatformServices() }

    var rolInfo by remember { mutableStateOf<RolSalidaResponse?>(null) }
    var servicio by remember { mutableStateOf<ServicioActivo?>(null) }
    var historial by remember { mutableStateOf<List<ServicioActivo>>(emptyList()) }
    var ubicacionGps by remember { mutableStateOf<CoordenadasGps?>(null) }
    var notificaciones by remember { mutableStateOf<List<NotificacionSistema>>(emptyList()) }

    var avisoBanner by remember { mutableStateOf("") }
    var confirmarCompletar by remember { mutableStateOf(false) }
    var mostrarIncidencia by remember { mutableStateOf(false) }
    var mostrarHistorial by remember { mutableStateOf(false) }

    // Activar GPS y Token Push al abrir el panel
    LaunchedEffect(Unit) {
        deviceServices.iniciarRastreoGps { coords ->
            ubicacionGps = coords
            scope.launch {
                api.enviarUbicacionGps(token, coords.latitud, coords.longitud)
            }
        }
        deviceServices.obtenerTokenPush { fcmToken ->
            scope.launch { api.registrarTokenPush(token, fcmToken) }
        }
    }

    fun sincronizarYRecargar() {
        scope.launch {
            val enviadas = OfflineQueue.sincronizar(token, api)
            if (enviadas > 0) avisoBanner = "Se sincronizaron $enviadas acciones pendientes."

            api.obtenerRol(token)
                .onSuccess {
                    rolInfo = it
                    if (enviadas == 0) avisoBanner = ""
                }
                .onFailure {
                    // Mensaje unificado según observación 5.7 del documento
                    avisoBanner = "Sin conexión. Las acciones se guardarán para enviarse al reconectar."
                }

            val servicioAnteriorId = servicio?.id
            api.obtenerServicioChofer(token).onSuccess { nuevoServicio ->
                // Disparar Notificación Push Local + Banner M-07 si llega o cambia un servicio
                if (nuevoServicio != null && nuevoServicio.id != servicioAnteriorId) {
                    val titulo = "Nuevo servicio asignado"
                    val detalle = "${nuevoServicio.direccion} · ${nuevoServicio.referencia}"
                    deviceServices.mostrarNotificacionLocal(titulo, detalle, "asignado")
                    notificaciones = listOf(
                        NotificacionSistema(
                            id = nuevoServicio.id.toLong(),
                            tipo = "asignado",
                            titulo = titulo,
                            detalle = detalle,
                            hora = nuevoServicio.fecha_hora ?: "Ahora"
                        )
                    ) + notificaciones
                } else if (servicioAnteriorId != null && nuevoServicio == null) {
                    val titulo = "Servicio cancelado o reasignado"
                    val detalle = "La base actualizó tu asignación actual."
                    deviceServices.mostrarNotificacionLocal(titulo, detalle, "cancelado")
                    notificaciones = listOf(
                        NotificacionSistema(
                            id = servicioAnteriorId.toLong(),
                            tipo = "cancelado",
                            titulo = titulo,
                            detalle = detalle,
                            hora = "Ahora"
                        )
                    ) + notificaciones
                }
                servicio = nuevoServicio
            }

            api.obtenerHistorialChofer(token).onSuccess { historial = it }
        }
    }

    // Actualización automática cada 5 s: los cambios hechos en la web o en el celular se ven en ambos lados
    LaunchedEffect(Unit) {
        while (true) {
            sincronizarYRecargar()
            delay(5_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WebFondoPrincipal)
            .verticalScroll(rememberScrollState())
    ) {
        // Cabecera superior idéntica al menú lateral de la Web ("50 ADMIN TAXI")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WebTarjetaFondo)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = WebAmarillo,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("50", fontWeight = FontWeight.Black, color = WebAmarilloTexto, fontSize = 15.sp)
                    }
                }
                Column {
                    Text("ADMIN TAXI", fontWeight = FontWeight.ExtraBold, color = WebTextoBlanco, fontSize = 14.sp)
                    Text(nombreChofer, color = WebTextoGris, fontSize = 12.sp)
                }
            }

            TextButton(onClick = onLogout) {
                Text("Cerrar sesión", color = WebTextoGris, fontSize = 13.sp)
            }
        }

        HorizontalDivider(color = WebBordeSutil)

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Aviso de conexión (M-02)
            if (avisoBanner.isNotEmpty()) {
                Surface(
                    color = WebRojo.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WebRojo),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = avisoBanner,
                        color = WebRojo,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // M-07: Notificaciones y mensajes del sistema (Asignado verde / Reasignado amarillo / Cancelado rojo)
            if (notificaciones.isNotEmpty()) {
                val ultima = notificaciones.first()
                val colorNotif = when (ultima.tipo) {
                    "asignado" -> WebVerde
                    "reasignado" -> WebAmarillo
                    else -> WebRojo
                }
                Surface(
                    color = WebTarjetaFondo,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, colorNotif),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EstadoBadge(ultima.tipo, colorNotif)
                                Text(ultima.hora, color = WebTextoGris, fontSize = 11.sp)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(ultima.titulo, color = WebTextoBlanco, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(ultima.detalle, color = WebTextoGris, fontSize = 13.sp)
                        }
                        TextButton(onClick = { notificaciones = emptyList() }) {
                            Text("OK", color = WebAmarillo, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Fila de 2 tarjetas estilo W-02: Fila/Rol + GPS en vivo
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Tarjeta Posición en Rol (RFM-02)
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                    border = BorderStroke(1.dp, WebBordeSutil)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = rolInfo?.let { "#${it.posicion_rol}" } ?: "—",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WebAmarillo
                        )
                        Text(
                            text = "FILA EN ROL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoGris
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = rolInfo?.let { "Unidad #${it.numero_economico}" } ?: "Sin datos",
                            fontSize = 12.sp,
                            color = WebTextoBlanco
                        )
                    }
                }

                // Tarjeta GPS en vivo
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                    border = BorderStroke(1.dp, WebBordeSutil)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (ubicacionGps != null) "ACTIVO" else "BUSCANDO",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (ubicacionGps != null) WebVerde else WebTextoGris
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "SEÑAL GPS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoGris
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ubicacionGps?.formatear() ?: "Esperando satélite...",
                            fontSize = 11.sp,
                            color = WebTextoBlanco
                        )
                    }
                }
            }

            // M-05: Tarjeta Servicio Asignado y Avance del Servicio
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                border = BorderStroke(1.dp, WebBordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SERVICIO ASIGNADO",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoGris
                        )
                        if (servicio != null) {
                            val badgeColor = if (servicio!!.estado == "en_camino") WebAzul else WebVerde
                            EstadoBadge(servicio!!.estado.replace("_", " "), badgeColor)
                        }
                    }

                    if (servicio == null) {
                        Text(
                            text = "No tienes servicios activos en este momento.",
                            fontSize = 14.sp,
                            color = WebTextoGris
                        )
                    } else {
                        Text(
                            text = servicio!!.direccion,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoBlanco
                        )
                        Text(
                            text = "Referencia: ${servicio!!.referencia}",
                            fontSize = 14.sp,
                            color = WebTextoGris
                        )
                        Text(
                            text = "Teléfono: ${servicio!!.telefono_cliente ?: "No registrado"}",
                            fontSize = 14.sp,
                            color = WebAmarillo,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        if (servicio!!.estado == "asignado") {
                            Button(
                                onClick = {
                                    scope.launch {
                                        api.cambiarEstadoServicio(token, servicio!!.id, "en_camino")
                                            .onSuccess { sincronizarYRecargar() }
                                            .onFailure {
                                                OfflineQueue.agregar(AccionPendiente.CambiarEstado(servicio!!.id, "en_camino"))
                                                avisoBanner = "Guardado sin conexión (${OfflineQueue.cantidadPendientes()} pendiente)."
                                            }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WebAzul,
                                    contentColor = WebTextoBlanco
                                )
                            ) {
                                Text("EN CAMINO", fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        if (servicio!!.estado == "en_camino") {
                            Button(
                                onClick = { confirmarCompletar = true },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WebVerde,
                                    contentColor = WebAmarilloTexto
                                )
                            ) {
                                Text("COMPLETADO", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            // Botón Principal Amarillo (idéntico al estilo de botones primarios web)
            Button(
                onClick = { sincronizarYRecargar() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WebAmarillo,
                    contentColor = WebAmarilloTexto
                )
            ) {
                Text("ACTUALIZAR ROL Y SERVICIO", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }

            // Botón Secundario Oscuro con Borde (idéntico al botón "Limpiar" / "Deshacer" de la Web)
            OutlinedButton(
                onClick = { mostrarIncidencia = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, WebBordeSutil),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = WebTarjetaFondo,
                    contentColor = WebTextoBlanco
                )
            ) {
                Text("REPORTAR AVERÍA / AUSENCIA", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }

            // Botón M-06: Historial Reciente
            OutlinedButton(
                onClick = { mostrarHistorial = !mostrarHistorial },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, WebBordeSutil),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = WebTarjetaFondo,
                    contentColor = WebTextoBlanco
                )
            ) {
                Text(
                    text = if (mostrarHistorial) "OCULTAR HISTORIAL" else "VER HISTORIAL RECIENTE (${historial.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // M-06: Lista de historial reciente del conductor
            if (mostrarHistorial) {
                if (historial.isEmpty()) {
                    Text(
                        text = "Aún no tienes servicios registrados.",
                        color = WebTextoGris,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    historial.take(10).forEach { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                            border = BorderStroke(1.dp, WebBordeSutil)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.direccion, fontWeight = FontWeight.Bold, color = WebTextoBlanco, fontSize = 14.sp)
                                    Text(item.fecha_hora ?: "", color = WebAmarillo, fontSize = 12.sp)
                                }
                                EstadoBadge(
                                    texto = item.estado,
                                    color = if (item.estado == "completado") WebVerde else WebRojo
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmación RFM-10
    if (confirmarCompletar && servicio != null) {
        AlertDialog(
            containerColor = WebTarjetaFondo,
            onDismissRequest = { confirmarCompletar = false },
            title = { Text("Confirmar servicio", color = WebTextoBlanco, fontWeight = FontWeight.Bold) },
            text = { Text("¿Marcar el servicio como completado?", color = WebTextoGris) },
            confirmButton = {
                Button(
                    onClick = {
                        val idSrv = servicio!!.id
                        confirmarCompletar = false
                        scope.launch {
                            api.cambiarEstadoServicio(token, idSrv, "completado")
                                .onSuccess { sincronizarYRecargar() }
                                .onFailure {
                                    OfflineQueue.agregar(AccionPendiente.CambiarEstado(idSrv, "completado"))
                                    avisoBanner = "Guardado sin conexión (${OfflineQueue.cantidadPendientes()} pendiente)."
                                }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WebVerde, contentColor = WebAmarilloTexto)
                ) { Text("Sí, completar", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarCompletar = false }) {
                    Text("Cancelar", color = WebTextoGris)
                }
            }
        )
    }

    // M-03: Diálogo Reportar Incidencia estilo oscuro Web
    if (mostrarIncidencia) {
        var tipo by remember { mutableStateOf("averia") }
        var motivo by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = WebTarjetaFondo,
            onDismissRequest = { mostrarIncidencia = false },
            title = { Text("Reportar Incidencia", color = WebTextoBlanco, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = tipo == "averia",
                            onClick = { tipo = "averia" },
                            label = { Text("Avería") }
                        )
                        FilterChip(
                            selected = tipo == "ausencia",
                            onClick = { tipo = "ausencia" },
                            label = { Text("Ausencia") }
                        )
                    }
                    OutlinedTextField(
                        value = motivo,
                        onValueChange = { if (it.length <= 200) motivo = it },
                        label = { Text("Descripción breve") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = WebInputFondo,
                            unfocusedContainerColor = WebInputFondo,
                            focusedBorderColor = WebAmarillo,
                            unfocusedBorderColor = WebBordeSutil,
                            focusedTextColor = WebTextoBlanco,
                            unfocusedTextColor = WebTextoBlanco
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mostrarIncidencia = false
                        scope.launch {
                            api.enviarIncidencia(token, tipo, motivo)
                                .onSuccess {
                                    avisoBanner = "Incidencia enviada correctamente."
                                    sincronizarYRecargar()
                                }
                                .onFailure {
                                    OfflineQueue.agregar(AccionPendiente.ReportarIncidencia(tipo, motivo))
                                    avisoBanner = "Sin conexión. Las acciones se guardarán para enviarse al reconectar."
                                }
                        }
                    },
                    enabled = motivo.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = WebAmarillo, contentColor = WebAmarilloTexto)
                ) { Text("Confirmar y Enviar", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarIncidencia = false }) {
                    Text("Cancelar", color = WebTextoGris)
                }
            }
        )
    }
}