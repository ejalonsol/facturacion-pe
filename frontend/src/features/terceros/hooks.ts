import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Tercero } from '../../lib/types'
import { actualizarTercero, crearTercero, tiposDocumento, type TerceroEntrada, type TipoTercero } from './api'

export function useTiposDocumento() {
  return useQuery({ queryKey: ['tipos-documento'], queryFn: tiposDocumento, staleTime: Infinity })
}

export function useGuardarTercero(tipo: TipoTercero, tercero: Tercero | null) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: TerceroEntrada) =>
      tercero ? actualizarTercero(tipo, tercero.id, { ...d, version: tercero.version }) : crearTercero(tipo, d),
    onSuccess: () => qc.invalidateQueries({ queryKey: [tipo] }),
  })
}
