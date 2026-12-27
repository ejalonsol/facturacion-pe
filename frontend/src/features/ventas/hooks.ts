import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  anularComprobante, anularCotizacion, crearCotizacion, disponibleParaNota, emitirNota, emitirVenta, enviarComprobante,
  enviosDe, obtenerComprobante, obtenerCotizacion, parametrosVenta, type CotizacionEntrada, type NotaEntrada, type VentaEntrada,
} from './api'

export const CLAVE_VENTAS = 'ventas'
export const CLAVE_COTIZACIONES = 'cotizaciones'

/** Lo que cambia al emitir o anular: los comprobantes, el stock, el kardex y las cotizaciones (al facturar una). */
const AFECTADAS = [CLAVE_VENTAS, CLAVE_COTIZACIONES, 'inventario', 'tesoreria', 'reportes']

export const useParametrosVenta = () =>
  useQuery({ queryKey: [CLAVE_VENTAS, 'parametros'], queryFn: parametrosVenta, staleTime: 30_000 })

export const useComprobante = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_VENTAS, 'detalle', id], queryFn: () => obtenerComprobante(id!), enabled: id != null })

export const useDisponible = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_VENTAS, 'disponible', id], queryFn: () => disponibleParaNota(id!), enabled: id != null })

/** Mientras haya un envío pendiente, se vuelve a preguntar: el correo sale en segundo plano. */
export const useEnvios = (id: number) =>
  useQuery({
    queryKey: [CLAVE_VENTAS, 'envios', id],
    queryFn: () => enviosDe(id),
    refetchInterval: (q) => (q.state.data?.some((e) => e.estado === 'PENDIENTE' && e.intentos === 0) ? 2000 : false),
  })

export const useCotizacion = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_COTIZACIONES, 'detalle', id], queryFn: () => obtenerCotizacion(id!), enabled: id != null })

function useInvalidar() {
  const qc = useQueryClient()
  return () => Promise.all(AFECTADAS.map((k) => qc.invalidateQueries({ queryKey: [k] })))
}

export function useEmitirVenta() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (d: VentaEntrada) => emitirVenta(d), onSuccess: invalidar })
}

export function useEmitirNota() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (d: NotaEntrada) => emitirNota(d), onSuccess: invalidar })
}

export function useAnularComprobante() {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ id, motivo, version }: { id: number; motivo: string; version: number }) => anularComprobante(id, motivo, version),
    onSuccess: invalidar,
  })
}

export function useEnviarComprobante(id: number) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (destinatario: string) => enviarComprobante(id, destinatario),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_VENTAS, 'envios', id] }),
  })
}

export function useCrearCotizacion() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: CotizacionEntrada) => crearCotizacion(d),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_COTIZACIONES] }),
  })
}

export function useAnularCotizacion() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => anularCotizacion(id, version),
    onSuccess: () => qc.invalidateQueries({ queryKey: [CLAVE_COTIZACIONES] }),
  })
}
