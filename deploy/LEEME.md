# Instalación en la PC

La aplicación es **local**: corre en una sola PC y se usa desde el navegador de esa misma PC.

```
Navegador ──http://localhost:8080──▶ facturacion.jar (127.0.0.1:8080) ──▶ MySQL (localhost:3306)
```

- **No es un servicio de Windows:** se abre con el acceso directo **Facturacion** del escritorio y se apaga al cerrar su ventana.
- **Nada se ve desde la red:** la aplicación solo escucha en `127.0.0.1`; no se abre ningún puerto en el firewall.
- **Respaldos automáticos al abrir:** la primera vez de cada día se hace un respaldo (se conservan 30 días) y una vez al mes se prueba restaurar el último.
- **No hace falta ser administrador** para instalar ni para usar.

## Requisitos (una sola vez)

1. **JDK 21** en `C:\Program Files\Java\jdk-21` (o indica otra ruta con `-Java` en `iniciar.ps1`), **MySQL 8.0** (servicio `MySQL80`), **Node 20+** y **Maven**.
2. Permiso para la prueba de restauración. En MySQL, como `root`:
   ```sql
   GRANT ALL PRIVILEGES ON facturacion_restore.* TO 'facturacion'@'localhost';
   ```
3. **MySQL no debe verse desde la red.** El instalador de MySQL suele crear las reglas de firewall «Port 3306» y «Port 33060» abiertas a todas las redes. Desactívalas (PowerShell como administrador) y usa una contraseña segura para `root`:
   ```powershell
   Disable-NetFirewallRule -DisplayName 'Port 3306', 'Port 33060'
   ```

## Instalar

En PowerShell, desde la carpeta del proyecto:

```powershell
powershell -ExecutionPolicy Bypass -File deploy\construir.ps1   # pruebas + frontend + jar
powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1    # copia a C:\facturacion y crea el acceso directo
```

Queda instalado en `C:\facturacion`:

| Carpeta | Contenido |
|---|---|
| `facturacion.jar` | API y frontend |
| `config\` | `application-local.yml` (contraseña de MySQL, secreto JWT) y credenciales del respaldo |
| `scripts\` | `iniciar.ps1` (lo usa el acceso directo), `respaldo.ps1`, `restaurar-prueba.ps1` |
| `logs\` | `facturacion.log` (un archivo por día, 30 días), `restauracion.log` y la salida de consola |
| `respaldos\` | `facturacion_AAAA-MM-DD_HHMM.sql.zip` |

## Usar

1. Doble clic en **Facturacion** del escritorio. Se abre una ventana minimizada y, cuando la aplicación está lista, el navegador en `http://localhost:8080`.
2. Mientras la uses, **no cierres esa ventana**. Cerrarla apaga la aplicación.
3. Si vuelves a hacer doble clic con la aplicación ya abierta, solo se abre otra pestaña del navegador.

## Actualizar a una versión nueva

Cierra la ventana de la aplicación y:

```powershell
git pull
powershell -ExecutionPolicy Bypass -File deploy\construir.ps1
powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1    # reemplaza el jar; conserva config, logs y respaldos
```

La versión anterior queda como `C:\facturacion\facturacion.anterior.jar`. Las migraciones de base de datos (Flyway) se aplican solas al abrir la aplicación; el respaldo del día se hace antes de arrancar.

## Comprobar que todo funciona

| Comprobación | Cómo |
|---|---|
| Abre | Doble clic en el acceso directo → el navegador muestra el login |
| Solo local | `netstat -ano \| findstr :8080` muestra `127.0.0.1:8080`, no `0.0.0.0` |
| Se apaga | Al cerrar la ventana, `http://localhost:8080` deja de responder |
| Respaldo | `C:\facturacion\respaldos` tiene un `.sql.zip` del día |
| Restauración | `C:\facturacion\logs\restauracion.log` tiene una línea `OK` de este mes |

## Restaurar de verdad (si se pierde la base)

Con la aplicación cerrada:

```powershell
Expand-Archive C:\facturacion\respaldos\facturacion_<fecha>.sql.zip C:\temp\restaurar
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p facturacion -e "source C:/temp/restaurar/facturacion_<fecha>.sql"
```

## Desinstalar

Cierra la aplicación, borra el acceso directo del escritorio y la carpeta `C:\facturacion` (guarda antes `respaldos\` si quieres conservar los datos).
