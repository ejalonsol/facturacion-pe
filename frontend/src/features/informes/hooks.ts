import { useQuery } from '@tanstack/react-query'
import { registroCompras, registroVentas, resumen } from './api'

export const CLAVE_REPORTES = 'reportes'

export const useResumen = () => useQuery({ queryKey: [CLAVE_REPORTES, 'resumen'], queryFn: resumen })

export const useRegistroVentas = (periodo: string) =>
  useQuery({ queryKey: [CLAVE_REPORTES, 'ventas', periodo], queryFn: () => registroVentas(periodo), enabled: /^\d{4}-\d{2}$/.test(periodo) })

export const useRegistroCompras = (periodo: string) =>
  useQuery({ queryKey: [CLAVE_REPORTES, 'compras', periodo], queryFn: () => registroCompras(periodo), enabled: /^\d{4}-\d{2}$/.test(periodo) })
