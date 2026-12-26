# Respaldo diario de la base "facturacion" con mysqldump. Conserva los ultimos 30 dias.
# Lo ejecuta la tarea programada "Facturacion - respaldo diario" que crea instalar.ps1.
param(
    [string]$Instalacion = 'C:\facturacion',
    [int]$Dias = 30
)
$ErrorActionPreference = 'Stop'
$mysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
$credenciales = Join-Path $Instalacion 'config\mysql-respaldo.cnf'
$destino = Join-Path $Instalacion 'respaldos'
New-Item -ItemType Directory -Force $destino | Out-Null

$fecha = Get-Date -Format 'yyyy-MM-dd_HHmm'
$sql = Join-Path $destino "facturacion_$fecha.sql"

# --single-transaction: copia consistente sin bloquear a los usuarios (InnoDB).
& "$mysqlBin\mysqldump.exe" "--defaults-extra-file=$credenciales" --single-transaction --routines --triggers `
    --no-tablespaces --default-character-set=utf8mb4 --hex-blob --result-file="$sql" facturacion
if ($LASTEXITCODE -ne 0) { throw "mysqldump termino con codigo $LASTEXITCODE" }

Compress-Archive -Path $sql -DestinationPath "$sql.zip" -Force
Remove-Item $sql

Get-ChildItem $destino -Filter 'facturacion_*.sql.zip' |
    Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$Dias) } |
    Remove-Item

Write-Output "Respaldo creado: $sql.zip"
