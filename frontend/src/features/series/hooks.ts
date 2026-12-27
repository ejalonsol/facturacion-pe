import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Serie } from '../../lib/types'
import { cambiarEstadoSerie, crearSerie, listarSeries, tiposComprobante, type SerieEntrada } from './api'

const CLAVE = ['series'] as const

export const useSeries = () => useQuery({ queryKey: CLAVE, queryFn: listarSeries })
export const useTiposComprobante = () =>
  useQuery({ queryKey: ['tipos-comprobante'], queryFn: tiposComprobante, staleTime: Infinity })

export function useCrearSerie() {
  const qc = useQueryClient()
  return useMutation({ mutationFn: (d: SerieEntrada) => crearSerie(d), onSuccess: () => qc.invalidateQueries({ queryKey: CLAVE }) })
}

export function useCambiarEstadoSerie() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ serie, activo }: { serie: Serie; activo: boolean }) => cambiarEstadoSerie(serie, activo),
    onSuccess: () => qc.invalidateQueries({ queryKey: CLAVE }),
  })
}
