package com.base50.admintaxi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.base50.admintaxi.models.LoginResponse
import com.base50.admintaxi.network.TaxiApiService
import com.base50.admintaxi.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    api: TaxiApiService,
    onLoginSuccess: (LoginResponse) -> Unit,
    onNavigateToRegistro: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var usuario by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mostrarPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WebFondoPrincipal)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Card(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = WebTarjetaFondo),
                border = BorderStroke(1.dp, WebBordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Insignia amarilla "50" idéntica a W-01
                    Surface(
                        color = WebAmarillo,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "50",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = WebAmarilloTexto
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "ADMIN TAXI",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WebTextoBlanco,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Fabricio.",
                        fontSize = 15.sp,
                        color = WebTextoBlanco
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Radio Taxi Base 50 · Tulancingo, Hgo.",
                        fontSize = 12.sp,
                        color = WebTextoGris
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Jesús.",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = WebAmarillo,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Campo USUARIO con etiqueta fija superior (E3)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "USUARIO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoGris,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = usuario,
                            onValueChange = { usuario = it },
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

                    Spacer(modifier = Modifier.height(16.dp))

                    // Campo CONTRASEÑA con etiqueta fija superior
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "CONTRASEÑA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebTextoGris,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            visualTransformation = if (mostrarPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { mostrarPassword = !mostrarPassword }) {
                                    Text(
                                        text = if (mostrarPassword) "OCULTAR" else "VER",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WebAmarillo
                                    )
                                }
                            },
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

                    Spacer(modifier = Modifier.height(22.dp))

                    // Botón amarillo INGRESAR AL SISTEMA
                    Button(
                        onClick = {
                            cargando = true
                            errorMsg = ""
                            scope.launch {
                                api.login(usuario.trim(), password)
                                    .onSuccess { onLoginSuccess(it) }
                                    .onFailure { errorMsg = it.message ?: "Sin conexión con el servidor" }
                                cargando = false
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WebAmarillo,
                            contentColor = WebAmarilloTexto,
                            disabledContainerColor = WebBordeSutil,
                            disabledContentColor = WebTextoGris
                        ),
                        enabled = !cargando && usuario.isNotBlank() && password.isNotBlank()
                    ) {
                        Text(
                            text = if (cargando) "CONECTANDO..." else "INGRESAR AL SISTEMA",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Botón para abrir la pantalla de registro
                    TextButton(
                        onClick = onNavigateToRegistro,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "¿No tienes cuenta? ",
                            fontSize = 13.sp,
                            color = WebTextoGris
                        )
                        Text(
                            text = "Crear cuenta nueva",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = WebAmarillo
                        )
                    }

                    // Mensaje de error rojo debajo del botón (idéntico a W-01)
                    if (errorMsg.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = errorMsg,
                            color = WebRojo,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Pie de página con el tercer integrante
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Radio Taxi Base 50 · Tulancingo, Hgo.",
                fontSize = 11.sp,
                color = WebTextoGris,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Roberto",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = WebAmarillo
            )
        }
    }
}