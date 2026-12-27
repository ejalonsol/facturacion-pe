# Plan: sistema de facturación e inventario (Perú)

## Contexto
Aplicación web **local** (se usa en el navegador de la misma PC donde corre), orientada a **Perú**: facturas, boletas y notas; clientes; productos con categorías e imágenes; proveedores y compras; inventario valorizado a costo promedio ponderado; cobros, pagos e informes. Funciona con **varias empresas y usuarios con roles**, genera PDF y envía por email. Se instala en una sola PC, sin servidor ni acceso por red: se abre con un acceso directo y se apaga al cerrar su ventana. Varias personas pueden usarla en esa PC, cada una con su usuario y rol. La facturación electrónica ante SUNAT (OSE/PSE) llega en la última fase, pero el modelo y los cálculos se diseñan desde ya para cumplirla (UBL 2.1, catálogos y reglas de redondeo de SUNAT), y así no haya que rehacerlos.

El proyecto debe aplicar de forma verificable **SOLID, YAGNI, KISS y DRY**, usar **patrones solo donde resuelven un problema concreto** y **evitar antipatrones**. Cada producto puede tener **hasta 3 imágenes en la base de datos (opcionales)** y pertenecer a **una categoría**.

**Estado:** fases 1 a 5 hechas (https://github.com/ejalonsol/facturacion-pe). La fase 2 corrigió las desviaciones de la fase 1 y dejó la instalación local en la PC (`deploy/`). La fase 3 trajo el sidebar con tema claro/oscuro y los maestros. La fase 4 trajo compras e inventario valorizado (va antes que ventas porque cada compra fija el precio de venta). La fase 5 trajo ventas: cotizaciones, facturas, boletas, notas, PDF y correo. La fase 6 trajo cobros, pagos, antigüedad de saldos, el resumen del día y los registros 14.1 y 8.1 en Excel. Siguiente: fase 7, facturación electrónica.

## Stack
- **Frontend:** React 18, TypeScript, Vite, Tailwind CSS (temas claro y oscuro con tokens en variables CSS), TanStack Query, React Router, React Hook Form y Zod.
- **Backend:** Spring Boot 3 (Java 21), Spring Web, Spring Data JPA (Hibernate 6), Spring Security con JWT (access y refresh rotado), Bean Validation, Flyway, OpenPDF, Spring Mail y springdoc-openapi.
- **Base de datos:** MySQL 8.0 local (servicio `MySQL80`). Esquema `facturacion` (`utf8mb4`, InnoDB); las pruebas usan `facturacion_test`.
- **Calidad:** ArchUnit, JaCoCo, ESLint (`typescript-eslint` y `react-hooks`), Vitest y Playwright.
- **Desarrollo:** `mvn spring-boot:run` en el puerto 8080 y `npm run dev` en el 5173 (proxy `/api`). Las credenciales van en `application-local.yml`, fuera de git.
- **Instalación local** (ver la sección Instalación): un único `java -jar` que sirve la API y el frontend en `http://localhost:8080`, abierto con un acceso directo del escritorio. Sin servicio de Windows, sin HTTPS ni puertos abiertos.

## Ingeniería de software

### Arquitectura
**Monolito modular organizado por funcionalidad:** `auth`, `empresa`, `usuario`, `catalogo` (categorías, productos, imágenes), `terceros` (clientes, proveedores), `ventas`, `compras`, `inventario`, `tesoreria`, `reportes`, `common`. Dentro de cada módulo, las dependencias van en un solo sentido:

```
web (controladores + DTO)  →  aplicacion (casos de uso, políticas)  →  dominio (entidades, value objects, reglas, puertos, eventos)
                                              ↓
                                   infra (repositorios, adaptadores PDF/correo/SUNAT)
```

- Un módulo usa a otro solo a través de su **servicio público** o de **eventos de dominio**, nunca de su repositorio.
- **Puertos** (interfaces del dominio) para las integraciones externas, con su **adaptador** en `infra`: `GeneradorPdf`, `EnviadorCorreo` y, en la fase 7, `EmisorElectronico`.
- **Decisión aceptada:** las entidades del dominio llevan anotaciones JPA. No se crea un segundo modelo solo para persistencia, porque duplicaría cada entidad sin ningún beneficio en este proyecto. El dominio sí queda libre de Spring Web y de los controladores.
- ArchUnit comprueba en cada `mvn test`:
  - no hay ciclos entre módulos;
  - `web` no usa `infra`;
  - el dominio no depende de `org.springframework.web`;
  - no se usan clases de contexto estáticas.

### SOLID aplicado
- **S, responsabilidad única:**
  - Los controladores solo traducen HTTP.
  - Los servicios orquestan casos de uso.
  - La autorización va en políticas (`PoliticaGestionUsuarios`, `PoliticaEmpresa`, una por módulo que la necesite).
  - Los cálculos van en clases puras: `CalculadoraComprobante`, `ValorizadorCostoPromedio`, `ValidadorImagen`.
- **O, abierto/cerrado:** el tipo de afectación del IGV (gravado, exonerado, inafecto, exportación, gratuito) se resuelve con **Strategy** (`ReglaAfectacionIgv`, una implementación por tipo). Añadir un tipo no toca la calculadora.
- **L, sustitución:**
  - Sin jerarquías de entidades más allá de la base técnica `EntidadBase`.
  - Las estrategias de IGV cumplen el mismo contrato y se prueban con el mismo conjunto de casos.
- **I, segregación de interfaces:** puertos pequeños y específicos; `GeneradorPdf` no envía correos.
- **D, inversión de dependencias:**
  - Todo se inyecta por constructor: `ContextoUsuario` (usuario y empresa actuales), `Clock` (fecha y hora, para poder probar) y los puertos.
  - Nada de estado estático ni de `new` de infraestructura dentro de la lógica.

### Patrones (solo donde resuelven algo)
| Patrón | Dónde | Por qué |
|---|---|---|
| Repository | Spring Data, uno por agregado | Acceso a datos aislado |
| DTO y mapper | Entrada y salida de cada API | No exponer entidades |
| Value Object | `Dinero` (monto y moneda), `Ruc`, `DocumentoIdentidad`, `SerieCorrelativo` | Evitar primitivos sueltos; las reglas viven en un solo sitio |
| Strategy | Afectación del IGV | Variantes de cálculo sin `if` encadenados |
| Ports & Adapters | PDF, correo y OSE/PSE | Cambiar de proveedor sin tocar el dominio |
| Observer (eventos de Spring) | `ComprobanteEmitido`, `ComprobanteAnulado`, `NotaCreditoEmitida`, `CompraRegistrada` → inventario y tesorería | Ventas no depende de inventario. Se usa `@EventListener` normal: es síncrono, va en la misma transacción y propaga el error a quien publicó el evento |
| Factory method | `ComprobanteVenta.emitir(...)`, `ComprobanteVenta.notaCredito(origen, saldo, motivo, ...)`, `notaDebito(...)`, `Cotizacion.crear(...)` | La creación válida queda dentro del agregado |
| Policy | Autorización por módulo | Saca los permisos de los servicios |

### YAGNI: fuera de alcance hasta que haga falta
- **Arquitectura:** sin microservicios, colas, CQRS ni event sourcing.
- **Abstracciones:** sin `BaseService<T>` ni `GenericRepository<T>`. No se crean interfaces con una sola implementación, salvo los puertos de integración.
- **Valorización:** solo costo promedio ponderado (no PEPS ni métodos configurables).
- **Catálogo:** categorías planas, sin subcategorías. Si hicieran falta, se añadiría `categoria_padre_id`.
- **Imágenes:** sin miniaturas en el servidor (el navegador reduce antes de subir) y sin almacenamiento externo.
- **Inventario:**
  - Sin lotes, fechas de vencimiento ni números de serie por unidad.
  - Sin conversión entre unidades de compra y de venta.
  - Sin reserva de stock.
- **Tributos:**
  - Sin percepciones, retenciones ni ICBPER.
  - Tipo de cambio ingresado a mano por día (sin conexión automática a SUNAT).
- **Rendimiento:** sin cachés hasta medir un problema.

DRY se aplica a reglas de negocio, no a código que solo se parece.

### Antipatrones que se evitan, y cómo
| Antipatrón | Medida |
|---|---|
| Modelo anémico | Las entidades protegen sus invariantes con métodos de negocio (`usuario.desactivar()`, `comprobante.emitir(correlativo, fecha)`, `producto.agregarImagen(...)`), no con setters públicos |
| God class | Un servicio por conjunto de casos de uso; políticas y calculadoras aparte. Se revisa cualquier clase de más de ~300 líneas |
| Service locator / estado estático | `ContextoUsuario` inyectado en lugar de `Current.user()` |
| Obsesión por primitivos | Value objects para dinero, RUC, documentos y series |
| `double` para dinero | `BigDecimal` dentro de `Dinero`, con las reglas de redondeo de la sección Reglas |
| Números y cadenas mágicas | Enums para los catálogos SUNAT: 01 (tipo de comprobante), 03 (unidad de medida), 06 (documento de identidad), 07 (afectación del IGV), 09 (motivo de nota de crédito), 12 (operación de inventario) y 54 (bienes y servicios sujetos a detracción) |
| Consultas N+1 | `join fetch` o `@EntityGraph` en los listados. Los BLOB de imágenes nunca se cargan en listados |
| Open session in view | Desactivado |
| Exponer entidades por la API | Solo DTOs |
| Pérdida silenciosa de cambios | `@Version` (bloqueo optimista) en toda entidad editable; un conflicto devuelve 409 |
| Fuga de datos entre empresas | `@TenantId` de Hibernate (ver Multiempresa) y una prueba que lo comprueba |
| Efectos externos dentro de la transacción | El correo se envía después del commit, nunca dentro de la transacción |
| Excepciones tragadas | Excepciones de dominio con tipo, un único manejador global y log de lo inesperado |
| Lógica de negocio en la vista | El frontend valida forma y muestra; las reglas viven en el backend |
| Copiar y pegar en el frontend | Hooks por módulo y componentes compartidos |

### Frontend
- Carpetas por funcionalidad. Cada módulo tiene `api.ts` (llamadas), `hooks.ts` (TanStack Query) y sus componentes; los componentes no llaman a `fetch` ni a `api()`.
- Esquemas Zod por formulario, alineados con los DTOs.
- Componentes de UI compartidos en `components/`.
- Las acciones que el rol del usuario no permite se ocultan, pero quien decide es el backend.

### Navegación: sidebar con todas las opciones
Un único sidebar lista todas las pantallas del sistema, agrupadas por módulo. Cada grupo se despliega y muestra sus opciones:

| Grupo | Opciones |
|---|---|
| Inicio | Resumen del día (dashboard) |
| Ventas | Comprobantes, Nueva factura o boleta, Notas de crédito y débito, Cotizaciones |
| Compras | Comprobantes de compra, Nueva compra |
| Inventario | Stock por almacén, Movimientos (entradas, salidas, ajustes, transferencias), Kardex, Valorización a una fecha, Cierre de período |
| Maestros | Clientes, Proveedores, Productos, Categorías, Almacenes, Series, Tipo de cambio |
| Cobros y pagos | Cuentas por cobrar, Cuentas por pagar, Cobros, Pagos |
| Informes | Registro de Ventas 14.1, Registro de Compras 8.1, Antigüedad de saldos |
| Administración | Empresa, Usuarios y, en la fase 7, Facturación electrónica |
| Abajo | Mi perfil, selector de tema, cerrar sesión |

- **Una sola fuente:** las opciones salen de una lista única de rutas (`navegacion.tsx`), con su icono, su fase y los roles que la ven según la matriz de permisos. El router y el sidebar usan la misma lista, así que no se duplican.
- **Por rol:** solo aparecen las opciones que el rol puede usar; un grupo sin opciones visibles no se muestra.
- **Lo que aún no existe:** se ve con la etiqueta «Próximamente» y su fase, sin enlace roto.
- **Estado:** marca la opción actual, abre su grupo al entrar y recuerda los grupos abiertos.
- **Pantallas pequeñas:** en móvil y tablet el sidebar se oculta y se abre con un botón de menú, como panel lateral sobre el contenido.
- **Contraído:** en escritorio se puede reducir a solo iconos, con el nombre como tooltip; la preferencia se guarda.
- **Accesible:** navegable con teclado (Tab, Enter, Escape para cerrar en móvil) y con `aria-expanded` y `aria-current`.

### Tema claro y oscuro
- **Selector** en el pie del sidebar con dos opciones, Claro y Oscuro.
- **Por defecto** sigue la preferencia del sistema operativo (`prefers-color-scheme`); en cuanto el usuario elige, se guarda en el navegador (`localStorage`) y se respeta en las siguientes visitas.
- **Tokens:** los colores semánticos actuales (`fondo`, `panel`, `panel-2`, `borde`, `texto`, `tenue`, `marca`, `aviso`, `peligro`, `info`) pasan a variables CSS con un valor por tema. Los componentes no cambian: siguen usando `bg-fondo`, `text-texto`, etc. Nada de colores fijos en los componentes; ESLint o una búsqueda en la revisión lo comprueba.
- **Sin parpadeo:** un script mínimo en `index.html` aplica el tema guardado antes de que cargue React.
- **Contraste:** ambos temas cumplen WCAG AA (4,5:1 en texto normal), incluidos los estados de foco, error y deshabilitado.
- **Fuera del tema:** los PDF y los correos de comprobantes se generan siempre en claro, porque se imprimen.

## Estructura del repositorio
```
facturacion-pe/
  backend/src/main/java/pe/facturacion/
    <modulo>/{web,aplicacion,dominio,infra}/
    common/        errores, paginación, EntidadBase, ContextoUsuario, Dinero, auditoría
  backend/src/main/resources/db/migration/     Flyway V1__..., V2__...
  backend/src/test/java/pe/facturacion/arquitectura/   reglas ArchUnit
  frontend/src/{lib,components,auth,features/<modulo>/{api.ts,hooks.ts,*.tsx}}
  docs/PLAN.md     este plan
  deploy/          construir, instalar, iniciar (acceso directo), respaldo y prueba de restauración
  README.md
```

## Modelo de datos

### Multiempresa
- Toda tabla de negocio lleva `empresa_id`, marcada con **`@TenantId`** de Hibernate 6. Un `CurrentTenantIdentifierResolver` la toma de `ContextoUsuario`.
- Hibernate rellena `empresa_id` al insertar y la filtra en cada consulta.
- Una prueba de integración pide por id un registro de otra empresa y debe recibir 404. Si en alguna ruta de carga `@TenantId` no filtrara, esa ruta usaría `findByIdAndEmpresaId`, y la prueba lo detecta.
- `usuario`, `empresa`, `usuario_empresa` y `refresh_token` son globales: no llevan `@TenantId`.

### Columnas comunes
- `creado_en` y `actualizado_en` (ya existen).
- `creado_por` y `actualizado_por`, con Spring Data Auditing y un `AuditorAware` que lee `ContextoUsuario`.
- `version` para el bloqueo optimista.

### Tablas
- **Seguridad (hecho):** `usuario`, `empresa`, `usuario_empresa`, `refresh_token`.
- **Empresa:** RUC, razón social, dirección fiscal, ubigeo, logo, cuenta de detracciones del Banco de la Nación, `margen_venta` (porcentaje para el precio de venta, 40 % por defecto) y `dias_emision_atrasada` (3 por defecto, de 0 a 30).
  - `empresa_logo`: JPEG o PNG de hasta 2 MB, para los PDF.
  - `serie`: tipo de comprobante, serie (F001/B001/FC01…) y correlativo actual.
  - `tipo_cambio`: fecha, compra y venta; se ingresa a mano.
- **Catálogo:**
  - `categoria`: nombre (único por empresa), descripción y `activo`.
  - `producto`:
    - `codigo` (único por empresa) y `descripcion`.
    - `categoria_id`, **opcional**.
    - Unidad de medida (catálogo 03) y afectación del IGV (catálogo 07).
    - **`precio_venta` con IGV incluido, que no se escribe en el maestro:** lo fija cada compra (ver Precio de venta). Es nulo mientras el producto no tenga compras. El valor unitario sin IGV se calcula a partir de él.
    - `controla_stock`, `stock_minimo`, `activo`.
    - Código de detracción (catálogo 54), opcional.
  - `producto_imagen`:
    - `producto_id` (FK con borrado en cascada).
    - `orden`: anulable, `UNIQUE(producto_id, orden)` y `CHECK (orden BETWEEN 1 AND 3)`. La 1 es la principal.
    - `nombre_archivo`, `tipo_mime`, `tamano_bytes`, `sha256` (para el `ETag`), `contenido MEDIUMBLOB` y `creado_en`.
- **Terceros:** `cliente` y `proveedor`, con tipo y número de documento (catálogo 06: RUC, DNI, CE o pasaporte), dirección y email.
- **Almacenes:** `almacen`.
- **Ventas:**
  - `cotizacion` y sus líneas: validez de hasta 90 días; VIGENTE, FACTURADA o ANULADA (vencida se calcula con la fecha).
  - `comprobante_venta`:
    - Tipo (01, 03, 07 u 08), serie y correlativo, fecha de emisión.
    - Moneda PEN/USD y tipo de cambio; contado, o crédito con cuotas.
    - Estado: EMITIDO o ANULADO. **Sin borradores:** la cotización hace de borrador, y así el número (`NOT NULL`, único por serie) solo existe en comprobantes emitidos.
    - Copia del cliente (documento, nombre, dirección, correo) al emitir: cambiar el maestro no altera lo emitido.
    - Motivo (catálogo 09 o 10), sustento y comprobante de referencia, en las notas.
    - Datos de detracción (código, porcentaje, monto y cuenta) y `monto_neto` (lo que paga el cliente).
    - Estado SUNAT: se añade en la fase 7.
  - `comprobante_venta_linea` (con `linea_origen` en las notas) y `comprobante_venta_cuota`.
  - `envio_correo`: comprobante, destinatario, estado, intentos y último error.
- **Compras:** `comprobante_compra` y sus líneas.
- **Inventario:**
  - `stock`: producto × almacén, con cantidad y costo promedio.
  - `movimiento_inventario`: operación (catálogo 12), cantidad, costo unitario, saldos posteriores y documento de origen.
  - `periodo_inventario`: año, mes, cerrado sí/no, quién lo cerró y cuándo.
- **Tesorería (fase 6):**
  - `comprobante_compra` gana `forma_pago` (contado o crédito) y `fecha_vencimiento` (hasta 365 días; al contado vence al emitir). Las compras anteriores quedaron al contado.
  - `cuenta`: una por comprobante (factura, boleta o nota de débito de venta; compra registrada), con tercero, moneda, importe (el neto de detracción en ventas), abonado y estado. `cuenta_vencimiento`: las cuotas, o una sola fecha.
  - `cuenta_abono`: cobros, pagos y notas de crédito aplicados. Cubren primero el vencimiento más antiguo; una nota de crédito puede dejar saldo a favor.
  - `operacion_tesoreria` (cobro o pago): fecha, medio de pago (catálogo 59: efectivo, depósito, transferencia, tarjetas, cheque, billetera digital), n.º de operación, total; `operacion_aplicacion`: lo aplicado a cada cuenta, todas del mismo tercero y moneda. Sin caja ni cuentas bancarias (YAGNI).

### Precisión numérica
| Dato | Tipo |
|---|---|
| Importes (líneas, totales, cobros) | `DECIMAL(14,2)` |
| Cantidades | `DECIMAL(14,4)` |
| Valor y precio unitario (SUNAT admite hasta 10 decimales) | `DECIMAL(20,10)` |
| Costos unitarios y costo promedio | `DECIMAL(18,6)` |

## Reglas de negocio

### Comprobantes
- **IGV 18 %**, calculado por línea con la estrategia de su afectación. Hoy es una sola tasa (`Igv.TASA`) para compras y ventas; `ReglaGravada` recibe la tasa, así que hacerla configurable por empresa no toca el cálculo. Se hará cuando una empresa lo necesite (YAGNI).
- **Redondeo, compatible con SUNAT y fijado desde la fase 5:**
  - El valor unitario se calcula a partir del precio con IGV, con 10 decimales: `valor_unitario = precio ÷ (1 + tasa)`.
  - Por cada línea: `importe = round2(cantidad × precio)`, `valor_venta = round2(cantidad × valor_unitario)` e `igv = importe − valor_venta`.
  - **Decisión de la fase 5:** el IGV es la diferencia, no `round2(valor_venta × tasa)`. Así el cliente paga exactamente el precio con IGV que ve, y la diferencia con `valor_venta × tasa` queda dentro de la tolerancia de ±1 sol de SUNAT. Ejemplo: 3 líneas de S/ 0,10 dan 0,08 + 0,02 cada una y suman 0,24 + 0,06 = 0,30.
  - Los totales son la suma de las líneas ya redondeadas, nunca un recálculo sobre el total.
  - Todo con `RoundingMode.HALF_UP`.
- **Cliente según el comprobante:**
  - Una factura exige un cliente con RUC válido.
  - Una boleta de más de S/ 700 (o su equivalente en USD) exige un documento de identidad del cliente.
  - Por debajo de ese importe, la boleta admite "cliente varios".
- **Correlativo** por serie, asignado al emitir con `SELECT ... FOR UPDATE` sobre la serie, en la misma transacción que la salida de stock: si la emisión falla, el número no se consume.
- **Fecha de emisión:**
  - No puede ser futura ni anterior a `dias_emision_atrasada` de la empresa (3 por defecto).
  - El plazo vigente de SUNAT se revisa y se fija en la fase 7.
- **Comprobante emitido:**
  - No se edita; se corrige con una nota de crédito o de débito.
  - "Anular" es distinto antes y después de la fase 7:
    - Antes de la fase 7 se permite anular internamente, con motivo y auditoría.
    - Desde la fase 7 se hace con una comunicación de baja o una nota de crédito, según SUNAT.
- **Notas de crédito (catálogo 09):** motivos 01, 02, 04, 05, 06, 07, 09 y 10, cada uno con su alcance:
  - **Total** (01 anulación, 02 error en el RUC, 06 devolución total): copia todas las líneas; se rechaza si el comprobante ya tiene notas de crédito.
  - **Por ítem** (07): cantidades de las líneas originales, hasta lo que queda por devolver, al precio del comprobante.
  - **Por importe** (descuentos, corrección, otros): sobre una línea original o un concepto libre cuya afectación exista en el comprobante.
  - Ninguna nota de crédito pasa de lo que queda por acreditar (total menos las notas vigentes).
  - 01, 06 y 07 reingresan stock al costo con que salió la venta original (promedio de sus salidas); los demás solo ajustan importes y saldo.
- **Notas de débito (catálogo 10):** 01 intereses, 02 aumento de valor y 03 penalidades; por importe, sin efecto en el stock.
- **Notas en general:** la serie empieza por la misma letra que el comprobante (F o B); la fecha no es anterior a la del comprobante; una nota no modifica otra nota; un comprobante anulado no admite notas.
- **Anulación interna:** se rechaza si el comprobante tiene notas vigentes (se anulan primero); retira sus movimientos de inventario y recalcula desde su fecha.
- **Detracción (SPOT):**
  - Solo en facturas, con un único código del catálogo 54 por comprobante.
  - Aplica si el total en soles supera el umbral del código (S/ 700; S/ 400 en transporte de carga, 027).
  - Monto = total en soles × porcentaje, redondeado a soles sin céntimos; exige la cuenta de detracciones de la empresa.
  - El PDF muestra la leyenda obligatoria y la cuenta del Banco de la Nación.
  - El neto a cobrar es el total menos la detracción (convertida a la moneda del comprobante); las cuotas deben sumar ese neto.

### Precio de venta
- **No se escribe en el maestro de productos.** Lo fija cada compra.
- **Regla:** precio de venta con IGV = precio unitario de compra con IGV × (1 + margen ÷ 100), redondeado a céntimos (`HALF_UP`).
  - El margen es de la empresa (`margen_venta`): 40 % por defecto, configurable en Mi empresa de 0 a 1000 %, con 2 decimales.
  - Ejemplo: comprado a S/ 118,00 con IGV y margen 40 %, se vende a S/ 165,20 con IGV.
- **Al registrar la compra:** se propone el precio calculado por cada línea y quien compra puede cambiarlo antes de confirmar; el precio que confirme queda en el producto.
- **Un producto sin compras no tiene precio** y no se puede vender. Por eso las compras (fase 4) van antes que las ventas (fase 5).
- **Implementado:** la regla (`PrecioVenta.desdeCompra`), `Producto.fijarPrecioVenta` y el margen de la empresa (fase 3); la propuesta editable en cada línea de compra (fase 4).
- En una compra en dólares, el precio propuesto se pasa a soles con el tipo de cambio venta del día.
- Anular una compra no devuelve el precio anterior: el precio queda como está y se cambia con la siguiente compra.

### Inventario
- **Costo promedio ponderado:**
  - Entrada: `nuevo_costo = (stock·costo + cantidad·costo_unitario) / (stock + cantidad)`.
  - Salida: al costo promedio vigente.
  - Cada movimiento guarda el saldo resultante.
  - Bloqueo de fila en `stock` para evitar carreras entre usuarios: se bloquean todas las filas afectadas, en orden fijo, **antes** de leer saldos, y la conexión usa `READ COMMITTED`. Con el `REPEATABLE READ` de MySQL, quien esperaba el bloqueo leía la foto del inicio de su transacción y perdía la salida de quien lo tenía (lo detectó la prueba de dos emisiones simultáneas de la fase 5).
- **Movimientos con fecha anterior:** recalculan los posteriores del mismo producto y almacén, solo dentro de un **período abierto**.
- **Cierre mensual:**
  - Un ADMIN o CONTADOR cierra el mes.
  - Desde ese momento no se aceptan movimientos con fecha de ese mes.
  - Reabrirlo solo puede hacerlo un ADMIN, y queda auditado.
  - Así el kardex ya declarado no cambia.
- **Stock negativo:** no se permite. Permitirlo por empresa queda pendiente hasta que una empresa lo necesite (YAGNI); hoy una salida o una anulación que lo dejaría negativo se rechaza con el producto, el almacén y la fecha.
- **Costo de una compra:** el precio unitario de compra con IGV, tal como se escribió, pasado a soles con el tipo de cambio; no se recalcula desde la base. Vale para facturas y boletas. **Decisión del usuario (fase 6):** antes, en una factura el costo era la base sin IGV ÷ cantidad, y el redondeo de la base lo desviaba del precio (27 × 0,71 daba 0,601852). El IGV de una factura sigue siendo crédito fiscal en el Registro de Compras 8.1; solo deja de restarse del costo. Los ingresos manuales de inventario también se valorizan con IGV.
- **Transferencias:** la mercadería sale del almacén de origen al costo promedio y entra al de destino con ese mismo costo. Si un movimiento con fecha anterior cambia ese costo, la entrada en el destino toma el nuevo y ese almacén se recalcula.
- **Anular** una compra, un ajuste o una transferencia retira sus movimientos y recalcula desde su fecha; se rechaza si deja stock negativo o cae en un mes cerrado.
- **Cierre:** los meses se cierran en orden (el primero, cualquiera hasta el actual) y solo se reabre el último cerrado, así «cerrado hasta» es siempre un mes.
- **Transacciones:** emitir una venta, registrar una compra o emitir una nota de crédito publica un evento. Inventario y tesorería lo procesan en la misma transacción, y si fallan, no se emite nada.

### Imágenes de producto
- **Opcionales y como máximo 3.** El dominio rechaza la cuarta (409); la base de datos lo garantiza aunque dos subidas lleguen a la vez.
- **Validación:**
  - Formatos JPEG, PNG o WebP, comprobados por la firma de bytes.
  - Máximo 2 MB cada una.
  - El navegador las reduce a 1600 px de lado máximo antes de subirlas.
- **Reordenar:** en una transacción, se ponen las afectadas a `orden = NULL` y luego se asignan los valores definitivos. Así no se incumplen el `UNIQUE` ni el `CHECK`.
- **Servirlas:** por su propio endpoint, con `ETag` (el `sha256`), `Cache-Control`, `Content-Type` fijo y `X-Content-Type-Options: nosniff`. Nunca van dentro del JSON del producto.

### Categorías
- Un producto tiene una o ninguna.
- Los listados se filtran por categoría.
- Una categoría con productos no se borra: se desactiva.

### Importación CSV de productos
- **En dos pasos:**
  1. Validación: un informe de errores por fila, sin guardar nada.
  2. Confirmación: importa todo en una sola transacción (todo o nada).
- Un código que ya existe se actualiza solo si el usuario lo elige.

### Correo
- Se envía **después del commit**, de forma asíncrona (`@TransactionalEventListener` y un ejecutor que propaga el usuario y la empresa), con el PDF adjunto, y se registra en `envio_correo`.
- El servidor de correo va en `spring.mail` de `application-local.yml`; sin él, el envío queda pendiente con el error y el PDF se descarga igual.
- Si falla, queda como pendiente con el error, y el usuario puede reenviarlo.

## Permisos por rol
El superadministrador puede todo en todas las empresas. ADMIN puede todo dentro de su empresa.

| Acción | VENDEDOR | ALMACEN | CONTADOR |
|---|---|---|---|
| Ver productos y precios | ✓ | ✓ | ✓ |
| Ver costos y valorización | — | ✓ | ✓ |
| Crear o editar productos, categorías e imágenes | — | ✓ | — |
| Crear o editar clientes | ✓ | — | ✓ |
| Crear o editar proveedores | — | ✓ | ✓ |
| Cotizar y emitir facturas y boletas | ✓ | — | — |
| Emitir notas de crédito o débito, y anular | — | — | ✓ |
| Registrar compras | — | ✓ | ✓ |
| Ajustes y transferencias de inventario | — | ✓ | — |
| Cerrar el período de inventario | — | — | ✓ |
| Registrar cobros y pagos | ✓ (cobros) | — | ✓ |
| Informes y registros SUNAT | — | — | ✓ |
| Series, empresa y usuarios | — | — | — |

## Fases y estimación
Las estimaciones son para una persona a tiempo completo.

1. **Base, hecha:** login con JWT y refresh rotado, usuarios, empresas, roles por empresa, empresa activa y tema oscuro.
2. **Corrección técnica e instalación local, hecha:**
   - `ContextoUsuario` inyectable en lugar de `auth/Current.java`, en `EmpresaService`, `UsuarioService` y `AuthService`.
   - `PoliticaGestionUsuarios` y `PoliticaEmpresa`, extraídas de los servicios.
   - `Usuario` y `Empresa` con métodos de negocio en lugar de setters públicos, y value object `Ruc` (reutiliza `DocumentoValidator`).
   - Migración `V2`: `version`, `creado_por` y `actualizado_por` en las tablas existentes, con `@Version` y auditoría.
   - Paquetes reorganizados en `web/aplicacion/dominio/infra`.
   - ArchUnit, JaCoCo y ESLint, con `npm run lint`.
   - Frontend: llamadas movidas a `features/<modulo>/api.ts` y `hooks.ts`.
   - Instalación local (ver la sección Instalación), para usarla y probarla desde el principio.
   - Las pruebas existentes siguen pasando sin cambios de comportamiento.
3. **Maestros, hecha:**
   - **Primero, la navegación y el tema:** sidebar con todas las opciones agrupadas y filtradas por rol, versión móvil y contraída, y selector de tema claro/oscuro (ver Frontend).
   - `@TenantId` con su prueba de aislamiento entre empresas. `findById` de Hibernate no aplica `@TenantId`, así que un repositorio base común (`RepositorioBase`) filtra la carga por id para todos los módulos.
   - Categorías.
   - Productos con hasta 3 imágenes (galería con subir, reordenar, elegir principal y borrar).
   - Importación CSV.
   - Clientes, proveedores, almacenes, series y tipo de cambio.
4. **Compras e inventario, hecha:**
   - Compras, entradas, salidas, ajustes y transferencias.
   - Precio de venta propuesto en cada línea de compra (precio de compra con IGV + margen de la empresa), editable antes de confirmar.
   - Stock por almacén.
   - Kardex valorizado (formato 13.1) y valorización a una fecha.
   - Cierre mensual.
5. **Ventas, hecha:**
   - Cotizaciones (convertibles en factura o boleta), facturas y boletas, notas de crédito y débito con motivos.
   - Solo se venden productos con precio (con al menos una compra).
   - IGV con Strategy, redondeo SUNAT, detracciones y venta al crédito con cuotas.
   - PDF con logo (`GeneradorPdf` con OpenPDF) y monto en letras.
   - Correo después del commit (`EnviadorCorreo`) con reenvío.
   - Anulación interna.
   - Logo y días de emisión atrasada en Mi empresa.
   - Corregido el bloqueo del motor de inventario (ver Inventario).
6. **Cobros, pagos e informes (~2 semanas):**
   - Cuentas por cobrar y pagar, con antigüedad de saldos.
   - Cobros y pagos parciales.
   - Dashboard.
   - Registro de Ventas (14.1) y de Compras (8.1); exportación a Excel.
   - **Hecha.** Decisiones:
     - Las cuentas las abren y anulan los eventos de ventas y compras, en la misma transacción.
     - Una venta o compra al contado puede registrarse ya cobrada o pagada (medio y n.º de operación): su cobro o pago queda marcado como «al contado» y se anula con el comprobante. Si hay otros cobros o pagos, el comprobante no se anula hasta anularlos.
     - Las cuentas se bloquean en orden de id antes de aplicar; un cobro no pasa del saldo ni tiene fecha futura o anterior a la emisión.
     - Antigüedad por vencimiento: por vencer, 1–30, 31–60, 61–90 y más de 90 días, por tercero y moneda.
     - Registros en soles (importe × tipo de cambio, `HALF_UP`); las notas de crédito restan y los anulados quedan con importes en cero. En compras, la base gravada de una factura es crédito fiscal; la boleta va como no gravada.
     - Excel con fastexcel (puerto `GeneradorHoja`), un archivo por mes: `RegistroVentas_{ruc}_{aaaamm}.xlsx`.
7. **Facturación electrónica SUNAT (~3–4 semanas):**
   - Adaptador de `EmisorElectronico` para un OSE/PSE.
   - UBL 2.1, CDR, resumen diario de boletas y comunicación de baja.
   - QR y hash en el PDF.
   - Plazos vigentes de SUNAT configurados.

## Instalación local (fase 2)
- **Aplicación local, no servicio:**
  - `deploy\instalar.ps1` (sin permisos de administrador) copia `facturacion.jar`, que incluye el frontend, a `C:\facturacion` y crea el acceso directo **Facturacion** en el escritorio.
  - El acceso directo ejecuta `iniciar.ps1`: arranca la aplicación en una ventana minimizada y abre el navegador en `http://localhost:8080`. Cerrar esa ventana apaga la aplicación. Si ya está abierta, solo abre el navegador.
- **Sin red:** la aplicación escucha solo en `127.0.0.1` y MySQL solo en `localhost`; no se abre ningún puerto en el firewall. Sin HTTPS: la cookie de sesión no se marca `secure` (`app.cookie.secure: false`), porque no sale de la PC.
- **Logs:** rotación diaria de los archivos de log y endpoint de salud (`/actuator/health`).
- **Respaldos, sin tareas programadas:**
  - Al abrir la aplicación por primera vez cada día, `mysqldump` antes de arrancar, conservando 30 días.
  - Una vez al mes, al abrir, restauración de prueba en el esquema `facturacion_restore`, con verificación de filas.
  - Las imágenes van dentro del respaldo (hasta 6 MB por producto).

## Seguridad y calidad
- **Autenticación y permisos:** BCrypt, JWT de vida corta, refresh token rotado y guardado como hash, bloqueo tras intentos fallidos y permisos por rol comprobados en el backend.
- **Auditoría:** `creado_por` y `actualizado_por` en todas las tablas, y log de emisiones, anulaciones, cierres y reaperturas de período.
- **Subida de imágenes:** límites de multipart `max-file-size: 2MB` y `max-request-size: 7MB`.
- **Definición de terminado de cada fase:**
  - Pruebas en verde: unitarias, de integración, ArchUnit, frontend y la ruta de extremo a extremo de la fase.
  - Lint sin errores.
  - JaCoCo de al menos el 80 % en `dominio` y `aplicacion`.
  - README actualizado.
  - Commit y push a GitHub.

## Verificación
- **Unitarias (JUnit 5):**
  - `CalculadoraComprobante`, con cada estrategia de IGV y casos de redondeo: por ejemplo, 3 líneas de S/ 0,10 con IGV, comprobando que los totales cuadran con la suma de las líneas.
  - `ValorizadorCostoPromedio`: comprar 10 a 5,00 y 10 a 7,00 da costo 6,00; vender 5 sale valorizado en 30,00.
  - Reglas de cliente: factura sin RUC rechazada; boleta de S/ 701 sin documento rechazada.
  - Detracción calculada, con su leyenda en el PDF.
  - `ValidadorImagen` rechaza un PDF renombrado a `.jpg` y un archivo de 3 MB.
  - `Producto.agregarImagen` falla con la cuarta.
  - Value objects `Dinero`, `Ruc` y `DocumentoIdentidad`.
- **Arquitectura (ArchUnit):** las reglas de la sección Arquitectura.
- **Integración contra `facturacion_test`:**
  - **Aislamiento:** un registro de la empresa B pedido por id desde la empresa A devuelve 404, y los listados no lo incluyen.
  - **Imágenes:**
    - Un producto sin imágenes y con categoría se crea.
    - Tras 3 imágenes, la cuarta devuelve 409.
    - Intercambiar las imágenes 1 y 2 funciona.
    - El listado no lee los BLOB.
  - **Conflictos de edición:** dos ediciones con la misma `version` hacen que la segunda reciba 409.
  - **Emisión:**
    - Emitir una venta descuenta stock en la misma transacción.
    - Un fallo en inventario impide la emisión.
    - Dos emisiones concurrentes no repiten correlativo.
  - **Notas de crédito:** una nota por devolución reingresa stock; una por descuento no lo hace.
  - **Cierre de período:** un movimiento con fecha en un mes cerrado se rechaza.
  - **Correo:** si falla, la emisión sigue confirmada y el envío queda pendiente.
  - **Importación CSV:** un CSV con un error no importa nada y lo informa por fila.
- **Frontend (Vitest):**
  - Formularios, galería (máximo 3, reordenar), acciones ocultas según el rol y la prueba de humo de `App`.
  - Sidebar: un VENDEDOR no ve Compras ni Administración; un ADMIN ve todo; las opciones pendientes muestran «Próximamente» y no navegan.
  - Tema: sin preferencia guardada sigue al sistema; al elegir Claro se guarda y se aplica la clase en `<html>`.
- **Visual:** cada pantalla revisada en los dos temas y en móvil, tablet y escritorio.
- **De extremo a extremo (Playwright):** login → categoría → producto con 2 imágenes → compra → factura → PDF → correo → kardex → cobro → saldo 0.
- **Despliegue:**
  - El acceso directo abre el login en `http://localhost:8080`; la aplicación solo escucha en `127.0.0.1`.
  - Al cerrar su ventana, la aplicación se apaga y libera el puerto.
  - Al abrir, se crea el respaldo del día y la restauración de prueba del mes queda en `OK`.
