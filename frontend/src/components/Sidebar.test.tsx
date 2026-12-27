import { fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AuthProvider } from '../auth/AuthContext'
import { App } from '../App'
import type { Rol } from '../lib/types'

function montar(rol: Rol, superadmin = false, ruta = '/') {
  const sesion = {
    accessToken: 't', expiraEnSegundos: 900,
    usuario: { id: 1, nombre: 'Ana Pérez', email: 'ana@test.pe', superadmin, debeCambiarClave: false },
    empresas: [{ id: 3, ruc: '20131312955', razonSocial: 'Andina SAC', nombreComercial: null, rol }],
  }
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.startsWith('/api/auth/refresh')) return new Response(JSON.stringify(sesion), { status: 200 })
    const cuerpo = url.startsWith('/api/series') ? [] : { content: [], totalElements: 0, page: 0, size: 20, totalPages: 0 }
    return new Response(JSON.stringify(cuerpo), { status: 200 })
  }))
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[ruta]}>
        <AuthProvider><App /></AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

const menu = () => within(screen.getAllByRole('navigation', { name: 'Principal' })[0])
const grupo = (nombre: string) => menu().queryByRole('button', { name: new RegExp(`^${nombre}`) })

beforeEach(() => localStorage.clear())
afterEach(() => vi.unstubAllGlobals())

describe('Sidebar', () => {
  it('un VENDEDOR no ve Compras, Informes ni Administración', async () => {
    montar('VENDEDOR')
    await screen.findByRole('heading', { name: 'Hola, Ana' })
    expect(grupo('Ventas')).toBeInTheDocument()
    expect(grupo('Maestros')).toBeInTheDocument()
    expect(grupo('Compras')).not.toBeInTheDocument()
    expect(grupo('Informes')).not.toBeInTheDocument()
    expect(grupo('Administración')).not.toBeInTheDocument()
  })

  it('un ADMIN ve todos los grupos', async () => {
    montar('ADMIN')
    await screen.findByRole('heading', { name: 'Hola, Ana' })
    for (const g of ['Ventas', 'Compras', 'Inventario', 'Maestros', 'Cobros y pagos', 'Informes', 'Administración']) {
      expect(grupo(g)).toBeInTheDocument()
    }
  })

  it('las opciones pendientes muestran «Próximamente» y no son enlaces', async () => {
    montar('ADMIN')
    await screen.findByRole('heading', { name: 'Hola, Ana' })
    const admin = grupo('Administración')!
    expect(admin).toHaveAttribute('aria-expanded', 'false')
    fireEvent.click(admin)
    expect(admin).toHaveAttribute('aria-expanded', 'true')
    const item = menu().getByText('Facturación electrónica').parentElement!
    expect(item).toHaveAttribute('aria-disabled', 'true')
    expect(within(item).getByText('Próximamente')).toBeInTheDocument()
    expect(menu().queryByRole('link', { name: /^Facturación electrónica/ })).not.toBeInTheDocument()
  })

  it('abre el grupo de la pantalla actual, la marca y recuerda los grupos abiertos', async () => {
    montar('ALMACEN', false, '/productos')
    expect(await screen.findByRole('heading', { name: 'Productos' })).toBeInTheDocument()
    expect(grupo('Maestros')).toHaveAttribute('aria-expanded', 'true')
    expect(menu().getByRole('link', { name: 'Productos' })).toHaveAttribute('aria-current', 'page')
    expect(JSON.parse(localStorage.getItem('sidebar.abiertos')!)).toContain('maestros')
  })

  it('un rol sin permiso de edición no ve el botón de alta', async () => {
    montar('VENDEDOR', false, '/productos')
    expect(await screen.findByRole('heading', { name: 'Productos' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Nuevo producto/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Importar CSV/ })).not.toBeInTheDocument()
  })

  it('una ruta que el rol no ve lleva al inicio', async () => {
    montar('VENDEDOR', false, '/usuarios')
    expect(await screen.findByRole('heading', { name: 'Hola, Ana' })).toBeInTheDocument()
  })

  it('el selector de tema guarda la elección', async () => {
    montar('VENDEDOR')
    await screen.findByRole('heading', { name: 'Hola, Ana' })
    const oscuro = screen.getAllByRole('radio', { name: /Oscuro/ })[0]
    fireEvent.click(oscuro)
    expect(oscuro).toHaveAttribute('aria-checked', 'true')
    expect(localStorage.getItem('tema')).toBe('oscuro')
    expect(document.documentElement).toHaveClass('dark')
  })

  it('la hamburguesa de escritorio oculta y muestra el sidebar, y lo recuerda', async () => {
    montar('VENDEDOR')
    await screen.findByRole('heading', { name: 'Hola, Ana' })
    const lateral = document.getElementById('sidebar')!
    expect(lateral).toHaveClass('lg:block')
    fireEvent.click(screen.getByRole('button', { name: 'Ocultar menú' }))
    expect(lateral).not.toHaveClass('lg:block')
    expect(localStorage.getItem('sidebar.oculto')).toBe('1')
    const mostrar = screen.getByRole('button', { name: 'Mostrar menú' })
    expect(mostrar).toHaveAttribute('aria-expanded', 'false')
    fireEvent.click(mostrar)
    expect(lateral).toHaveClass('lg:block')
    expect(localStorage.getItem('sidebar.oculto')).toBe('0')
  })
})
