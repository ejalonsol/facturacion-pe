import { api } from '../../lib/api'
import type { Pagina, TipoCambio } from '../../lib/types'

export interface TipoCambioEntrada {
  fecha: string
  compra: number
  venta: number
  version?: number
}

export const listarTiposCambio = (_q: string, page: number, size = 20) =>
  api<Pagina<TipoCambio>>('/tipos-cambio', { query: { page, size } })

export const crearTipoCambio = (d: TipoCambioEntrada) => api<TipoCambio>('/tipos-cambio', { method: 'POST', body: d })

export const actualizarTipoCambio = (id: number, d: TipoCambioEntrada) =>
  api<TipoCambio>(`/tipos-cambio/id/${id}`, { method: 'PUT', body: d })
