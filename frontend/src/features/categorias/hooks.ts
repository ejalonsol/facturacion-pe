import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Categoria } from '../../lib/types'
import { actualizarCategoria, crearCategoria, eliminarCategoria, listarCategorias, type CategoriaEntrada } from './api'

export const CLAVE_CATEGORIAS = 'categorias'

/** Categorías activas (hasta 100) para los selectores. */
export function useCategoriasActivas() {
  return useQuery({
    queryKey: [CLAVE_CATEGORIAS, 'activas'],
    queryFn: () => listarCategorias('', 0, true, 100),
    select: (p) => p.content,
  })
}

/** Todas las categorías, activas o no (hasta 100), para filtrar informes: una desactivada aún puede tener stock. */
export function useCategorias() {
  return useQuery({
    queryKey: [CLAVE_CATEGORIAS, 'todas'],
    queryFn: () => listarCategorias('', 0, false, 100),
    select: (p) => p.content,
  })
}

export function useGuardarCategoria(categoria: Categoria | null) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: CategoriaEntrada) =>
      categoria ? actualizarCategoria(categoria.id, { ...d, version: categoria.version }) : crearCategoria(d),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_CATEGORIAS] }),
  })
}

export function useEliminarCategoria() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (id: number) => eliminarCategoria(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_CATEGORIAS] }),
  })
}
