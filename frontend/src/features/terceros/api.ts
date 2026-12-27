import { api } from '../../lib/api'
import type { Opcion, Pagina, Tercero } from '../../lib/types'

/** Clientes y proveedores comparten forma; cambia la ruta. */
export type TipoTercero = 'clientes' | 'proveedores'

export interface TerceroEntrada {
  tipoDocumento: string
  numeroDocumento: string
  nombre: string
  direccion?: string
  email?: string
  telefono?: string
  activo: boolean
  version?: number
}

export const listarTerceros = (tipo: TipoTercero, q: string, page: number, size = 20) =>
  api<Pagina<Tercero>>(`/${tipo}`, { query: { q, page, size } })

export const crearTercero = (tipo: TipoTercero, d: TerceroEntrada) =>
  api<Tercero>(`/${tipo}`, { method: 'POST', body: d })

export const actualizarTercero = (tipo: TipoTercero, id: number, d: TerceroEntrada) =>
  api<Tercero>(`/${tipo}/${id}`, { method: 'PUT', body: d })

export const tiposDocumento = () => api<Opcion[]>('/clientes/tipos-documento')
