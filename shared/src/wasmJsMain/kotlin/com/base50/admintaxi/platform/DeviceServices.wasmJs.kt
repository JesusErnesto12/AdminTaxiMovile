package com.base50.admintaxi.platform

actual class PlatformServices {
    actual fun iniciarRastreoGps(onUbicacionActualizada: (CoordenadasGps) -> Unit) {
        onUbicacionActualizada(CoordenadasGps(20.0833, -98.3667))
    }

    actual fun mostrarNotificacionLocal(titulo: String, mensaje: String, tipo: String) {
        println("[Notificacion Web - $tipo] $titulo: $mensaje")
    }

    actual fun obtenerTokenPush(onTokenRecibido: (String) -> Unit) {
        onTokenRecibido("web-browser-session")
    }
}