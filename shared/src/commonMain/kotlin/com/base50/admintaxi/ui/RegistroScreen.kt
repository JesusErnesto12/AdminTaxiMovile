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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.base50.admintaxi.models.LoginResponse
import com.base50.admintaxi.models.RegistroRequest
import com.base50.admintaxi.network.TaxiApiService
import com.base50.admintaxi.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun RegistroScreen(
    api: TaxiApiService,
    onRegistroExitoso: (LoginResponse) -> Unit,
    onVolverALogin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var rolSeleccionado by remember { mutableStateOf("Conductor") } // "Conductor" o "Cliente"

    // Campos comunes (dbo.Usuarios)
    var nombreUsuario by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }

    // Campos exclusivos Chofer (dbo.Conductores)
    var numeroLicencia by remember { mutableStateOf("") }
    var numeroEconomico by remember { mutableStateOf("") }
    var placas by remember { mutableStateOf("") }
    var modeloVehiculo by remember { mutableStateOf("") }

    // Campos exclusivos Cliente (dbo.Clientes)
    var direccionHabitual by remember { mutableStateOf("") }

    var cargando by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WebFondoPrincipal)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
            border = BorderStroke(1.dp, WebBordeSutil)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "CREAR CUENTA NUEVA",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WebTextoBlanco
                )
                Text(
                    text = "Elige el tipo de perfil para registrar tus datos:",
                    fontSize = 12.sp,
                    color = WebTextoGris
                )

                // Selector Chofer vs Cliente
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val esChofer = rolSeleccionado == "Conductor"
                    Button(
                        onClick = { rolSeleccionado = "Conductor"; errorMsg = "" },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (esChofer) WebAmarillo else WebInputFondo,
                            contentColor = if (esChofer) WebAmarilloTexto else WebTextoGris
                        )
                    ) {
                        Text("CHOFER", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { rolSeleccionado = "Cliente"; errorMsg = "" },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!esChofer) WebAmarillo else WebInputFondo,
                            contentColor = if (!esChofer) WebAmarilloTexto else WebTextoGris
                        )
                    ) {
                        Text("CLIENTE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                HorizontalDivider(color = WebBordeSutil)

                CampoOscuro("NOMBRE DE USUARIO *", nombreUsuario) { nombreUsuario = it }
                CampoOscuro("CORREO ELECTRÓNICO *", correo) { correo = it }
                CampoOscuro("CONTRASEÑA *", password, esPassword = true) { password = it }
                CampoOscuro("TELÉFONO", telefono) { telefono = it }

                if (rolSeleccionado == "Conductor") {
                    Text(
                        text = "DATOS DE LA UNIDAD (CHOFER)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WebAmarillo
                    )
                    CampoOscuro("NÚMERO DE LICENCIA *", numeroLicencia) { numeroLicencia = it }
                    CampoOscuro("NÚMERO ECONÓMICO (EJ. 042) *", numeroEconomico) { numeroEconomico = it }
                    CampoOscuro("PLACAS DEL TAXI *", placas) { placas = it }
                    CampoOscuro("MODELO / MARCA DEL VEHÍCULO", modeloVehiculo) { modeloVehiculo = it }
                } else {
                    Text(
                        text = "DATOS DEL PASAJERO (CLIENTE)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WebAmarillo
                    )
                    CampoOscuro("DIRECCIÓN O REFERENCIA HABITUAL", direccionHabitual) { direccionHabitual = it }
                }

                if (errorMsg.isNotEmpty()) {
                    Text(
                        text = errorMsg,
                        color = WebRojo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        cargando = true
                        errorMsg = ""
                        scope.launch {
                            val req = if (rolSeleccionado == "Conductor") {
                                RegistroRequest(
                                    rol = "Conductor",
                                    nombreUsuario = nombreUsuario.trim(),
                                    correo = correo.trim(),
                                    password = password,
                                    telefono = telefono.trim(),
                                    numeroLicencia = numeroLicencia.trim(),
                                    numeroEconomico = numeroEconomico.trim(),
                                    placas = placas.trim(),
                                    modeloVehiculo = modeloVehiculo.trim()
                                )
                            } else {
                                RegistroRequest(
                                    rol = "Cliente",
                                    nombreUsuario = nombreUsuario.trim(),
                                    correo = correo.trim(),
                                    password = password,
                                    telefono = telefono.trim(),
                                    direccionHabitual = direccionHabitual.trim()
                                )
                            }

                            api.registrarCuenta(req)
                                .onSuccess { onRegistroExitoso(it) }
                                .onFailure { errorMsg = it.message ?: "Error al crear cuenta" }
                            cargando = false
                        }
                    },
                    enabled = !cargando && nombreUsuario.isNotBlank() && correo.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WebAmarillo,
                        contentColor = WebAmarilloTexto,
                        disabledContainerColor = WebBordeSutil,
                        disabledContentColor = WebTextoGris
                    )
                ) {
                    Text(
                        text = if (cargando) "CREANDO CUENTA..." else "REGISTRAR CUENTA",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                TextButton(
                    onClick = onVolverALogin,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Volver al inicio de sesión",
                        color = WebAmarillo,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CampoOscuro(
    etiqueta: String,
    valor: String,
    esPassword: Boolean = false,
    onChange: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = etiqueta,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = WebTextoGris,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            visualTransformation = if (esPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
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
