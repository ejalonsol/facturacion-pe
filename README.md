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
| 2. Corrección técnica e instalación local | Capas web/aplicación/dominio/infra, ContextoUsuario, políticas, `@Version` y auditoría, ArchUnit, JaCoCo, ESLint, instalación local con acceso directo | Hecha |
| 3. Maestros | Sidebar con todas las opciones y tema claro/oscuro, aislamiento por empresa (`@TenantId`), categorías, productos con hasta 3 imágenes e importación CSV, clientes, proveedores, almacenes, series, tipo de cambio | Hecha |
| 4. Compras e inventario | Compras (fijan el precio de venta), ajustes, transferencias, stock por almacén, kardex 13.1, valorización a una fecha, cierre mensual | Hecha |
| 5. Ventas | Cotizaciones, facturas y boletas (contado o crédito en cuotas, detracciones), notas de crédito y débito, PDF con logo, envío por correo, anulación interna | Hecha |
| 6. Cobros, pagos e informes | Compras al crédito con vencimiento, cuentas por cobrar y pagar, cobros y pagos parciales (medio de pago y n.º de operación), antigüedad de saldos, resumen del día, registros 14.1 y 8.1 en Excel | Hecha |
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
- Opcional, `spring.mail`: el servidor SMTP para enviar los comprobantes por correo (hay un ejemplo
  comentado en `application-local.example.yml`). Sin él, el PDF se descarga igual.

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
| Almacén | Compras, inventario, productos, categorías, proveedores y almacenes |
| Contador | Comprobantes, clientes, proveedores, tipo de cambio, cobros, pagos e informes |

El precio de venta no se escribe en el producto: lo fija cada compra con el precio de compra con IGV más
el margen de la empresa (40 % por defecto, en Mi empresa), y se puede cambiar al comprar.

El inventario se valoriza a costo promedio ponderado por producto y almacén. Para empezar, registra el
stock que ya tienes como un ajuste «16 · Saldo inicial» con su costo. Un movimiento con fecha anterior
recalcula los saldos siguientes; un mes cerrado (Inventario › Cierre de período) ya no admite movimientos.
El costo de cada compra es su precio unitario con IGV (en soles), en facturas y boletas.
Ventas ve las cantidades en stock, pero no los costos.

Solo se venden productos con precio, es decir, con al menos una compra. El vendedor emite facturas,
boletas y cotizaciones; el contador emite las notas de crédito y débito y anula. El número de cada
comprobante se asigna al emitir, y la mercadería sale del almacén en esa misma transacción: si algo falla,
no se emite nada ni se consume el número. Un comprobante emitido no se edita: se corrige con una nota. En
Mi empresa se sube el logo de los PDF y se fija cuántos días atrás se admite como fecha de emisión.

Todos los roles consultan los maestros; las series solo las configura el administrador. El sidebar
muestra solo lo que el rol puede usar, y las pantallas de fases futuras aparecen como «Próximamente».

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
llamen a `api()` o `fetch` (las llamadas van en `features/<modulo>/api.ts` y `hooks.ts`) y que usen colores
fijos: solo los tokens del tema, para que el claro y el oscuro funcionen siempre.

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
| GET, POST · GET, PUT, DELETE `/{id}` | `/api/categorias` | Ver: todos · editar: ALMACEN |
| GET, POST · GET, PUT `/{id}` · GET `/catalogos` | `/api/productos` | Ver: todos · editar: ALMACEN |
| POST · GET, DELETE `/{imagenId}` · PUT `/orden` | `/api/productos/{id}/imagenes` | Ídem (multipart, parte `archivo`; la imagen se sirve con `ETag`) |
| POST `/validar` · POST `?actualizarExistentes=` | `/api/productos/importacion` | ALMACEN (CSV; todo o nada) |
| GET, POST · GET, PUT `/{id}` | `/api/clientes` | Ver: todos · editar: VENDEDOR, CONTADOR |
| GET, POST · GET, PUT `/{id}` | `/api/proveedores` | Ver: todos · editar: ALMACEN, CONTADOR |
| GET, POST · GET, PUT `/{id}` | `/api/almacenes` | Ver: todos · editar: ALMACEN |
| GET, POST · PUT `/{id}/estado` | `/api/series` | Ver: todos · editar: ADMIN |
| GET, POST · GET `/{fecha}` · PUT `/id/{id}` | `/api/tipos-cambio` | Ver: todos · editar: CONTADOR |
| PUT, GET, DELETE | `/api/empresas/{id}/logo` | ADMIN (multipart, parte `archivo`; JPEG o PNG) |
| GET | `/api/ventas/parametros` | VENDEDOR, CONTADOR |
| GET, POST · GET `/{id}` | `/api/ventas/comprobantes` | Ver: VENDEDOR, CONTADOR · emitir: VENDEDOR |
| POST `/{id}/anulacion` | `/api/ventas/comprobantes` | CONTADOR |
| GET `/{id}/pdf` · GET, POST `/{id}/envios` | `/api/ventas/comprobantes` | VENDEDOR, CONTADOR (el envío responde 202: sale después del commit) |
| GET `/{id}/disponible` · POST `/api/ventas/notas` | `/api/ventas/comprobantes` | CONTADOR |
| GET, POST · GET `/{id}`, `/{id}/pdf` · POST `/{id}/anulacion` | `/api/ventas/cotizaciones` | VENDEDOR |
| GET `/parametros` · GET `/cuentas?tipo=COBRAR\|PAGAR` · GET `/cuentas/{id}` · GET `/antiguedad?tipo&corte` | `/api/tesoreria` | Por cobrar: VENDEDOR, CONTADOR · por pagar: CONTADOR |
| GET, POST `/operaciones` · GET `/operaciones/{id}` · POST `/operaciones/{id}/anulacion` | `/api/tesoreria` | Cobros: VENDEDOR, CONTADOR · pagos: CONTADOR |
| GET `/resumen` | `/api/reportes` | Autenticado (cada rol recibe solo lo suyo) |
| GET `/registro-ventas`, `/registro-compras` (`?periodo=AAAA-MM`; `/excel` descarga el .xlsx) | `/api/reportes` | CONTADOR |

El superadministrador y el ADMIN de la empresa pueden todo. Todos los datos de negocio están aislados por
empresa: un registro de otra empresa responde **404**.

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
             (empresa/ también tiene series y tipo de cambio)
  catalogo/  categorías, productos, imágenes (validadas por firma de bytes) e importación CSV
  terceros/  clientes y proveedores
  compras/   comprobantes de compra; publica CompraRegistrada y CompraAnulada
  inventario/ almacenes, stock, kardex a costo promedio (MotorInventario), ajustes, transferencias y cierre mensual;
             escucha los eventos de compras y ventas en la misma transacción
  ventas/    cotizaciones, facturas, boletas y notas; IGV por estrategia (ReglaAfectacionIgv), detracciones,
             PDF (puerto GeneradorPdf, adaptador OpenPDF) y correo después del commit (puerto EnviadorCorreo, SMTP)
  tesoreria/ cuentas por cobrar y pagar (una por comprobante, abiertas por los eventos de ventas y compras),
             cobros y pagos aplicados a varias cuentas, antigüedad de saldos
  reportes/  resumen del día, Registro de Ventas 14.1 y de Compras 8.1 (puerto GeneradorHoja, adaptador fastexcel)
  common/    errores de dominio, Ruc, DocumentoIdentidad, catálogos SUNAT, EntidadBase y EntidadDeEmpresa
             (@TenantId), RepositorioBase (findById filtrado por empresa), ContextoUsuario, manejador de errores
backend/src/main/resources/db/migration/   migraciones Flyway
backend/src/test/java/pe/facturacion/arquitectura/   reglas ArchUnit
frontend/src/
  auth/      contexto de sesión
  navegacion.tsx  única lista de pantallas: de ella salen el sidebar y las rutas
  lib/       cliente HTTP, tipos, validaciones, tema claro/oscuro, formatos
  components/ layout, sidebar, tabla paginada, pantalla de maestro, controles
  features/<modulo>/  api.ts (llamadas), hooks.ts (TanStack Query) y pantallas
deploy/      instalación local en la PC (ver deploy/LEEME.md)
docs/PLAN.md el plan del proyecto
```

## Instalación local y copias de seguridad

Ver [deploy/LEEME.md](deploy/LEEME.md): la aplicación se instala en `C:\facturacion` sin permisos de
administrador y se abre con el acceso directo **Facturacion** del escritorio (`http://localhost:8080`, solo
desde esa PC). Al abrirla se hace el respaldo del día y, una vez al mes, una prueba de restauración.
