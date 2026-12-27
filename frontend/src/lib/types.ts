export type Rol = 'ADMIN' | 'VENDEDOR' | 'ALMACEN' | 'CONTADOR'

export const ROLES: { valor: Rol; nombre: string; descripcion: string }[] = [
  { valor: 'ADMIN', nombre: 'Administrador', descripcion: 'Todo, incluida la gestión de usuarios' },
  { valor: 'VENDEDOR', nombre: 'Vendedor', descripcion: 'Ventas, cotizaciones y clientes' },
  { valor: 'ALMACEN', nombre: 'Almacén', descripcion: 'Compras, inventario y productos' },
  { valor: 'CONTADOR', nombre: 'Contador', descripcion: 'Comprobantes, cobros, pagos e informes' },
]

export const nombreRol = (r: Rol) => ROLES.find((x) => x.valor === r)?.nombre ?? r

export interface UsuarioSesion {
  id: number
  nombre: string
  email: string
  superadmin: boolean
  debeCambiarClave: boolean
}

export interface EmpresaAcceso {
  id: number
  ruc: string
  razonSocial: string
  nombreComercial: string | null
  rol: Rol
}

export interface Sesion {
  accessToken: string | null
  expiraEnSegundos: number
  usuario: UsuarioSesion
  empresas: EmpresaAcceso[]
}

export interface Pagina<T> {
  content: T[]
  totalElements: number
  page: number
  size: number
  totalPages: number
}

export interface Empresa {
  id: number
  ruc: string
  razonSocial: string
  nombreComercial: string | null
  direccion: string | null
  ubigeo: string | null
  email: string | null
  telefono: string | null
  cuentaDetracciones: string | null
  /** Porcentaje sobre el precio de compra con IGV para proponer el precio de venta. */
  margenVenta: number
  /** Días hacia atrás que se admite como fecha de emisión de una venta (0 a 30). */
  diasEmisionAtrasada: number
  tieneLogo: boolean
  activo: boolean
  creadoEn: string
  version: number
}

export interface Acceso {
  empresaId: number
  ruc?: string
  razonSocial?: string
  rol: Rol
}

export interface Usuario {
  id: number
  nombre: string
  email: string
  superadmin: boolean
  activo: boolean
  debeCambiarClave: boolean
  ultimoAcceso: string | null
  accesos: Acceso[]
  version: number
}

/** Valor de un catálogo de SUNAT: código oficial y nombre. */
export interface Opcion {
  codigo: string
  descripcion: string
}

export interface Categoria {
  id: number
  nombre: string
  descripcion: string | null
  activo: boolean
  creadoEn: string
  version: number
}

export interface ImagenProducto {
  id: number
  orden: number
  nombreArchivo: string
  tipoMime: string
  tamanoBytes: number
  sha256: string
}

/** Fila del listado de productos: sin imágenes, solo el id de la principal. */
export interface ProductoFila {
  id: number
  codigo: string
  descripcion: string
  categoria: { id: number; nombre: string } | null
  unidad: Opcion
  afectacion: Opcion
  /** Con IGV. null mientras no tenga compras. */
  precioVenta: number | null
  controlaStock: boolean
  activo: boolean
  imagenPrincipalId: number | null
  /** Catálogo 54, si el producto o servicio está sujeto a detracción. */
  detraccion: Opcion | null
}

export interface Producto {
  id: number
  codigo: string
  descripcion: string
  categoria: { id: number; nombre: string } | null
  unidad: string
  afectacion: string
  /** Con IGV incluido. Lo fija cada compra; null mientras no tenga compras. */
  precioVenta: number | null
  controlaStock: boolean
  stockMinimo: number | null
  detraccion: string | null
  activo: boolean
  imagenes: ImagenProducto[]
  creadoEn: string
  version: number
}

export interface CatalogosProducto {
  unidades: Opcion[]
  afectaciones: Opcion[]
  detracciones: Opcion[]
  columnasCsv: string[]
}

export interface ResultadoImportacion {
  filas: number
  nuevos: number
  existentes: number
  categoriasNuevas: string[]
  errores: { fila: number; mensaje: string }[]
  importados: number
}

/** Cliente o proveedor. tipoDocumento es el código del catálogo 06 (1 DNI, 4 CE, 6 RUC, 7 pasaporte). */
export interface Tercero {
  id: number
  tipoDocumento: string
  numeroDocumento: string
  nombre: string
  direccion: string | null
  email: string | null
  telefono: string | null
  activo: boolean
  creadoEn: string
  version: number
}

export interface Almacen {
  id: number
  codigo: string
  nombre: string
  direccion: string | null
  activo: boolean
  creadoEn: string
  version: number
}

export interface Serie {
  id: number
  tipoComprobante: string
  tipoDescripcion: string
  serie: string
  /** Último número usado. */
  correlativo: number
  activo: boolean
  version: number
}

export interface TipoCambio {
  id: number
  fecha: string
  compra: number
  venta: number
  version: number
}

// --- Compras ---------------------------------------------------------------

export interface ParametrosCompra {
  /** Margen de la empresa en %, para proponer el precio de venta. */
  margenVenta: number
  tasaIgv: number
  tiposComprobante: Opcion[]
  monedas: Opcion[]
  /** Catálogo 59: cómo se pagó, si se pagó al registrarla. */
  mediosPago: Opcion[]
}

export type FormaPago = 'CONTADO' | 'CREDITO'

export interface CompraFila {
  id: number
  fechaEmision: string
  tipoComprobante: string
  tipoDescripcion: string
  referencia: string
  proveedorDocumento: string
  proveedorNombre: string
  moneda: string
  total: number
  estado: 'REGISTRADA' | 'ANULADA'
  formaPago: FormaPago
  fechaVencimiento: string
}

export interface CompraLinea {
  numero: number
  productoId: number
  codigo: string
  descripcion: string
  cantidad: number
  /** Con IGV, en la moneda del comprobante. */
  precioUnitario: number
  importe: number
  base: number
  igv: number
  /** En soles: el precio de compra con IGV. */
  costoUnitario: number
  /** El que quedó en el producto, con IGV y en soles. */
  precioVenta: number
  controlaStock: boolean
}

export interface Compra {
  id: number
  proveedorId: number
  proveedorDocumento: string
  proveedorNombre: string
  tipoComprobante: string
  tipoDescripcion: string
  serie: string
  numero: number
  referencia: string
  fechaEmision: string
  almacenId: number
  moneda: string
  tipoCambio: number
  totalBase: number
  totalIgv: number
  total: number
  observacion: string | null
  estado: 'REGISTRADA' | 'ANULADA'
  motivoAnulacion: string | null
  lineas: CompraLinea[]
  creadoEn: string
  version: number
  formaPago: FormaPago
  fechaVencimiento: string
}

// --- Inventario ------------------------------------------------------------

export interface Ref {
  id: number
  codigo: string
  descripcion: string
}

export interface StockFila {
  id: number
  producto: Ref
  unidad: string | null
  almacen: Ref
  cantidad: number
  stockMinimo: number | null
  bajoMinimo: boolean
  /** null para quien no ve costos. */
  costoPromedio: number | null
  valor: number | null
}

export type Sentido = 'ENTRADA' | 'SALIDA'

export interface MovimientoFila {
  id: number
  fecha: string
  producto: Ref
  almacen: Ref
  operacion: string
  operacionDescripcion: string
  sentido: Sentido
  cantidad: number
  costoUnitario: number
  valor: number
  saldoCantidad: number
  saldoCostoPromedio: number
  saldoValor: number
  origen: 'COMPRA' | 'AJUSTE' | 'TRANSFERENCIA' | 'VENTA'
  origenId: number
  referencia: string
  anulado: boolean
}

export interface Importe {
  cantidad: number
  costoUnitario: number | null
  total: number
}

export interface FilaKardex {
  fecha: string
  referencia: string
  operacion: string
  operacionDescripcion: string
  entrada: Importe | null
  salida: Importe | null
  saldo: Importe
}

export interface Kardex {
  producto: Ref
  unidad: string
  almacen: Ref
  desde: string
  hasta: string
  saldoInicial: Importe
  filas: FilaKardex[]
  totalEntradas: Importe
  totalSalidas: Importe
  saldoFinal: Importe
}

export interface Valorizacion {
  fecha: string
  almacen: Ref | null
  filas: { producto: Ref; unidad: string | null; categoria: string | null; almacen: Ref; cantidad: number; costoPromedio: number; valor: number }[]
  total: number
}

export interface OperacionAjuste {
  codigo: string
  descripcion: string
  sentidos: Sentido[]
}

export interface DocumentoInventario {
  id: number
  tipo: 'AJUSTE' | 'TRANSFERENCIA'
  referencia: string
  fecha: string
  almacenId: number
  almacenDestinoId: number | null
  operacion: string
  operacionDescripcion: string
  sentido: Sentido
  observacion: string | null
  anulado: boolean
  motivoAnulacion: string | null
  /** Solo en el detalle. */
  lineas: { numero: number; productoId: number; codigo: string; descripcion: string; cantidad: number; costoUnitario: number | null }[] | null
  version: number
}

export interface EstadoPeriodos {
  /** 'AAAA-MM' del último mes cerrado. */
  cerradoHasta: string | null
  siguienteACerrar: string
  historial: { mes: string; cerrado: boolean; cerradoEn: string | null; reabiertoEn: string | null }[]
}

// --- Ventas ----------------------------------------------------------------------------

/** Catálogo 01: '01' factura, '03' boleta, '07' nota de crédito, '08' nota de débito. */
export type TipoVenta = '01' | '03' | '07' | '08'

export interface SerieVenta {
  tipoComprobante: TipoVenta
  serie: string
  /** El número que tomará el siguiente comprobante (se asigna al emitir). */
  siguiente: number
}

export interface MotivoCredito extends Opcion {
  /** TOTAL: copia todo el comprobante; ITEM: devuelve líneas; IMPORTE: ajusta importes. */
  alcance: 'TOTAL' | 'ITEM' | 'IMPORTE'
  devuelveStock: boolean
}

export interface TasaDetraccion extends Opcion {
  porcentaje: number
  /** En soles: aplica cuando el total lo supera. */
  umbral: number
}

export interface ParametrosVenta {
  tasaIgv: number
  umbralBoletaSinDocumento: number
  diasEmisionAtrasada: number
  hoy: string
  series: SerieVenta[]
  correoConfigurado: boolean
  cuentaDetracciones: boolean
  monedas: Opcion[]
  afectaciones: Opcion[]
  motivosCredito: MotivoCredito[]
  motivosDebito: Opcion[]
  detracciones: TasaDetraccion[]
  mediosPago: Opcion[]
}

export interface ClienteVenta {
  id: number | null
  tipoDocumento: string | null
  tipoDocumentoDescripcion: string | null
  documento: string | null
  nombre: string
  direccion: string | null
  email: string | null
}

export interface TotalesVenta {
  opGravadas: number
  opExoneradas: number
  opInafectas: number
  opExportacion: number
  igv: number
  total: number
}

export interface LineaVenta {
  numero: number
  lineaOrigen: number | null
  productoId: number | null
  codigo: string | null
  descripcion: string
  unidad: string
  afectacion: string
  cantidad: number
  precioUnitario: number
  valorUnitario: number
  valorVenta: number
  igv: number
  importe: number
}

export interface ComprobanteVentaFila {
  id: number
  tipoComprobante: TipoVenta
  tipoDescripcion: string
  serie: string
  numero: number
  referencia: string
  fechaEmision: string
  clienteDocumento: string | null
  clienteNombre: string
  moneda: string
  total: number
  montoNeto: number
  estado: 'EMITIDO' | 'ANULADO'
  esNota: boolean
  referenciaId: number | null
  motivo: string | null
}

export interface ComprobanteVenta {
  id: number
  tipoComprobante: TipoVenta
  tipoDescripcion: string
  serie: string
  numero: number
  referencia: string
  fechaEmision: string
  cliente: ClienteVenta
  moneda: string
  tipoCambio: number
  almacenId: number | null
  formaPago: 'CONTADO' | 'CREDITO'
  totales: TotalesVenta
  detraccion: { codigo: string; descripcion: string; porcentaje: number; monto: number; cuenta: string } | null
  /** Lo que paga el cliente: el total menos la detracción. */
  montoNeto: number
  lineas: LineaVenta[]
  cuotas: { numero: number; monto: number; fechaVencimiento: string }[]
  /** En una nota, el comprobante que modifica. */
  documentoModificado: ComprobanteVentaFila | null
  motivo: string | null
  sustento: string | null
  /** En una factura o boleta, sus notas. */
  notas: ComprobanteVentaFila[]
  cotizacionId: number | null
  observacion: string | null
  estado: 'EMITIDO' | 'ANULADO'
  motivoAnulacion: string | null
  anuladoEn: string | null
  creadoEn: string
  version: number
}

export interface EnvioCorreo {
  id: number
  destinatario: string
  estado: 'PENDIENTE' | 'ENVIADO'
  intentos: number
  ultimoError: string | null
  enviadoEn: string | null
  creadoEn: string
}

/** Lo que aún admite notas de crédito un comprobante. */
export interface DisponibleNota {
  comprobante: ComprobanteVentaFila
  total: number
  acreditado: number
  porAcreditar: number
  lineas: {
    numero: number
    codigo: string | null
    descripcion: string
    unidad: string
    afectacion: string
    cantidad: number
    devuelto: number
    porDevolver: number
    precioUnitario: number
    controlaStock: boolean
  }[]
}

export type EstadoCotizacion = 'VIGENTE' | 'FACTURADA' | 'ANULADA' | 'VENCIDA'

export interface CotizacionFila {
  id: number
  referencia: string
  fecha: string
  validaHasta: string
  clienteDocumento: string | null
  clienteNombre: string
  moneda: string
  total: number
  estado: EstadoCotizacion
  comprobanteId: number | null
}

export interface Cotizacion {
  id: number
  referencia: string
  fecha: string
  validaHasta: string
  cliente: ClienteVenta
  moneda: string
  totales: TotalesVenta
  lineas: LineaVenta[]
  observacion: string | null
  estado: EstadoCotizacion
  comprobanteId: number | null
  creadoEn: string
  version: number
}

// --- Cobros y pagos ---------------------------------------------------------

export type TipoCuenta = 'COBRAR' | 'PAGAR'
export type TipoOperacion = 'COBRO' | 'PAGO'

export interface ParametrosTesoreria {
  hoy: string
  mediosPago: Opcion[]
}

export interface CuentaFila {
  id: number
  tipo: TipoCuenta
  tipoComprobante: string
  referencia: string
  terceroDocumento: string | null
  terceroNombre: string
  moneda: string
  fechaEmision: string
  /** El primer vencimiento con algo pendiente; si está pagada, el último. */
  vencimiento: string
  diasVencido: number
  importe: number
  abonado: number
  /** Negativo: saldo a favor del cliente (por una nota de crédito). */
  saldo: number
  estado: 'VIGENTE' | 'ANULADA'
}

export interface Cuenta {
  cuenta: CuentaFila
  vencimientos: { numero: number; fecha: string; monto: number; pendiente: number }[]
  abonos: { tipo: 'COBRO' | 'PAGO' | 'NOTA_CREDITO'; origenId: number; fecha: string; monto: number }[]
  operaciones: OperacionFila[]
}

export interface OperacionFila {
  id: number
  tipo: TipoOperacion
  fecha: string
  terceroDocumento: string | null
  terceroNombre: string
  moneda: string
  medio: string
  medioDescripcion: string
  numeroOperacion: string | null
  total: number
  estado: 'VIGENTE' | 'ANULADA'
  /** Registrado al emitir la venta o registrar la compra al contado. */
  inmediata: boolean
  comprobantes: string
}

export interface Operacion {
  operacion: OperacionFila
  observacion: string | null
  motivoAnulacion: string | null
  aplicaciones: { numero: number; cuentaId: number; referencia: string; monto: number }[]
  creadoEn: string
  version: number
}

export interface Tramos {
  porVencer: number
  d1a30: number
  d31a60: number
  d61a90: number
  mas90: number
  vencido: number
  total: number
}

export interface Antiguedad {
  corte: string
  filas: { documento: string | null; nombre: string; moneda: string; comprobantes: number; diasMaximoVencido: number; tramos: Tramos }[]
  totales: { moneda: string; tramos: Tramos }[]
}

// --- Informes ---------------------------------------------------------------

export interface FilaRegistroVentas {
  correlativo: number
  fechaEmision: string
  fechaVencimiento: string | null
  tipo: string
  serie: string
  numero: number
  tipoDocumento: string
  documento: string
  cliente: string
  exportacion: number
  baseGravada: number
  exonerada: number
  inafecta: number
  igv: number
  total: number
  moneda: string
  tipoCambio: number
  referenciaFecha: string | null
  referenciaTipo: string | null
  referenciaSerie: string | null
  referenciaNumero: number | null
  estado: 'EMITIDO' | 'ANULADO'
}

export interface RegistroVentas {
  periodo: string
  filas: FilaRegistroVentas[]
  totales: { exportacion: number; baseGravada: number; exonerada: number; inafecta: number; igv: number; total: number }
}

export interface FilaRegistroCompras {
  correlativo: number
  fechaEmision: string
  fechaVencimiento: string
  tipo: string
  serie: string
  numero: number
  tipoDocumento: string
  documento: string
  proveedor: string
  baseGravada: number
  igv: number
  noGravada: number
  total: number
  moneda: string
  tipoCambio: number
}

export interface RegistroCompras {
  periodo: string
  filas: FilaRegistroCompras[]
  totales: { baseGravada: number; igv: number; noGravada: number; total: number }
}

export interface Monto {
  moneda: string
  monto: number
  cantidad: number
}

export interface Cartera {
  pendiente: { moneda: string; total: number; vencido: number }[]
  principales: { documento: string | null; nombre: string; moneda: string; vencido: number; total: number; diasMaximoVencido: number }[]
}

/** Cada sección es null si el rol no la puede ver. */
export interface Resumen {
  hoy: string
  ventasHoy: Monto[] | null
  ventasMes: Monto[] | null
  cobrosHoy: Monto[] | null
  porCobrar: Cartera | null
  pagosHoy: Monto[] | null
  porPagar: Cartera | null
}
