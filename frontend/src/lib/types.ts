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
}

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
  /** En soles y sin el IGV que da crédito fiscal. */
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
  filas: { producto: Ref; unidad: string | null; almacen: Ref; cantidad: number; costoPromedio: number; valor: number }[]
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
