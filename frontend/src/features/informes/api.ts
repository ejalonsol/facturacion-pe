import { api } from '../../lib/api'
import type { RegistroCompras, RegistroVentas, Resumen } from '../../lib/types'

export type Registro = 'ventas' | 'compras'

export const resumen = () => api<Resumen>('/reportes/resumen')

/** @param periodo AAAA-MM */
export const registroVentas = (periodo: string) => api<RegistroVentas>('/reportes/registro-ventas', { query: { periodo } })

export const registroCompras = (periodo: string) => api<RegistroCompras>('/reportes/registro-compras', { query: { periodo } })

export const excelRegistro = (registro: Registro, periodo: string) =>
  api<Blob>(`/reportes/registro-${registro}/excel`, { query: { periodo }, respuesta: 'blob' })
