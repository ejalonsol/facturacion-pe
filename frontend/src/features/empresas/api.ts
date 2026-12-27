import { api } from '../../lib/api'
import type { Empresa, Pagina } from '../../lib/types'

/** Datos que envía el formulario; version es la que se leyó al abrirlo (control de ediciones simultáneas). */
export interface EmpresaEntrada {
  ruc: string
  razonSocial: string
  nombreComercial?: string
  direccion?: string
  ubigeo?: string
  email?: string
  telefono?: string
  cuentaDetracciones?: string
  /** Sin valor, el backend usa 40 %. */
  margenVenta?: number
  /** Sin valor, 3 días. */
  diasEmisionAtrasada?: number
  activo: boolean
  version?: number
}

export const listarEmpresas = (q: string, page: number, size = 20) =>
  api<Pagina<Empresa>>('/empresas', { query: { q, page, size } })

export const obtenerEmpresa = (id: number) => api<Empresa>(`/empresas/${id}`)

export const crearEmpresa = (d: EmpresaEntrada) => api<Empresa>('/empresas', { method: 'POST', body: d })

export const actualizarEmpresa = (id: number, d: EmpresaEntrada) =>
  api<Empresa>(`/empresas/${id}`, { method: 'PUT', body: d })

const conLogo = (archivo: Blob, nombre: string) => {
  const f = new FormData()
  f.append('archivo', archivo, nombre)
  return f
}

export const subirLogo = (id: number, archivo: Blob, nombre: string) =>
  api<void>(`/empresas/${id}/logo`, { method: 'PUT', archivo: conLogo(archivo, nombre) })

/** El logo pide el token: se descarga como blob para mostrarlo. */
export const descargarLogo = (id: number) => api<Blob>(`/empresas/${id}/logo`, { respuesta: 'blob' })

export const quitarLogo = (id: number) => api<void>(`/empresas/${id}/logo`, { method: 'DELETE' })
