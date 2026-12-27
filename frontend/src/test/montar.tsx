import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { App } from '../App'
import type { Rol } from '../lib/types'

export const paginaVacia = { content: [], totalElements: 0, page: 0, size: 20, totalPages: 0 }
export const pagina = <T,>(content: T[]) => ({ content, totalElements: content.length, page: 0, size: 20, totalPages: 1 })

type Responder = (url: URL, init?: RequestInit) => unknown

/**
 * Monta la aplicación con sesión en la empresa 3 y el rol dado, en la ruta dada. `responder` contesta
 * cada petición a la API (sin la sesión); devolver undefined es una página vacía.
 */
export function montarApp(rol: Rol, ruta: string, responder: Responder = () => undefined) {
  const sesion = {
    accessToken: 't', expiraEnSegundos: 900,
    usuario: { id: 1, nombre: 'Ana Pérez', email: 'ana@test.pe', superadmin: false, debeCambiarClave: false },
    empresas: [{ id: 3, ruc: '20131312955', razonSocial: 'Andina SAC', nombreComercial: null, rol }],
  }
  const fetch = vi.fn(async (u: string, init?: RequestInit) => {
    if (u.startsWith('/api/auth/refresh')) return new Response(JSON.stringify(sesion), { status: 200 })
    const r = responder(new URL(u, 'http://localhost'), init)
    return new Response(JSON.stringify(r ?? paginaVacia), { status: init?.method === 'POST' ? 201 : 200 })
  })
  vi.stubGlobal('fetch', fetch)
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[ruta]}>
        <AuthProvider><App /></AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return fetch
}
