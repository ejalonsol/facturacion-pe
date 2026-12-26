# Instala o actualiza el sistema en la PC de la oficina. Ejecutar como administrador:
#   powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1
#
# Primera vez: crea C:\facturacion, los servicios de Windows (aplicacion y HTTPS con Caddy),
# la regla de firewall del puerto 443 y las tareas de respaldo.
# Si los servicios ya existen: solo reemplaza el jar y reinicia (actualizacion).
#
# Antes: deploy\construir.ps1, y deja en deploy\bin\ winsw.exe y caddy.exe (ver deploy\LEEME.md).
param(
    [string]$Instalacion = 'C:\facturacion',
    [string]$NombreHost = $env:COMPUTERNAME.ToLower(),
    [string]$Java = 'C:\Program Files\Java\jdk-21\bin\java.exe'
)
$ErrorActionPreference = 'Stop'

$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) { throw 'Ejecuta este script como administrador.' }

$raiz = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $raiz 'backend\target\facturacion.jar'
$bin = Join-Path $PSScriptRoot 'bin'
foreach ($f in @($jar, (Join-Path $bin 'winsw.exe'), (Join-Path $bin 'caddy.exe'), $Java)) {
    if (-not (Test-Path $f)) { throw "Falta $f (ver deploy\LEEME.md)" }
}

function Wait-Salud {
    Write-Host 'Esperando a que la aplicacion responda...'
    for ($i = 0; $i -lt 60; $i++) {
        try {
            $r = Invoke-RestMethod -Uri 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 3
            if ($r.status -eq 'UP') { Write-Host 'Aplicacion en marcha.' -ForegroundColor Green; return }
        } catch { Start-Sleep -Seconds 2 }
    }
    throw "La aplicacion no respondio. Revisa $Instalacion\logs\facturacion.log"
}

# --- Actualizacion -------------------------------------------------------------
if (Get-Service -Name 'facturacion' -ErrorAction SilentlyContinue) {
    Write-Host 'Actualizando: se detiene el servicio y se reemplaza el jar' -ForegroundColor Cyan
    Stop-Service 'facturacion-https' -ErrorAction SilentlyContinue
    Stop-Service 'facturacion'
    Copy-Item (Join-Path $Instalacion 'facturacion.jar') (Join-Path $Instalacion 'facturacion.anterior.jar') -Force
    Copy-Item $jar (Join-Path $Instalacion 'facturacion.jar') -Force
    Copy-Item (Join-Path $PSScriptRoot '*.ps1') (Join-Path $Instalacion 'scripts') -Force
    Start-Service 'facturacion'
    Wait-Salud
    Start-Service 'facturacion-https'
    Write-Host 'Actualizacion terminada. Si algo falla, facturacion.anterior.jar es la version previa.'
    return
}

# --- Instalacion ---------------------------------------------------------------
Write-Host "Instalando en $Instalacion para https://$NombreHost" -ForegroundColor Cyan
foreach ($d in 'config', 'logs', 'respaldos', 'scripts', 'caddy-datos') {
    New-Item -ItemType Directory -Force (Join-Path $Instalacion $d) | Out-Null
}

# Configuracion con secretos: fuera del jar y solo legible por administradores y SYSTEM.
$config = Join-Path $Instalacion 'config'
$local = Join-Path $config 'application-local.yml'
if (-not (Test-Path $local)) {
    Copy-Item (Join-Path $raiz 'backend\src\main\resources\application-local.yml') $local
}
$clave = (Select-String -Path $local -Pattern '^\s+password:\s*(\S+)' | Select-Object -First 1).Matches.Groups[1].Value
if (-not $clave) { throw "No se encontro db.password en $local" }
@"
[client]
user=facturacion
password=$clave
host=localhost
"@ | Set-Content -Path (Join-Path $config 'mysql-respaldo.cnf') -Encoding ASCII
# S-1-5-32-544 = Administradores, S-1-5-18 = SYSTEM (independiente del idioma de Windows)
icacls $config /inheritance:r /grant:r '*S-1-5-32-544:(OI)(CI)F' '*S-1-5-18:(OI)(CI)F' | Out-Null

Copy-Item $jar (Join-Path $Instalacion 'facturacion.jar') -Force
Copy-Item (Join-Path $PSScriptRoot '*.ps1') (Join-Path $Instalacion 'scripts') -Force
Copy-Item (Join-Path $bin 'caddy.exe') $Instalacion -Force
Copy-Item (Join-Path $bin 'winsw.exe') (Join-Path $Instalacion 'facturacion.exe') -Force
Copy-Item (Join-Path $bin 'winsw.exe') (Join-Path $Instalacion 'facturacion-https.exe') -Force

$plantillas = Join-Path $PSScriptRoot 'plantillas'
(Get-Content (Join-Path $plantillas 'facturacion-servicio.xml') -Raw).Replace('__JAVA__', $Java) |
    Set-Content (Join-Path $Instalacion 'facturacion.xml') -Encoding UTF8
Copy-Item (Join-Path $plantillas 'caddy-servicio.xml') (Join-Path $Instalacion 'facturacion-https.xml') -Force
(Get-Content (Join-Path $plantillas 'Caddyfile') -Raw).Replace('__HOST__', $NombreHost) |
    Set-Content (Join-Path $Instalacion 'Caddyfile') -Encoding ASCII

Push-Location $Instalacion
try {
    .\facturacion.exe install
    .\facturacion-https.exe install
} finally { Pop-Location }

Start-Service 'facturacion'
Wait-Salud
Start-Service 'facturacion-https'

# Firewall: solo el 443 y solo en redes privadas. MySQL (3306) y la aplicacion (8080) quedan cerradas.
if (-not (Get-NetFirewallRule -DisplayName 'Facturacion HTTPS' -ErrorAction SilentlyContinue)) {
    New-NetFirewallRule -DisplayName 'Facturacion HTTPS' -Direction Inbound -Protocol TCP -LocalPort 443 `
        -Profile Private -Action Allow | Out-Null
}

# Tareas programadas como SYSTEM: respaldo diario a las 23:00 y prueba de restauracion el dia 1 de cada mes.
$scripts = Join-Path $Instalacion 'scripts'
$ps = 'powershell.exe -NoProfile -ExecutionPolicy Bypass -File'
schtasks /Create /F /RU SYSTEM /SC DAILY /ST 23:00 /TN 'Facturacion - respaldo diario' `
    /TR "$ps `"$scripts\respaldo.ps1`" -Instalacion `"$Instalacion`"" | Out-Null
schtasks /Create /F /RU SYSTEM /SC MONTHLY /D 1 /ST 02:00 /TN 'Facturacion - prueba de restauracion' `
    /TR "$ps `"$scripts\restaurar-prueba.ps1`" -Instalacion `"$Instalacion`"" | Out-Null

$raizCa = Join-Path $Instalacion 'caddy-datos\caddy\pki\authorities\local\root.crt'
Write-Host ''
Write-Host 'Instalacion terminada.' -ForegroundColor Green
Write-Host "  Direccion para el equipo: https://$NombreHost"
Write-Host "  Certificado a instalar en cada PC del equipo: $raizCa"
Write-Host '  (en cada PC: doble clic > Instalar certificado > Equipo local > Entidades de certificacion raiz de confianza)'
