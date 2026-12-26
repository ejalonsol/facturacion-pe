# Facturación e inventario (Perú)

Sistema web para un equipo: facturas y boletas, clientes y productos, compras, inventario con kardex
valorizado a costo promedio ponderado, cobros, pagos e informes. Multiempresa y con roles.

- **Backend:** Spring Boot 3 (Java 21), Spring Security con JWT, JPA, Flyway, MySQL 8.
- **Frontend:** React 18 + TypeScript + Vite + Tailwind CSS, TanStack Query, React Hook Form + Zod.

## Estado

El plan completo está en [docs/PLAN.md](docs/PLAN.md).

| Fase | Contenido | Estado |
|---|---|---|
| 1. Base | Login, usuarios, empresas, roles por empresa, empresa activa | Hecha |
| 2. Corrección técnica y despliegue | Capas web/aplicación/dominio/infra, ContextoUsuario, políticas, `@Version` y auditoría, ArchUnit, JaCoCo, ESLint, instalación en la oficina | Hecha |
| 3. Maestros | Categorías, productos con hasta 3 imágenes, clientes, proveedores, almacenes, series | Pendiente |
| 4. Ventas | Facturas, boletas, notas, cotizaciones, PDF, email | Pendiente |
| 5. Compras e inventario | Compras, movimientos, kardex 13.1, valorización, cierre mensual | Pendiente |
| 6. Cobros, pagos e informes | Cuentas por cobrar y pagar, registros 14.1 y 8.1, Excel | Pendiente |
| 7. Facturación electrónica | UBL 2.1, OSE/PSE, CDR, resumen diario, bajas | Pendiente |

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

## Pruebas y calidad

```powershell
cd backend
mvn test                                   # unitarias y reglas de arquitectura (ArchUnit)
mvn verify -Dexcluded.groups=none          # además integración contra facturacion_test y cobertura >= 80 %
                                           # en dominio y aplicación (informe: target/site/jacoco/index.html)

cd frontend
npm run verificar                          # typecheck + ESLint + Vitest
```

ArchUnit comprueba en cada `mvn test`: sin ciclos entre módulos, `web` no usa `infra`, el dominio no
depende de HTTP, un módulo solo usa la aplicación o el dominio de otro, entidades sin setters públicos y
ningún acceso estático al usuario actual (se inyecta `ContextoUsuario`). ESLint impide que los componentes
llamen a `api()` o `fetch`: las llamadas van en `features/<modulo>/api.ts` y `hooks.ts`.

## API

| Método | Ruta | Quién |
|---|---|---|
| POST | `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout` | Público |
| GET | `/api/auth/me` | Autenticado |
| POST | `/api/auth/cambiar-clave` | Autenticado |
| GET, POST | `/api/empresas` | Superadministrador |
| GET, PUT | `/api/empresas/{id}` | Superadministrador, o ADMIN con esa empresa activa |
| GET, POST | `/api/usuarios` | Superadministrador, o ADMIN (solo su empresa) |
| GET, PUT | `/api/usuarios/{id}` | Ídem |

Las ediciones (`PUT`) aceptan `version`, la que devolvió la lectura. Si otra persona guardó antes, la
respuesta es **409** y no se pierde su cambio.

## Estructura

Monolito modular: cada módulo tiene `web` (controladores y DTOs), `aplicacion` (casos de uso y
políticas de permisos), `dominio` (entidades con comportamiento, value objects, eventos) e `infra`
(repositorios y adaptadores).

```
backend/src/main/java/pe/facturacion/
  auth/      sesión: login, JWT, refresh tokens, filtro de seguridad
  empresa/   empresas; ConsultaEmpresas es su API para otros módulos
  usuario/   usuarios y roles por empresa; CuentaService es su API para la sesión
  common/    errores de dominio, Ruc, EntidadBase (versión y auditoría), ContextoUsuario, manejador de errores
backend/src/main/resources/db/migration/   migraciones Flyway
backend/src/test/java/pe/facturacion/arquitectura/   reglas ArchUnit
frontend/src/
  auth/      contexto de sesión
  lib/       cliente HTTP, tipos, validaciones
  components/ layout, tabla paginada, controles
  features/<modulo>/  api.ts (llamadas), hooks.ts (TanStack Query) y pantallas
deploy/      instalación en la PC de la oficina (ver deploy/LEEME.md)
docs/PLAN.md el plan del proyecto
```

## Instalación en la oficina y copias de seguridad

Ver [deploy/LEEME.md](deploy/LEEME.md): servicio de Windows, HTTPS con Caddy para la red local,
firewall, respaldo diario y prueba mensual de restauración.
