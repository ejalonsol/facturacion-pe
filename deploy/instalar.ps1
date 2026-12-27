# Instala o actualiza la aplicacion en esta PC. No necesita permisos de administrador.
#   powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1
#
# Copia el jar y los scripts a C:\facturacion, prepara la configuracion y crea en el escritorio
# el acceso directo "Facturacion". Si ya estaba instalada, solo reemplaza el jar y los scripts.
# Antes: deploy\construir.ps1 (genera backend\target\facturacion.jar).
param(
    [string]$Instalacion = 'C:\facturacion'
)
$ErrorActionPreference = 'Stop'

$raiz = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $raiz 'backend\target\facturacion.jar'
if (-not (Test-Path $jar)) { throw "Falta $jar. Ejecuta antes deploy\construir.ps1" }

try {
    if ((Invoke-RestMethod 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 2).status -eq 'UP') {
        throw 'La aplicacion esta abierta. Cierra su ventana y vuelve a ejecutar este script.'
    }
} catch [System.Net.WebException] { }

foreach ($d in 'config', 'logs', 'respaldos', 'scripts') {
    New-Item -ItemType Directory -Force (Join-Path $Instalacion $d) | Out-Null
}

$anterior = Join-Path $Instalacion 'facturacion.jar'
if (Test-Path $anterior) {
    Copy-Item $anterior (Join-Path $Instalacion 'facturacion.anterior.jar') -Force
    Write-Host 'Actualizando: la version previa queda como facturacion.anterior.jar' -ForegroundColor Cyan
}
Copy-Item $jar $anterior -Force

$scripts = Join-Path $Instalacion 'scripts'
Get-ChildItem $scripts -Filter '*.ps1' | Remove-Item
foreach ($s in 'iniciar.ps1', 'respaldo.ps1', 'restaurar-prueba.ps1') {
    Copy-Item (Join-Path $PSScriptRoot $s) $scripts -Force
}

# Configuracion con secretos, fuera del jar.
$config = Join-Path $Instalacion 'config'
$local = Join-Path $config 'application-local.yml'
if (-not (Test-Path $local)) {
    Copy-Item (Join-Path $raiz 'backend\src\main\resources\application-local.yml') $local
    # Solo el usuario actual, SYSTEM y administradores pueden leerla.
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    icacls $config /inheritance:r /grant:r "*${sid}:(OI)(CI)F" '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Warning "No se pudieron restringir los permisos de $config" }
}
$clave = (Select-String -Path $local -Pattern '^\s+password:\s*(\S+)' | Select-Object -First 1).Matches.Groups[1].Value
if (-not $clave) { throw "No se encontro db.password en $local" }
@"
[client]
user=facturacion
password=$clave
host=localhost
"@ | Set-Content -Path (Join-Path $config 'mysql-respaldo.cnf') -Encoding ASCII

# Acceso directo en el escritorio.
$escritorio = [Environment]::GetFolderPath('Desktop')
$shell = New-Object -ComObject WScript.Shell
$acceso = $shell.CreateShortcut((Join-Path $escritorio 'Facturacion.lnk'))
$acceso.TargetPath = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
$acceso.Arguments = "-NoProfile -ExecutionPolicy Bypass -File `"$scripts\iniciar.ps1`""
$acceso.WorkingDirectory = $Instalacion
$acceso.WindowStyle = 7   # minimizada
$acceso.Description = 'Abre el sistema de facturacion e inventario'
$acceso.Save()

Write-Host ''
Write-Host 'Instalacion terminada.' -ForegroundColor Green
Write-Host "  Abre la aplicacion con el acceso directo 'Facturacion' del escritorio."
Write-Host "  Se abre en el navegador en http://localhost:8080. Para apagarla, cierra su ventana."
