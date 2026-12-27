import { screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Rol } from '../../lib/types'
import { montarApp, pagina } from '../../test/montar'

const fila = (conCostos: boolean) => ({
  id: 1, producto: { id: 9, codigo: 'GAS-500', descripcion: 'Gaseosa' }, unidad: 'NIU', almacen: { id: 5, codigo: 'PRI', descripcion: 'Principal' },
  cantidad: 6, stockMinimo: 12, bajoMinimo: true, costoPromedio: conCostos ? 5 : null, valor: conCostos ? 30 : null,
})

function montar(rol: Rol) {
  const veCostos = rol !== 'VENDEDOR'
  montarApp(rol, '/inventario/stock', (url) => (url.pathname === '/api/inventario/stock' ? pagina([fila(veCostos)]) : undefined))
}

afterEach(() => vi.unstubAllGlobals())

describe('Stock por almacén', () => {
  it('Contabilidad ve el costo y el valor', async () => {
    montar('CONTADOR')
    const celda = await screen.findByText('GAS-500')
    const tabla = celda.closest('table')!
    expect(within(tabla).getByRole('columnheader', { name: 'Valor' })).toBeInTheDocument()
    expect(within(tabla).getByText('bajo mínimo')).toBeInTheDocument()
    expect(within(tabla).getByText(/30\.00/)).toBeInTheDocument()
  })

  it('Ventas ve solo cantidades', async () => {
    montar('VENDEDOR')
    const tabla = (await screen.findByText('GAS-500')).closest('table')!
    expect(within(tabla).queryByRole('columnheader', { name: 'Valor' })).not.toBeInTheDocument()
    expect(within(tabla).queryByRole('columnheader', { name: 'Costo promedio' })).not.toBeInTheDocument()
  })
})
