import { useMutation } from '@tanstack/react-query'
import { cambiarClave } from './api'

export function useCambiarClave() {
  return useMutation({ mutationFn: (d: { actual: string; nueva: string }) => cambiarClave(d.actual, d.nueva) })
}
