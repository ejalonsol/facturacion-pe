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
  activo: boolean
  version?: number
}

export const listarEmpresas = (q: string, page: number, size = 20) =>
  api<Pagina<Empresa>>('/empresas', { query: { q, page, size } })

export const obtenerEmpresa = (id: number) => api<Empresa>(`/empresas/${id}`)

export const crearEmpresa = (d: EmpresaEntrada) => api<Empresa>('/empresas', { method: 'POST', body: d })

export const actualizarEmpresa = (id: number, d: EmpresaEntrada) =>
  api<Empresa>(`/empresas/${id}`, { method: 'PUT', body: d })
