# Abre la aplicacion. Lo ejecuta el acceso directo "Facturacion" del escritorio.
#
# 1. Si ya esta abierta, solo abre el navegador.
# 2. Si hoy no hay respaldo, lo hace; si este mes no se probo restaurar, lo prueba.
# 3. Arranca facturacion.jar (solo escucha en esta PC) y abre http://localhost:8080.
# 4. Al cerrar esta ventana se apaga la aplicacion.
param(
    [string]$Instalacion = (Split-Path -Parent $PSScriptRoot),
    [string]$Java = 'C:\Program Files\Java\jdk-21\bin\java.exe'
)
$ErrorActionPreference = 'Stop'
$url = 'http://localhost:8080'
$Host.UI.RawUI.WindowTitle = 'Facturacion (cierra esta ventana para apagar la aplicacion)'

function Test-Salud {
    try { return (Invoke-RestMethod 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 2).status -eq 'UP' }
    catch { return $false }
}

if (Test-Salud) {
    Write-Host 'La aplicacion ya estaba abierta.'
    Start-Process $url
    return
}

# --- Respaldo del dia y prueba de restauracion del mes ---------------------------------
$hoy = Get-Date -Format 'yyyy-MM-dd'
if (-not (Get-ChildItem (Join-Path $Instalacion 'respaldos') -Filter "facturacion_$hoy*.sql.zip" -ErrorAction SilentlyContinue)) {
    Write-Host 'Haciendo el respaldo del dia...'
    try { & (Join-Path $PSScriptRoot 'respaldo.ps1') -Instalacion $Instalacion }
    catch { Write-Warning "No se pudo hacer el respaldo: $_" }
}
$mes = Get-Date -Format 'yyyy-MM'
$registro = Join-Path $Instalacion 'logs\restauracion.log'
if (-not ((Test-Path $registro) -and (Select-String -Path $registro -Pattern "^$mes-\d\dT\S+ OK " -Quiet))) {
    Write-Host 'Probando que el ultimo respaldo se puede restaurar (una vez al mes)...'
    try { & (Join-Path $PSScriptRoot 'restaurar-prueba.ps1') -Instalacion $Instalacion }
    catch { Write-Warning "La prueba de restauracion fallo: $_" }
}

# --- Arranque ------------------------------------------------------------------------
if (-not (Test-Path $Java)) { throw "No se encontro Java en $Java" }
$env:FACTURACION_HOME = $Instalacion
$consola = Join-Path $Instalacion 'logs\consola.log'
# Mismo proceso de consola: al cerrar esta ventana, Windows avisa a Java y la aplicacion se apaga.
$proceso = Start-Process -FilePath $Java -WorkingDirectory $Instalacion -NoNewWindow -PassThru `
    -RedirectStandardOutput $consola -RedirectStandardError (Join-Path $Instalacion 'logs\consola-errores.log') `
    -ArgumentList '-jar', "`"$(Join-Path $Instalacion 'facturacion.jar')`"", '--spring.profiles.active=local,produccion'

Write-Host 'Iniciando la aplicacion...'
for ($i = 0; -not (Test-Salud); $i++) {
    if ($proceso.HasExited) { throw "La aplicacion no pudo arrancar. Revisa $Instalacion\logs\facturacion.log" }
    if ($i -ge 90) { throw "La aplicacion tarda demasiado en arrancar. Revisa $Instalacion\logs\facturacion.log" }
    Start-Sleep -Seconds 1
}

Write-Host ''
Write-Host "Aplicacion abierta en $url" -ForegroundColor Green
Write-Host 'No cierres esta ventana mientras la uses. Cerrarla apaga la aplicacion.'
Start-Process $url
$proceso.WaitForExit()
