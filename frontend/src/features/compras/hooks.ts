import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { anularCompra, obtenerCompra, parametrosCompra, registrarCompra, tipoCambioDelDia, type CompraEntrada } from './api'

export const CLAVE_COMPRAS = 'compras'

/** Lo que cambia con una compra: el listado, el stock, el kardex, el precio de los productos y lo por pagar. */
const AFECTADAS = [CLAVE_COMPRAS, 'inventario', 'productos', 'tesoreria', 'reportes']

export const useParametrosCompra = () =>
  useQuery({ queryKey: [CLAVE_COMPRAS, 'parametros'], queryFn: parametrosCompra, staleTime: 60_000 })

export const useCompra = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_COMPRAS, 'detalle', id], queryFn: () => obtenerCompra(id!), enabled: id != null })

export const useTipoCambioDelDia = (fecha: string, activo: boolean) =>
  useQuery({ queryKey: ['tipos-cambio', fecha], queryFn: () => tipoCambioDelDia(fecha), enabled: activo && fecha.length === 10 })

function useInvalidar() {
  const qc = useQueryClient()
  return () => Promise.all(AFECTADAS.map((k) => qc.invalidateQueries({ queryKey: [k] })))
}

export function useRegistrarCompra() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (d: CompraEntrada) => registrarCompra(d), onSuccess: invalidar })
}

export function useAnularCompra() {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ id, motivo, version }: { id: number; motivo: string; version: number }) => anularCompra(id, motivo, version),
    onSuccess: invalidar,
  })
}
