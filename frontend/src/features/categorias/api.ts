import { api } from '../../lib/api'
import type { Categoria, Pagina } from '../../lib/types'

export interface CategoriaEntrada {
  nombre: string
  descripcion?: string
  activo: boolean
  version?: number
}

export const listarCategorias = (q: string, page: number, soloActivas = false, size = 20) =>
  api<Pagina<Categoria>>('/categorias', { query: { q, page, size, soloActivas } })

export const crearCategoria = (d: CategoriaEntrada) => api<Categoria>('/categorias', { method: 'POST', body: d })

export const actualizarCategoria = (id: number, d: CategoriaEntrada) =>
  api<Categoria>(`/categorias/${id}`, { method: 'PUT', body: d })

export const eliminarCategoria = (id: number) => api<void>(`/categorias/${id}`, { method: 'DELETE' })
