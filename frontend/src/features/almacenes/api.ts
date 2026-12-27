import { api } from '../../lib/api'
import type { Almacen, Pagina } from '../../lib/types'

export interface AlmacenEntrada {
  codigo: string
  nombre: string
  direccion?: string
  activo: boolean
  version?: number
}

export const listarAlmacenes = (q: string, page: number, size = 20) =>
  api<Pagina<Almacen>>('/almacenes', { query: { q, page, size } })

export const crearAlmacen = (d: AlmacenEntrada) => api<Almacen>('/almacenes', { method: 'POST', body: d })

export const actualizarAlmacen = (id: number, d: AlmacenEntrada) =>
  api<Almacen>(`/almacenes/${id}`, { method: 'PUT', body: d })
