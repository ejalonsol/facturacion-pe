import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { Almacen } from '../../lib/types'
import { actualizarAlmacen, crearAlmacen, type AlmacenEntrada } from './api'

export const CLAVE_ALMACENES = 'almacenes'

export function useGuardarAlmacen(almacen: Almacen | null) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: AlmacenEntrada) =>
      almacen ? actualizarAlmacen(almacen.id, { ...d, version: almacen.version }) : crearAlmacen(d),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_ALMACENES] }),
  })
}
