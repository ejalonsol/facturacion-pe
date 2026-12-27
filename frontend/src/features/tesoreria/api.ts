import { api } from '../../lib/api'
import type { Antiguedad, Cuenta, CuentaFila, Operacion, OperacionFila, Pagina, ParametrosTesoreria, TipoCuenta, TipoOperacion } from '../../lib/types'

export interface OperacionEntrada {
  tipo: TipoOperacion
  fecha: string
  medio: string
  numeroOperacion?: string
  observacion?: string
  aplicaciones: { cuentaId: number; monto: number }[]
}

export interface FiltroCuentas {
  /** Solo las del cliente o proveedor con ese documento. */
  documento?: string
  moneda?: string
  /** false: también las pagadas y anuladas. */
  pendientes?: boolean
}

export interface FiltroOperaciones {
  estado?: string
  desde?: string
  hasta?: string
}

export const parametrosTesoreria = () => api<ParametrosTesoreria>('/tesoreria/parametros')

export const listarCuentas = (tipo: TipoCuenta, q: string, page: number, f: FiltroCuentas = {}, size = 20) =>
  api<Pagina<CuentaFila>>('/tesoreria/cuentas', { query: { tipo, q, page, size, ...f } })

export const obtenerCuenta = (id: number) => api<Cuenta>(`/tesoreria/cuentas/${id}`)

export const antiguedad = (tipo: TipoCuenta, corte?: string) =>
  api<Antiguedad>('/tesoreria/antiguedad', { query: { tipo, corte } })

export const listarOperaciones = (tipo: TipoOperacion, q: string, page: number, f: FiltroOperaciones = {}, size = 20) =>
  api<Pagina<OperacionFila>>('/tesoreria/operaciones', { query: { tipo, q, page, size, ...f } })

export const obtenerOperacion = (id: number) => api<Operacion>(`/tesoreria/operaciones/${id}`)

export const registrarOperacion = (d: OperacionEntrada) =>
  api<Operacion>('/tesoreria/operaciones', { method: 'POST', body: d })

export const anularOperacion = (id: number, motivo: string, version: number) =>
  api<Operacion>(`/tesoreria/operaciones/${id}/anulacion`, { method: 'POST', body: { motivo, version } })
