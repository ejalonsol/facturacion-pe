import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { listarAlmacenes } from '../almacenes/api'
import { CLAVE_ALMACENES } from '../almacenes/hooks'
import { listarProductos } from '../productos/api'
import {
  anularDocumento, cerrarMes, consultarKardex, consultarValorizacion, estadoPeriodos, obtenerDocumento,
  operacionesDeAjuste, reabrirMes, registrarAjuste, registrarTransferencia, type AjusteEntrada, type TransferenciaEntrada,
} from './api'

/** Raíz de las claves de inventario: todo lo que mueve stock invalida esta. */
export const CLAVE_INVENTARIO = 'inventario'

/** Almacenes para los selectores (hasta 100; una empresa local tiene pocos). */
export function useAlmacenes() {
  const r = useQuery({
    queryKey: [CLAVE_ALMACENES, 'todos'],
    queryFn: () => listarAlmacenes('', 0, 100),
    staleTime: 60_000,
  })
  const todos = r.data?.content ?? []
  return { ...r, todos, activos: todos.filter((a) => a.activo), porId: new Map(todos.map((a) => [a.id, a])) }
}

/** Para los buscadores de producto: solo activos; con `soloStock`, solo los que controlan stock. */
export const buscarProductos = (soloStock: boolean) => (q: string) =>
  listarProductos(q, 0, null, 15).then((p) => p.content.filter((x) => x.activo && (!soloStock || x.controlaStock)))

export const useOperacionesDeAjuste = () =>
  useQuery({ queryKey: [CLAVE_INVENTARIO, 'operaciones'], queryFn: operacionesDeAjuste, staleTime: Infinity })

export const useDocumento = (id: number | null) =>
  useQuery({ queryKey: [CLAVE_INVENTARIO, 'documento', id], queryFn: () => obtenerDocumento(id!), enabled: id != null })

export const useKardex = (productoId: number | null, almacenId: number | null, desde: string, hasta: string) =>
  useQuery({
    queryKey: [CLAVE_INVENTARIO, 'kardex', productoId, almacenId, desde, hasta],
    queryFn: () => consultarKardex(productoId!, almacenId!, desde, hasta),
    enabled: productoId != null && almacenId != null && desde.length === 10 && hasta.length === 10,
  })

export const useValorizacion = (fecha: string, almacenId: number | null, categoria = '') =>
  useQuery({
    queryKey: [CLAVE_INVENTARIO, 'valorizacion', fecha, almacenId, categoria],
    queryFn: () => consultarValorizacion(fecha, almacenId, categoria),
    enabled: fecha.length === 10,
  })

export const usePeriodos = () => useQuery({ queryKey: [CLAVE_INVENTARIO, 'periodos'], queryFn: estadoPeriodos })

function useInvalidarInventario() {
  const qc = useQueryClient()
  return () => qc.invalidateQueries({ queryKey: [CLAVE_INVENTARIO] })
}

export function useRegistrarAjuste() {
  const invalidar = useInvalidarInventario()
  return useMutation({ mutationFn: (d: AjusteEntrada) => registrarAjuste(d), onSuccess: invalidar })
}

export function useRegistrarTransferencia() {
  const invalidar = useInvalidarInventario()
  return useMutation({ mutationFn: (d: TransferenciaEntrada) => registrarTransferencia(d), onSuccess: invalidar })
}

export function useAnularDocumento() {
  const invalidar = useInvalidarInventario()
  return useMutation({
    mutationFn: ({ id, motivo, version }: { id: number; motivo: string; version: number }) => anularDocumento(id, motivo, version),
    onSuccess: invalidar,
  })
}

export function useCerrarMes() {
  const invalidar = useInvalidarInventario()
  return useMutation({ mutationFn: (mes: string) => cerrarMes(mes), onSuccess: invalidar })
}

export function useReabrirMes() {
  const invalidar = useInvalidarInventario()
  return useMutation({ mutationFn: (mes: string) => reabrirMes(mes), onSuccess: invalidar })
}
