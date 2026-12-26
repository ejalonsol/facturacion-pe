import { api } from '../../lib/api'
import type { Sesion } from '../../lib/types'

export const iniciarSesion = (email: string, password: string) =>
  api<Sesion>('/auth/login', { method: 'POST', body: { email, password } })

export const cerrarSesion = () => api<void>('/auth/logout', { method: 'POST' })

export const sesionActual = () => api<Sesion>('/auth/me')

export const cambiarClave = (actual: string, nueva: string) =>
  api<void>('/auth/cambiar-clave', { method: 'POST', body: { actual, nueva } })
