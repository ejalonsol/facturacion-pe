import { api } from '../../lib/api'
import type { Opcion, Serie } from '../../lib/types'

export interface SerieEntrada {
  tipoComprobante: string
  serie: string
  /** Último número ya usado fuera del sistema; el siguiente comprobante será este + 1. */
  ultimoCorrelativo: number
}

export const listarSeries = () => api<Serie[]>('/series')
export const tiposComprobante = () => api<Opcion[]>('/series/tipos-comprobante')
export const crearSerie = (d: SerieEntrada) => api<Serie>('/series', { method: 'POST', body: d })
export const cambiarEstadoSerie = (s: Serie, activo: boolean) =>
  api<Serie>(`/series/${s.id}/estado`, { method: 'PUT', body: { activo, version: s.version } })
