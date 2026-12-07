package com.base50.admintaxi.network

import com.base50.admintaxi.models.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import com.base50.admintaxi.models.RegistroRequest

class TaxiApiService {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }


    suspend fun login(usuario: String, password: String): Result<LoginResponse> = runCatching {
        val response = client.post("${ApiConfig.BASE_URL}/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(usuario, password))
        }
        if (!response.status.isSuccess()) {
            val errorMsg = runCatching { response.body<LoginResponse>().mensaje }.getOrNull()
                ?: response.bodyAsText().ifBlank { "Error HTTP ${response.status.value}" }
            throw Exception(errorMsg)
        }
        response.body()
    }
    suspend fun registrarCuenta(request: RegistroRequest): Result<LoginResponse> {
        return try {
            val response = client.post("${ApiConfig.BASE_URL}/auth/registro") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (response.status.isSuccess()) {
                val body: LoginResponse = response.body()
                Result.success(body)
            } else {
                val errorText = response.bodyAsText()
                Result.failure(Exception("Error HTTP ${response.status.value}: $errorText"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }



    // --- CHOFER ---
    suspend fun obtenerRol(token: String): Result<RolSalidaResponse> = runCatching {
        val response = client.get("${ApiConfig.BASE_URL}/chofer/rol-salida") { bearerAuth(token) }
        if (!response.status.isSuccess()) throw Exception("Error al obtener rol (${response.status.value})")
        response.body()
    }

    suspend fun obtenerServicioChofer(token: String): Result<ServicioActivo?> = runCatching {
        val response = client.get("${ApiConfig.BASE_URL}/chofer/servicio-activo") { bearerAuth(token) }
        if (!response.status.isSuccess()) throw Exception("Error al obtener servicio (${response.status.value})")
        response.body()
    }

    suspend fun obtenerHistorialChofer(token: String): Result<List<ServicioActivo>> = runCatching {
        val response = client.get("${ApiConfig.BASE_URL}/chofer/historial") { bearerAuth(token) }
        if (!response.status.isSuccess()) throw Exception("Error al obtener historial (${response.status.value})")
        response.body()
    }

    suspend fun cambiarEstadoServicio(token: String, id: Int, estado: String): Result<MensajeResponse> = runCatching {
        val response = client.put("${ApiConfig.BASE_URL}/chofer/servicio/$id/estado") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(EstadoServicioRequest(estado))
        }
        if (!response.status.isSuccess()) throw Exception("No se pudo actualizar el servicio (${response.status.value})")
        response.body()
    }

    suspend fun enviarIncidencia(token: String, tipo: String, descripcion: String): Result<MensajeResponse> = runCatching {
        val response = client.post("${ApiConfig.BASE_URL}/chofer/incidencia") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(IncidenciaRequest(tipo, descripcion))
        }
        if (!response.status.isSuccess()) throw Exception("No se pudo registrar incidencia (${response.status.value})")
        response.body()
    }

    suspend fun enviarUbicacionGps(token: String, lat: Double, lng: Double): Result<Unit> = runCatching {
        val response = client.post("${ApiConfig.BASE_URL}/chofer/ubicacion") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(UbicacionGpsRequest(lat, lng))
        }
        if (!response.status.isSuccess()) throw Exception("Error al enviar ubicación (${response.status.value})")
    }

    suspend fun registrarTokenPush(token: String, fcmToken: String): Result<Unit> = runCatching {
        val response = client.post("${ApiConfig.BASE_URL}/chofer/push-token") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(PushTokenRequest(fcmToken))
        }
        if (!response.status.isSuccess()) throw Exception("Error al registrar token (${response.status.value})")
    }

    // --- CLIENTE ---
    suspend fun solicitarTaxi(token: String, direccion: String, referencia: String, telefono: String): Result<MensajeResponse> = runCatching {
        val response = client.post("${ApiConfig.BASE_URL}/cliente/solicitar-taxi") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(SolicitudTaxiRequest(direccion, referencia, telefono))
        }
        if (!response.status.isSuccess()) throw Exception("No se pudo solicitar taxi (${response.status.value})")
        response.body()
    }

    suspend fun obtenerSolicitudCliente(token: String): Result<ServicioActivo?> = runCatching {
        val response = client.get("${ApiConfig.BASE_URL}/cliente/solicitud-activa") { bearerAuth(token) }
        if (!response.status.isSuccess()) throw Exception("Error al consultar solicitud (${response.status.value})")
        response.body()
    }
}