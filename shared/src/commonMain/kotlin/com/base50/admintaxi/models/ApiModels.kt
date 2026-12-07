package com.base50.admintaxi.models

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val usuario: String, val password: String)

@Serializable
data class LoginResponse(
    val token: String = "",
    val id: Int = 0,
    val nombre: String = "",
    val rol: String = "",
    val mensaje: String? = null
)

@Serializable
data class RolSalidaResponse(
    val numero_economico: String,
    val posicion_rol: Int,
    val estado: String
)

@Serializable
data class ServicioActivo(
    val id: Int,
    val direccion: String,
    val referencia: String,
    val telefono_cliente: String? = null,
    val estado: String,
    val fecha_hora: String? = null,
    val numero_economico: String? = null,
    val nombre_chofer: String? = null
)

@Serializable
data class EstadoServicioRequest(val estado: String)

@Serializable
data class IncidenciaRequest(val tipo: String, val descripcion: String)

@Serializable
data class SolicitudTaxiRequest(val direccion: String, val referencia: String, val telefono: String)

@Serializable
data class MensajeResponse(val mensaje: String, val id: Int? = null)
@Serializable
data class UbicacionGpsRequest(
    val latitud: Double,
    val longitud: Double
)

@Serializable
data class PushTokenRequest(
    val fcm_token: String
)

data class NotificacionSistema(
    val id: Long,
    val tipo: String, // "asignado", "reasignado", "cancelado"
    val titulo: String,
    val detalle: String,
    val hora: String
)

@Serializable
data class RegistroRequest(
    val rol: String,
    val nombreUsuario: String,
    val correo: String,
    val password: String,
    val telefono: String = "",
    val numeroLicencia: String? = null,
    val numeroEconomico: String? = null,
    val placas: String? = null,
    val modeloVehiculo: String? = null,
    val direccionHabitual: String? = null
)