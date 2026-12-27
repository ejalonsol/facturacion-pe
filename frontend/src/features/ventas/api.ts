import { api } from '../../lib/api'
import type {
  ComprobanteVenta, ComprobanteVentaFila, Cotizacion, CotizacionFila, DisponibleNota, EnvioCorreo, Pagina, ParametrosVenta,
} from '../../lib/types'

export interface LineaVentaEntrada {
  productoId: number
  cantidad: number
  /** Con IGV, en la moneda del comprobante. Sin valor: el precio de venta del producto. */
  precioUnitario?: number
}

export interface VentaEntrada {
  tipoComprobante: '01' | '03'
  serie: string
  fechaEmision: string
  clienteId?: number
  /** Solo en una boleta sin cliente del maestro. */
  clienteNombre?: string
  moneda: string
  almacenId?: number
  formaPago: 'CONTADO' | 'CREDITO'
  cuotas?: { monto: number; fechaVencimiento: string }[]
  observacion?: string
  cotizacionId?: number
  lineas: LineaVentaEntrada[]
  enviarA?: string
  /** Código del catálogo 59 si se cobró al emitirla (solo al contado). */
  cobroMedio?: string
  cobroNumeroOperacion?: string
}

export interface LineaNotaEntrada {
  /** La línea del comprobante que se devuelve o ajusta. Sin ella, un concepto libre. */
  lineaOrigen?: number
  descripcion?: string
  afectacion?: string
  cantidad: number
  precioUnitario?: number
}

export interface NotaEntrada {
  comprobanteId: number
  tipoComprobante: '07' | '08'
  serie: string
  fechaEmision: string
  motivo: string
  sustento: string
  lineas: LineaNotaEntrada[]
  enviarA?: string
}

export interface CotizacionEntrada {
  fecha?: string
  validaHasta?: string
  clienteId?: number
  clienteNombre?: string
  moneda: string
  observacion?: string
  lineas: LineaVentaEntrada[]
}

export interface FiltroComprobantes {
  tipo?: string
  /** true: solo notas; false: solo facturas y boletas. */
  notas?: boolean
  estado?: string
  desde?: string
  hasta?: string
}

export const parametrosVenta = () => api<ParametrosVenta>('/ventas/parametros')

export const listarComprobantes = (q: string, page: number, f: FiltroComprobantes, size = 20) =>
  api<Pagina<ComprobanteVentaFila>>('/ventas/comprobantes', { query: { q, page, size, ...f } })

export const obtenerComprobante = (id: number) => api<ComprobanteVenta>(`/ventas/comprobantes/${id}`)

export const emitirVenta = (d: VentaEntrada) => api<ComprobanteVenta>('/ventas/comprobantes', { method: 'POST', body: d })

export const anularComprobante = (id: number, motivo: string, version: number) =>
  api<ComprobanteVenta>(`/ventas/comprobantes/${id}/anulacion`, { method: 'POST', body: { motivo, version } })

export const pdfComprobante = (id: number) => api<Blob>(`/ventas/comprobantes/${id}/pdf`, { respuesta: 'blob' })

export const enviosDe = (id: number) => api<EnvioCorreo[]>(`/ventas/comprobantes/${id}/envios`)

export const enviarComprobante = (id: number, destinatario: string) =>
  api<EnvioCorreo>(`/ventas/comprobantes/${id}/envios`, { method: 'POST', body: { destinatario } })

export const disponibleParaNota = (id: number) => api<DisponibleNota>(`/ventas/comprobantes/${id}/disponible`)

export const emitirNota = (d: NotaEntrada) => api<ComprobanteVenta>('/ventas/notas', { method: 'POST', body: d })

export const listarCotizaciones = (q: string, page: number, f: { estado?: string; desde?: string; hasta?: string }, size = 20) =>
  api<Pagina<CotizacionFila>>('/ventas/cotizaciones', { query: { q, page, size, ...f } })

export const obtenerCotizacion = (id: number) => api<Cotizacion>(`/ventas/cotizaciones/${id}`)

export const crearCotizacion = (d: CotizacionEntrada) => api<Cotizacion>('/ventas/cotizaciones', { method: 'POST', body: d })

export const anularCotizacion = (id: number, version: number) =>
  api<Cotizacion>(`/ventas/cotizaciones/${id}/anulacion`, { method: 'POST', body: { version } })

export const pdfCotizacion = (id: number) => api<Blob>(`/ventas/cotizaciones/${id}/pdf`, { respuesta: 'blob' })
