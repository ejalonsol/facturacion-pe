import { fireEvent, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { montarApp } from '../../test/montar'

const registro = {
  periodo: '2026-12',
  filas: [{ correlativo: 1, fechaEmision: '2026-12-15', fechaVencimiento: null, tipo: '07', serie: 'FC01', numero: 1,
    tipoDocumento: '6', documento: '20100070970', cliente: 'Cliente SAC', exportacion: 0, baseGravada: -2.58, exonerada: 0,
    inafecta: 0, igv: -0.46, total: -3.04, moneda: 'PEN', tipoCambio: 1, referenciaFecha: '2026-12-15', referenciaTipo: '01',
    referenciaSerie: 'F001', referenciaNumero: 2, estado: 'EMITIDO' }],
  totales: { exportacion: 0, baseGravada: -2.58, exonerada: 0, inafecta: 0, igv: -0.46, total: -3.04 },
}
const resumen = (conPagos: boolean) => ({
  hoy: '2026-12-15',
  ventasHoy: [{ moneda: 'PEN', monto: 30, cantidad: 2 }], ventasMes: [{ moneda: 'PEN', monto: 130, cantidad: 5 }],
  cobrosHoy: [], porCobrar: { pendiente: [{ moneda: 'PEN', total: 30, vencido: 10 }],
    principales: [{ documento: '20100070970', nombre: 'Cliente SAC', moneda: 'PEN', vencido: 10, total: 30, diasMaximoVencido: 11 }] },
  pagosHoy: conPagos ? [] : null, porPagar: conPagos ? { pendiente: [], principales: [] } : null,
})

afterEach(() => vi.unstubAllGlobals())

describe('Informes', () => {
  it('muestra el registro de ventas del mes y descarga el Excel', async () => {
    const crear = vi.fn(() => 'blob:x')
    vi.stubGlobal('URL', Object.assign(URL, { createObjectURL: crear, revokeObjectURL: vi.fn() }))
    const fetch = montarApp('CONTADOR', '/informes/ventas', (url) => {
      if (url.pathname === '/api/reportes/registro-ventas') return registro
      if (url.pathname === '/api/reportes/registro-ventas/excel') return new Blob(['x'])
      return undefined
    })
    expect(await screen.findByText('07 FC01-1')).toBeInTheDocument()
    expect(screen.getByText('01 F001-2')).toBeInTheDocument()
    expect(screen.getAllByText(/-3\.04/).length).toBeGreaterThan(0)
    fireEvent.click(screen.getByRole('button', { name: 'Descargar Excel' }))
    await waitFor(() => expect(crear).toHaveBeenCalled())
    expect(fetch.mock.calls.some(([u]) => String(u).startsWith('/api/reportes/registro-ventas/excel?periodo='))).toBe(true)
  })

  it('el resumen del día muestra lo de cada rol', async () => {
    montarApp('VENDEDOR', '/', (url) => (url.pathname === '/api/reportes/resumen' ? resumen(false) : undefined))
    expect(await screen.findByText('Ventas de hoy')).toBeInTheDocument()
    expect(screen.getByText('Por cobrar')).toBeInTheDocument()
    expect(screen.getAllByText('Vencido').length).toBeGreaterThan(1)
    expect(screen.getByText('Clientes con más saldo vencido')).toBeInTheDocument()
    expect(screen.queryByText('Por pagar')).not.toBeInTheDocument()
  })

  it('Contabilidad también ve lo por pagar', async () => {
    montarApp('CONTADOR', '/', (url) => (url.pathname === '/api/reportes/resumen' ? resumen(true) : undefined))
    expect(await screen.findByText('Por pagar')).toBeInTheDocument()
    expect(screen.getByText('Nada vencido')).toBeInTheDocument()
  })
})
