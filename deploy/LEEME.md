# Instalación en la PC de la oficina

La aplicación corre en una PC de la oficina y el equipo entra desde sus computadoras por la red local:

```
PC del equipo ──HTTPS 443──▶ Caddy ──▶ facturacion.jar (127.0.0.1:8080) ──▶ MySQL (localhost:3306)
```

- **Servicios de Windows** (arrancan solos con la PC): `facturacion` (la aplicación) y `facturacion-https` (Caddy).
- **Firewall:** solo se abre el puerto 443 en redes privadas. La aplicación y MySQL no se ven desde fuera.
- **Respaldos:** cada día a las 23:00, se conservan 30 días. El día 1 de cada mes se prueba restaurar el último.

## Requisitos (una sola vez)

1. **JDK 21** en `C:\Program Files\Java\jdk-21` (o indica otra ruta con `-Java`), **MySQL 8.0** (servicio `MySQL80`), **Node 20+** y **Maven**.
2. Descarga estos dos programas y déjalos en `deploy\bin\` (esta carpeta no se sube a git):
   - **WinSW** `WinSW-x64.exe` desde https://github.com/winsw/winsw/releases → guárdalo como `deploy\bin\winsw.exe`.
   - **Caddy** para Windows amd64 desde https://caddyserver.com/download → guárdalo como `deploy\bin\caddy.exe`.
3. Permiso para la prueba de restauración. En MySQL, como `root`:
   ```sql
   GRANT ALL PRIVILEGES ON facturacion_restore.* TO 'facturacion'@'localhost';
   ```
4. La red de la oficina debe estar marcada como **privada** en Windows (Configuración › Red › Propiedades).
5. **MySQL no debe verse desde la red.** El instalador de MySQL suele crear las reglas de firewall «Port 3306» y «Port 33060» abiertas a todas las redes. La aplicación se conecta a MySQL desde la propia PC, así que desactívalas (como administrador):
   ```powershell
   Disable-NetFirewallRule -DisplayName 'Port 3306', 'Port 33060'
   ```
   Y usa una contraseña segura para `root`.

## Instalar

En PowerShell **como administrador**, desde la carpeta del proyecto:

```powershell
powershell -ExecutionPolicy Bypass -File deploy\construir.ps1   # pruebas + frontend + jar
powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1    # servicios, HTTPS, firewall, tareas
```

Queda instalado en `C:\facturacion`:

| Carpeta | Contenido |
|---|---|
| `facturacion.jar` | API y frontend |
| `config\` | `application-local.yml` (contraseña de MySQL, secreto JWT) y credenciales del respaldo. Solo administradores |
| `logs\` | `facturacion.log` (un archivo por día, 30 días) y `restauracion.log` |
| `respaldos\` | `facturacion_AAAA-MM-DD_HHMM.sql.zip` |
| `caddy-datos\` | Autoridad certificadora interna de Caddy |

## Que cada PC del equipo confíe en el certificado

Caddy crea su propio certificado (`tls internal`). Copia
`C:\facturacion\caddy-datos\caddy\pki\authorities\local\root.crt` a cada PC del equipo y, en cada una:
doble clic › **Instalar certificado** › **Equipo local** › **Colocar en: Entidades de certificación raíz de confianza**.

Después, el equipo entra por `https://<nombre-de-la-PC>` (lo muestra `instalar.ps1` al terminar).

## Actualizar a una versión nueva

```powershell
git pull
powershell -ExecutionPolicy Bypass -File deploy\construir.ps1
powershell -ExecutionPolicy Bypass -File deploy\instalar.ps1    # detecta la instalación y solo cambia el jar
```

La versión anterior queda como `C:\facturacion\facturacion.anterior.jar`. Las migraciones de base de
datos (Flyway) se aplican solas al arrancar; haz un respaldo manual antes de actualizar:

```powershell
powershell -ExecutionPolicy Bypass -File C:\facturacion\scripts\respaldo.ps1
```

## Comprobar que todo funciona

| Comprobación | Cómo |
|---|---|
| La aplicación responde | En la PC de la oficina: `Invoke-RestMethod http://127.0.0.1:8080/actuator/health` → `UP` |
| HTTPS sin avisos | Desde otra PC: `https://<nombre-de-la-PC>` abre el login sin aviso de certificado |
| Arranca sola | Reinicia la PC; sin iniciar sesión en Windows, la dirección anterior vuelve a responder |
| Respaldo | `C:\facturacion\respaldos` tiene un `.sql.zip` del día |
| Restauración | Ejecuta `C:\facturacion\scripts\restaurar-prueba.ps1` y revisa `logs\restauracion.log` → `OK` |

## Restaurar de verdad (si se pierde la base)

```powershell
Stop-Service facturacion-https, facturacion
Expand-Archive C:\facturacion\respaldos\facturacion_<fecha>.sql.zip C:\temp\restaurar
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p facturacion -e "source C:/temp/restaurar/facturacion_<fecha>.sql"
Start-Service facturacion, facturacion-https
```

## Desinstalar

```powershell
Stop-Service facturacion-https, facturacion
C:\facturacion\facturacion-https.exe uninstall
C:\facturacion\facturacion.exe uninstall
Remove-NetFirewallRule -DisplayName 'Facturacion HTTPS'
schtasks /Delete /F /TN 'Facturacion - respaldo diario'
schtasks /Delete /F /TN 'Facturacion - prueba de restauracion'
```
