# Prueba mensual de que el ultimo respaldo se puede restaurar (la lanza iniciar.ps1 una vez al mes).
# Lo restaura en el esquema "facturacion_restore" (nunca toca "facturacion") y compara
# el numero de filas de cada tabla con la base real. Deja el resultado en logs\restauracion.log.
param(
    [string]$Instalacion = 'C:\facturacion'
)
$ErrorActionPreference = 'Stop'
$mysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
$credenciales = Join-Path $Instalacion 'config\mysql-respaldo.cnf'
$log = Join-Path $Instalacion 'logs\restauracion.log'
$temporal = Join-Path $env:TEMP 'facturacion_restore'

function Invoke-Mysql([string]$Base, [string]$Consulta) {
    $salida = & "$mysqlBin\mysql.exe" "--defaults-extra-file=$credenciales" --batch --skip-column-names `
        --default-character-set=utf8mb4 -e $Consulta $Base
    if ($LASTEXITCODE -ne 0) { throw "mysql termino con codigo $LASTEXITCODE" }
    return $salida
}

function Write-Registro([string]$Texto) {
    $linea = "$(Get-Date -Format 's') $Texto"
    Add-Content -Path $log -Value $linea -Encoding UTF8
    Write-Output $linea
}

$ultimo = Get-ChildItem (Join-Path $Instalacion 'respaldos') -Filter 'facturacion_*.sql.zip' |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $ultimo) { Write-Registro 'ERROR: no hay respaldos'; exit 1 }

try {
    Remove-Item -Recurse -Force $temporal -ErrorAction SilentlyContinue
    Expand-Archive -Path $ultimo.FullName -DestinationPath $temporal
    $sql = Get-ChildItem $temporal -Filter '*.sql' | Select-Object -First 1

    Invoke-Mysql '' 'DROP DATABASE IF EXISTS facturacion_restore; CREATE DATABASE facturacion_restore CHARACTER SET utf8mb4;' | Out-Null
    # El archivo se pasa con "source" para no depender de la codificacion de la consola.
    $ruta = $sql.FullName -replace '\\', '/'
    Invoke-Mysql 'facturacion_restore' "source $ruta" | Out-Null

    $tablas = Invoke-Mysql 'facturacion_restore' 'SHOW TABLES'
    $diferencias = 0
    foreach ($t in $tablas) {
        $restaurada = [int](Invoke-Mysql 'facturacion_restore' "SELECT COUNT(*) FROM ``$t``")
        $real = [int](Invoke-Mysql 'facturacion' "SELECT COUNT(*) FROM ``$t``")
        # La base real puede haber crecido desde el respaldo, nunca encogido.
        if ($restaurada -gt $real) { $diferencias++; Write-Registro "ERROR tabla $t : respaldo $restaurada, real $real" }
    }
    if ($tablas.Count -eq 0) { throw 'El respaldo restaurado no tiene tablas' }
    if ($diferencias -gt 0) { throw "$diferencias tablas no cuadran" }
    Write-Registro "OK restaurado $($ultimo.Name): $($tablas.Count) tablas"
} catch {
    Write-Registro "ERROR restaurando $($ultimo.Name): $_"
    exit 1
} finally {
    Invoke-Mysql '' 'DROP DATABASE IF EXISTS facturacion_restore' | Out-Null
    Remove-Item -Recurse -Force $temporal -ErrorAction SilentlyContinue
}
