import { api } from '../../lib/api'
import type { Compra, CompraFila, FormaPago, Pagina, ParametrosCompra, TipoCambio } from '../../lib/types'

export interface LineaCompraEntrada {
  productoId: number
  cantidad: number
  precioUnitario: number
  /** Sin valor: el servidor usa el propuesto con el margen de la empresa. */
  precioVenta?: number
}

export interface CompraEntrada {
  proveedorId: number
  tipoComprobante: string
  serie: string
  numero: number
  fechaEmision: string
  almacenId: number
  moneda: string
  observacion?: string
  lineas: LineaCompraEntrada[]
  formaPago: FormaPago
  /** Solo al crédito. */
  fechaVencimiento?: string
  /** Código del catálogo 59 si se pagó al registrarla (solo al contado). */
  pagoMedio?: string
  pagoNumeroOperacion?: string
}

export interface FiltroCompras {
  desde?: string
  hasta?: string
  estado?: string
}

export const parametrosCompra = () => api<ParametrosCompra>('/compras/parametros')

export const listarCompras = (q: string, page: number, f: FiltroCompras, size = 20) =>
  api<Pagina<CompraFila>>('/compras', { query: { q, page, size, ...f } })

export const obtenerCompra = (id: number) => api<Compra>(`/compras/${id}`)

export const registrarCompra = (d: CompraEntrada) => api<Compra>('/compras', { method: 'POST', body: d })

export const anularCompra = (id: number, motivo: string, version: number) =>
  api<Compra>(`/compras/${id}/anulacion`, { method: 'POST', body: { motivo, version } })

/** Tipo de cambio de un día; null si no está registrado. */
export const tipoCambioDelDia = (fecha: string) =>
  api<TipoCambio>(`/tipos-cambio/${fecha}`).catch((e: { status?: number }) => {
    if (e.status === 404) return null
    throw e
  })
