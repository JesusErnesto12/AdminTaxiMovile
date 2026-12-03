# Compila la web a WebAssembly y la copia a deploy/html para que nginx (Dockerfile) la publique.
# Uso:  powershell -ExecutionPolicy Bypass -File publicar-web.ps1

Write-Host "Compilando la web (Kotlin/Wasm)..." -ForegroundColor Yellow
.\gradlew :shared:wasmJsBrowserDistribution
if ($LASTEXITCODE -ne 0) { Write-Host "Error al compilar" -ForegroundColor Red; exit 1 }

$origen  = "shared\build\dist\wasmJs\productionExecutable"
$destino = "deploy\html"

if (Test-Path $destino) { Remove-Item -Recurse -Force $destino }
Copy-Item -Recurse $origen $destino
Get-ChildItem $destino -Recurse -Filter *.map | Remove-Item -Force

Write-Host "Listo. Archivos en $destino :" -ForegroundColor Green
Get-ChildItem $destino | Select-Object Name, Length
Write-Host "Ahora: git add -A ; git commit -m 'Actualiza web' ; git push" -ForegroundColor Green
