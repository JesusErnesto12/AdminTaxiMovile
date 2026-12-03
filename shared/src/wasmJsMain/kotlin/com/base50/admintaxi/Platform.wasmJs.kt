package com.base50.admintaxi

class WasmPlatform : Platform {
    override val name: String = "Web (WebAssembly)"
}

actual fun getPlatform(): Platform = WasmPlatform()