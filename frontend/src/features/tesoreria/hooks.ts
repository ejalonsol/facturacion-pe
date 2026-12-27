import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { TipoCuenta } from '../../lib/types'
import {
  anularOperacion, antiguedad, listarCuentas, obtenerCuenta, obtenerOperacion, parametrosTesoreria, registrarOperacion,
  type FiltroCuentas, type OperacionEntrada,
} from './api'

export const CLAVE_TESORERIA = 'tesoreria'

export const useParametrosTesoreria = () =>
  useQuery({ queryKey: [CLAVE_TESORERIA, 'parametros'], queryFn: parametrosTesoreria, staleTime: 60_000 })

export const useCuenta = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_TESORERIA, 'cuenta', id], queryFn: () => obtenerCuenta(id!), enabled: id != null })

export const useOperacion = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_TESORERIA, 'operacion', id], queryFn: () => obtenerOperacion(id!), enabled: id != null })

export const useAntiguedad = (tipo: TipoCuenta, corte: string) =>
  useQuery({ queryKey: [CLAVE_TESORERIA, 'antiguedad', tipo, corte], queryFn: () => antiguedad(tipo, corte || undefined) })

/** Las cuentas pendientes de un tercero (hasta 100), para elegir a cuáles aplicar un cobro o un pago. */
export const useCuentasPendientes = (tipo: TipoCuenta, f: FiltroCuentas, activo: boolean) =>
  useQuery({
    queryKey: [CLAVE_TESORERIA, 'pendientes', tipo, f],
    queryFn: () => listarCuentas(tipo, '', 0, { ...f, pendientes: true }, 100),
    enabled: activo,
  })

/** Un cobro o un pago cambia las cuentas, el resumen del día y la antigüedad. */
function useInvalidar() {
  const qc = useQueryClient()
  return () => Promise.all([CLAVE_TESORERIA, 'reportes'].map((k) => qc.invalidateQueries({ queryKey: [k] })))
}

export function useRegistrarOperacion() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (d: OperacionEntrada) => registrarOperacion(d), onSuccess: invalidar })
}

export function useAnularOperacion() {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ id, motivo, version }: { id: number; motivo: string; version: number }) => anularOperacion(id, motivo, version),
    onSuccess: invalidar,
  })
}
