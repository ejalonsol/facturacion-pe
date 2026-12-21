import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AuthProvider } from './auth/AuthContext'
import { App } from './App'

/** Monta la aplicación completa con un backend simulado. */
function montar(respuestaRefresh: Response) {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.startsWith('/api/auth/refresh')) return respuestaRefresh
    return new Response(JSON.stringify({ content: [], totalElements: 0, page: 0, size: 20, totalPages: 0 }), { status: 200 })
  }))
  // jsdom no implementa <dialog>
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.open = true }
  HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) { this.open = false }
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <AuthProvider><App /></AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

afterEach(() => vi.unstubAllGlobals())

describe('App', () => {
  it('sin sesión muestra el inicio de sesión', async () => {
    montar(new Response(null, { status: 401 }))
    expect(await screen.findByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toBeInTheDocument()
  })

  it('con sesión muestra el layout, la empresa activa y el menú de administración', async () => {
    const sesion = {
      accessToken: 'token',
      expiraEnSegundos: 900,
      usuario: { id: 1, nombre: 'Ana Pérez', email: 'ana@test.pe', superadmin: true, debeCambiarClave: false },
      empresas: [{ id: 3, ruc: '20131312955', razonSocial: 'Comercial Andina SAC', nombreComercial: null, rol: 'ADMIN' }],
    }
    montar(new Response(JSON.stringify(sesion), { status: 200 }))
    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
    expect(screen.getByLabelText('Empresa activa')).toHaveValue('3')
    expect(screen.getByRole('link', { name: /Usuarios/ })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Empresas/ })).toBeInTheDocument()
  })
})
