# Compila el frontend y genera backend/target/facturacion.jar, que sirve la API y la interfaz.
# Uso (desde cualquier carpeta):  powershell -ExecutionPolicy Bypass -File deploy\construir.ps1
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

Write-Host '1/3 Frontend: dependencias y build' -ForegroundColor Cyan
Push-Location (Join-Path $raiz 'frontend')
try {
    npm ci
    if ($LASTEXITCODE -ne 0) { throw 'npm ci fallo' }
    npm run verificar
    if ($LASTEXITCODE -ne 0) { throw 'Las verificaciones del frontend fallaron (typecheck, lint o pruebas)' }
    npm run build
    if ($LASTEXITCODE -ne 0) { throw 'npm run build fallo' }
} finally { Pop-Location }

Write-Host '2/3 Backend: pruebas y jar de produccion' -ForegroundColor Cyan
Push-Location (Join-Path $raiz 'backend')
try {
    mvn -q -Pproduccion clean package
    if ($LASTEXITCODE -ne 0) { throw 'mvn package fallo' }
} finally { Pop-Location }

$jar = Join-Path $raiz 'backend\target\facturacion.jar'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($jar)
try {
    if (-not ($zip.Entries | Where-Object { $_.FullName -eq 'BOOT-INF/classes/static/index.html' })) {
        throw 'El jar no incluye el frontend (static/index.html)'
    }
    if ($zip.Entries | Where-Object { $_.FullName -like '*application-local.yml' }) {
        throw 'El jar incluye application-local.yml con secretos'
    }
} finally { $zip.Dispose() }
Write-Host "3/3 Listo: $jar" -ForegroundColor Green
