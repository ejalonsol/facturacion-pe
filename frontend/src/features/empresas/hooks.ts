import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Empresa } from '../../lib/types'
import { actualizarEmpresa, crearEmpresa, listarEmpresas, obtenerEmpresa, type EmpresaEntrada } from './api'

export const clavesEmpresa = {
  todas: ['empresas'] as const,
  una: (id: number) => ['empresas', id] as const,
}

export function useEmpresa(id: number | undefined) {
  return useQuery({ queryKey: clavesEmpresa.una(id ?? 0), queryFn: () => obtenerEmpresa(id!), enabled: id != null })
}

/** Todas las empresas (hasta 100), para asignar roles. Solo la usa el superadministrador. */
export function useEmpresasAsignables(habilitado: boolean) {
  return useQuery({
    queryKey: [...clavesEmpresa.todas, 'asignables'],
    queryFn: () => listarEmpresas('', 0, 100),
    enabled: habilitado,
  })
}

/** Alta si no hay empresa, edición si la hay. Al guardar refresca listados y la ficha. */
export function useGuardarEmpresa(empresa: Empresa | null | undefined) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: EmpresaEntrada) =>
      empresa ? actualizarEmpresa(empresa.id, { ...d, version: empresa.version }) : crearEmpresa(d),
    onSuccess: (guardada) => {
      qc.setQueryData(clavesEmpresa.una(guardada.id), guardada)
      return qc.invalidateQueries({ queryKey: clavesEmpresa.todas })
    },
  })
}
