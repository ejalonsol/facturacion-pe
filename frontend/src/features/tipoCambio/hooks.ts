import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { TipoCambio } from '../../lib/types'
import { actualizarTipoCambio, crearTipoCambio, type TipoCambioEntrada } from './api'

export const CLAVE_TIPOS_CAMBIO = 'tipos-cambio'

export function useGuardarTipoCambio(registro: TipoCambio | null) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: TipoCambioEntrada) =>
      registro ? actualizarTipoCambio(registro.id, { ...d, version: registro.version }) : crearTipoCambio(d),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_TIPOS_CAMBIO] }),
  })
}
