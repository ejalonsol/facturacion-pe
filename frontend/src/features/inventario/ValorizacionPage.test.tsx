import { fireEvent, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { montarApp, pagina } from '../../test/montar'

const ref = (id: number, codigo: string, descripcion: string) => ({ id, codigo, descripcion })
const fila = (id: number, codigo: string, categoria: string | null, valor: number) => ({
  producto: ref(id, codigo, `Producto ${codigo}`), unidad: 'NIU', categoria, almacen: ref(1, 'PRI', 'Principal'), cantidad: 1, costoPromedio: valor, valor,
})
const categorias = [
  { id: 4, nombre: 'Bebidas', descripcion: null, activo: true, creadoEn: '', version: 0 },
  { id: 5, nombre: 'Antiguos', descripcion: null, activo: false, creadoEn: '', version: 0 },
]

afterEach(() => vi.unstubAllGlobals())

describe('Valorización a una fecha', () => {
  it('filtra por categoría, incluidas las inactivas y los productos sin categoría', async () => {
    const fetch = montarApp('CONTADOR', '/inventario/valorizacion', (url) => {
      if (url.pathname === '/api/categorias') return pagina(categorias)
      if (url.pathname === '/api/almacenes') return pagina([])
      if (url.pathname === '/api/inventario/valorizacion') {
        const c = url.searchParams.get('categoria')
        const filas = c === '4' ? [fila(9, 'GAS-500', 'Bebidas', 30)] : [fila(9, 'GAS-500', 'Bebidas', 30), fila(8, 'CLAVO', null, 6)]
        return { fecha: '2026-12-15', almacen: null, filas, total: filas.reduce((s, f) => s + f.valor, 0) }
      }
      return undefined
    })
    expect(await screen.findByText('CLAVO')).toBeInTheDocument()
    const selector = screen.getByLabelText('Categoría')
    expect(await screen.findByRole('option', { name: 'Antiguos (inactiva)' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'Sin categoría' })).toBeInTheDocument()

    fireEvent.change(selector, { target: { value: '4' } })
    await waitFor(() => expect(screen.queryByText('CLAVO')).not.toBeInTheDocument())
    expect(await screen.findByText(/Todos los almacenes · Bebidas/)).toBeInTheDocument()
    expect(screen.queryByText('CLAVO')).not.toBeInTheDocument()
    expect(fetch.mock.calls.some(([u]) => String(u).includes('/api/inventario/valorizacion?') && String(u).includes('categoria=4'))).toBe(true)
  })
})
