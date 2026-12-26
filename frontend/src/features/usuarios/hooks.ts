import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { Usuario } from '../../lib/types'
import { actualizarUsuario, crearUsuario, type UsuarioEntrada } from './api'

export const clavesUsuario = { todos: ['usuarios'] as const }

/** Alta si no hay usuario, edición si lo hay; envía la versión leída para detectar ediciones simultáneas. */
export function useGuardarUsuario(usuario: Usuario | null) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (d: UsuarioEntrada) =>
      usuario ? actualizarUsuario(usuario.id, { ...d, version: usuario.version }) : crearUsuario(d),
    onSuccess: () => qc.invalidateQueries({ queryKey: clavesUsuario.todos }),
  })
}
