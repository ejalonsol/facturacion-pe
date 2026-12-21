# Facturación e inventario (Perú)

Sistema web para un equipo: facturas y boletas, clientes y productos, compras, inventario con kardex
valorizado a costo promedio ponderado, cobros, pagos e informes. Multiempresa y con roles.

- **Backend:** Spring Boot 3 (Java 21), Spring Security con JWT, JPA, Flyway, MySQL 8.
- **Frontend:** React 18 + TypeScript + Vite + Tailwind CSS, TanStack Query, React Hook Form + Zod.

## Estado

| Fase | Contenido | Estado |
|---|---|---|
| 1. Base | Login, usuarios, empresas, roles por empresa, empresa activa | Hecha |
| 2. Maestros | Clientes, proveedores, productos, categorías, almacenes, series | Pendiente |
| 3. Ventas | Facturas, boletas, notas, cotizaciones, PDF, email | Pendiente |
| 4. Compras e inventario | Compras, movimientos, kardex 13.1, valorización | Pendiente |
| 5. Cobros, pagos e informes | Cuentas por cobrar y pagar, registros 14.1 y 8.1, Excel | Pendiente |
| 6. Facturación electrónica | UBL 2.1, OSE/PSE, CDR, resumen diario, bajas | Pendiente |

## Puesta en marcha (Windows, sin Docker)

Requisitos: Java 21, Maven, Node 20 o superior y MySQL 8 en marcha.

### 1. Base de datos

En MySQL Workbench, con el usuario `root` (cambia la contraseña):

```sql
CREATE DATABASE facturacion CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE facturacion_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'facturacion'@'localhost' IDENTIFIED BY 'cambia_esta_clave';
GRANT ALL PRIVILEGES ON facturacion.* TO 'facturacion'@'localhost';
GRANT ALL PRIVILEGES ON facturacion_test.* TO 'facturacion'@'localhost';
```

Las tablas las crea Flyway al arrancar el backend (`backend/src/main/resources/db/migration`).

### 2. Configuración local

Edita `backend/src/main/resources/application-local.yml` (si no existe, cópialo de
`application-local.example.yml`) y rellena:

- `db.password`: la contraseña del usuario `facturacion`.
- `app.jwt.secret`: una cadena aleatoria de 32 caracteres o más.
- `app.bootstrap.admin-email` y `admin-password`: el primer superadministrador, que se crea
  solo si la base no tiene usuarios. Al entrar por primera vez se te pedirá cambiar la contraseña.

Ese archivo está en `.gitignore`.

### 3. Arrancar

```powershell
# Terminal 1: API en http://localhost:8080 (documentación en /swagger-ui.html)
cd backend
mvn spring-boot:run

# Terminal 2: interfaz en http://localhost:5173
cd frontend
npm install
npm run dev
```

Abre http://localhost:5173 y entra con el administrador inicial. Crea una empresa en
**Empresas** y después los usuarios de tu equipo en **Usuarios**.

## Roles

| Rol | Puede |
|---|---|
| Superadministrador | Crear empresas y gestionar todos los usuarios; entra a todas las empresas como administrador |
| Administrador | Todo dentro de su empresa, incluida la gestión de sus usuarios y los datos de la empresa |
| Vendedor | Ventas, cotizaciones y clientes |
| Almacén | Compras, inventario y productos |
| Contador | Comprobantes, cobros, pagos e informes |

Un usuario puede tener un rol distinto en cada empresa. La empresa activa se elige arriba a la
derecha y viaja en cada petición en la cabecera `X-Empresa-Id`.

## Sesiones

- El access token (JWT, 15 min) solo se guarda en memoria del navegador.
- El refresh token (7 días) va en una cookie `httpOnly`, `SameSite=Strict`, limitada a `/api/auth`,
  y se guarda en la base solo como hash SHA-256. Se rota en cada uso; si alguien reutiliza uno
  ya usado, se cierran todas las sesiones de ese usuario.
- Tras 5 intentos fallidos, el email queda bloqueado 5 minutos.

## Pruebas

```powershell
cd backend
mvn test                              # unitarias
mvn test -Dexcluded.groups=none       # también la de integración contra facturacion_test (se borra y recrea)

cd frontend
npm test
npm run typecheck
```

## API (fase 1)

| Método | Ruta | Quién |
|---|---|---|
| POST | `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout` | Público |
| GET | `/api/auth/me` | Autenticado |
| POST | `/api/auth/cambiar-clave` | Autenticado |
| GET, POST | `/api/empresas` | Superadministrador |
| GET, PUT | `/api/empresas/{id}` | Superadministrador, o ADMIN con esa empresa activa |
| GET, POST | `/api/usuarios` | Superadministrador, o ADMIN (solo su empresa) |
| GET, PUT | `/api/usuarios/{id}` | Ídem |

## Estructura

```
backend/src/main/java/pe/facturacion/
  auth/      login, JWT, refresh tokens, filtro de seguridad, empresa activa
  empresa/   empresas
  usuario/   usuarios y roles por empresa
  common/    errores, paginación, validación de RUC/DNI
backend/src/main/resources/db/migration/   migraciones Flyway
frontend/src/
  auth/      contexto de sesión
  lib/       cliente de API, tipos, validaciones
  components/ layout, tabla paginada, controles
  features/  una carpeta por módulo
```

## Copias de seguridad

Programa una tarea de Windows diaria con, por ejemplo:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -u facturacion -p --single-transaction facturacion > "D:\respaldos\facturacion-$(Get-Date -Format yyyyMMdd).sql"
```
