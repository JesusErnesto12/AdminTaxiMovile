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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.base50.admintaxi.models.ServicioActivo
import com.base50.admintaxi.network.TaxiApiService
import com.base50.admintaxi.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ClienteHomeScreen(
    token: String,
    nombreCliente: String,
    api: TaxiApiService,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var direccion by remember { mutableStateOf("") }
    var referencia by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var solicitudActiva by remember { mutableStateOf<ServicioActivo?>(null) }
    var mensaje by remember { mutableStateOf("") }

    fun consultar() {
        scope.launch {
            api.obtenerSolicitudCliente(token)
                .onSuccess { solicitudActiva = it }
                .onFailure { mensaje = "Sin conexión. Las acciones se guardarán para enviarse al reconectar." }
        }
    }

    // Actualización automática cada 5 s: los cambios hechos en la web o en el celular se ven en ambos lados
    LaunchedEffect(Unit) {
        while (true) {
            consultar()
            delay(5_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WebFondoPrincipal)
            .verticalScroll(rememberScrollState())
    ) {
        // Cabecera idéntica a la Web
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WebTarjetaFondo)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = WebAmarillo, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("50", fontWeight = FontWeight.Black, color = WebAmarilloTexto, fontSize = 15.sp)
                    }
                }
                Column {
                    Text("RADIO TAXI BASE 50", fontWeight = FontWeight.ExtraBold, color = WebTextoBlanco, fontSize = 14.sp)
                    Text("Bienvenido, $nombreCliente", color = WebTextoGris, fontSize = 12.sp)
                }
            }
            TextButton(onClick = onLogout) {
                Text("Cerrar sesión", color = WebTextoGris, fontSize = 13.sp)
            }
        }

        HorizontalDivider(color = WebBordeSutil)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (solicitudActiva != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                    border = BorderStroke(1.dp, WebBordeSutil)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EstadoBadge(
                            texto = solicitudActiva!!.estado.replace("_", " "),
                            color = if (solicitudActiva!!.estado == "en_camino") WebAzul else WebAmarillo
                        )
                        Text(
                            text = solicitudActiva!!.numero_economico?.let { "Unidad #$it" } ?: "Asignando unidad en base...",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoBlanco
                        )
                        Text("Conductor: ${solicitudActiva!!.nombre_chofer ?: "Por confirmar"}", color = WebTextoGris)
                        Text("Dirección: ${solicitudActiva!!.direccion}", color = WebTextoBlanco)

                        Button(
                            onClick = { consultar() },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WebAmarillo, contentColor = WebAmarilloTexto)
                        ) {
                            Text("ACTUALIZAR ESTATUS", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                    border = BorderStroke(1.dp, WebBordeSutil)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Solicitud de unidad", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WebTextoBlanco)

                        CampoWeb("CALLE Y NÚMERO", direccion) { direccion = it }
                        CampoWeb("REFERENCIA (ENTRE CALLES, FACHADA)", referencia) { referencia = it }
                        CampoWeb("TELÉFONO DE CONTACTO", telefono) { telefono = it }

                        Button(
                            onClick = {
                                scope.launch {
                                    api.solicitarTaxi(token, direccion, referencia, telefono)
                                        .onSuccess {
                                            mensaje = it.mensaje
                                            consultar()
                                        }
                                        .onFailure { mensaje = "Sin conexión. Las acciones se guardarán para enviarse al reconectar." }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WebAmarillo,
                                contentColor = WebAmarilloTexto,
                                disabledContainerColor = WebBordeSutil,
                                disabledContentColor = WebTextoGris
                            ),
                            enabled = direccion.isNotBlank() && referencia.isNotBlank() && telefono.isNotBlank()
                        ) {
                            Text("SOLICITAR UNIDAD", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            if (mensaje.isNotEmpty()) {
                Text(mensaje, color = WebRojo, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CampoWeb(etiqueta: String, valor: String, onChange: (String) -> Unit) {
    Column {
        Text(etiqueta, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WebTextoGris, letterSpacing = 0.8.sp)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = WebInputFondo,
                unfocusedContainerColor = WebInputFondo,
                focusedBorderColor = WebAmarillo,
                unfocusedBorderColor = WebBordeSutil,
                focusedTextColor = WebTextoBlanco,
                unfocusedTextColor = WebTextoBlanco
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}