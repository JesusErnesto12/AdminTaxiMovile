# AdminTaxi · Radio Taxi Base 50

Equipo: **Fabricio, Jesús y Roberto**

Proyecto **Kotlin Multiplatform (KMP)** con **Compose Multiplatform**. Un solo código, en `shared/src/commonMain`, se ejecuta en:

| Plataforma | Cómo se genera |
|---|---|
| Android | módulo `androidApp` |
| iOS | carpeta `iosApp` (Xcode) |
| Escritorio (JVM) | módulo `desktopApp` |
| **Web (WebAssembly)** | target `wasmJs` → `composeApp.js` + archivo **`.wasm`**, servido con **nginx** |

## Estructura

```
shared/src/commonMain/   ← TODA la programación: pantallas (ui), red (network), modelos, almacenamiento
shared/src/androidMain/  ← solo lo propio de Android (GPS, notificaciones)
shared/src/iosMain/      ← solo lo propio de iOS
shared/src/jvmMain/      ← solo lo propio de escritorio
shared/src/wasmJsMain/   ← solo el arranque web (main.kt, index.html)
```

Las plataformas solo implementan las funciones `expect/actual` (por ejemplo `PlatformServices`); la lógica está en `commonMain`.

## Archivos de configuración

| Archivo | Para qué sirve |
|---|---|
| `settings.gradle.kts` | Define el proyecto y sus módulos (`shared`, `androidApp`, `desktopApp`) |
| `shared/build.gradle.kts` | Targets de KMP (Android, iOS, JVM, **wasmJs**) y dependencias (Compose, Ktor) |
| `gradle/libs.versions.toml` | Versiones de las librerías |
| `deploy/nginx/default.conf.template` | Configuración de **nginx** (puerto, caché, gzip, rutas) |
| `deploy/nginx/mime.types` | Tipos **MIME**; incluye `application/wasm` para que el navegador ejecute el `.wasm` |
| `Dockerfile` | Imagen `nginx:alpine` que publica la web en Render |
| `publicar-web.ps1` | Compila la web a WASM y la copia a `deploy/html` |

## Ejecutar

- Android: `.\gradlew :androidApp:assembleDebug` (o Run en Android Studio)
- Escritorio: `.\gradlew :desktopApp:run`
- Web local: `.\gradlew :shared:wasmJsBrowserDevelopmentRun`

## Publicar la web

```powershell
powershell -ExecutionPolicy Bypass -File publicar-web.ps1
git add -A
git commit -m "Actualiza web"
git push
```

Render (Web Service con Docker) detecta el `Dockerfile`, construye la imagen de nginx y publica la web.
