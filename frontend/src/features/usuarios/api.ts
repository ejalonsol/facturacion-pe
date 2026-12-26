import { api } from '../../lib/api'
import type { Pagina, Rol, Usuario } from '../../lib/types'

export interface UsuarioEntrada {
  nombre: string
  email: string
  password: string | null
  activo: boolean
  superadmin?: boolean
  accesos: { empresaId: number; rol: Rol }[]
  version?: number
}

export const listarUsuarios = (q: string, page: number, size = 20) =>
  api<Pagina<Usuario>>('/usuarios', { query: { q, page, size } })

export const crearUsuario = (d: UsuarioEntrada) => api<Usuario>('/usuarios', { method: 'POST', body: d })

export const actualizarUsuario = (id: number, d: UsuarioEntrada) =>
  api<Usuario>(`/usuarios/${id}`, { method: 'PUT', body: d })
