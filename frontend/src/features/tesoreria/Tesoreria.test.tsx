import { fireEvent, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { montarApp, pagina } from '../../test/montar'

const parametros = { hoy: '2026-12-15', mediosPago: [{ codigo: '008', descripcion: 'Efectivo' }, { codigo: '003', descripcion: 'Transferencia de fondos' }] }
const cuenta = (id: number, referencia: string, saldo: number, diasVencido = 0) => ({
  id, tipo: 'COBRAR', tipoComprobante: '01', referencia, terceroDocumento: '20100070970', terceroNombre: 'Cliente SAC',
  moneda: 'PEN', fechaEmision: '2026-12-01', vencimiento: '2026-12-10', diasVencido, importe: 100, abonado: 100 - saldo,
  saldo, estado: 'VIGENTE',
})
const f1 = cuenta(1, 'F001-00000001', 60, 5)
const f2 = cuenta(2, 'F001-00000002', 40)

afterEach(() => vi.unstubAllGlobals())

describe('Cobros y pagos', () => {
  it('lista las cuentas por cobrar con su estado', async () => {
    montarApp('VENDEDOR', '/tesoreria/por-cobrar', (url) => {
      if (url.pathname === '/api/tesoreria/cuentas') return pagina([f1, f2])
      return undefined
    })
    expect(await screen.findByText('F001-00000001')).toBeInTheDocument()
    expect(screen.getByText('Vencida hace 5 d')).toBeInTheDocument()
    expect(screen.getByText('Por vencer')).toBeInTheDocument()
  })

  it('registra un cobro parcial a dos comprobantes del mismo cliente', async () => {
    const fetch = montarApp('VENDEDOR', '/tesoreria/cobros?nuevo&cuenta=1', (url, init) => {
      if (url.pathname === '/api/tesoreria/parametros') return parametros
      if (url.pathname === '/api/tesoreria/cuentas/1') return { cuenta: f1, vencimientos: [], abonos: [], operaciones: [] }
      if (url.pathname === '/api/tesoreria/cuentas') return pagina([f1, f2])
      if (url.pathname === '/api/tesoreria/operaciones' && init?.method === 'POST') {
        return { operacion: { total: 80, moneda: 'PEN' }, aplicaciones: [], version: 0 }
      }
      if (url.pathname === '/api/tesoreria/operaciones') return pagina([])
      return undefined
    })
    await screen.findByRole('heading', { name: 'Registrar cobro' })
    await screen.findByText('F001-00000002')
    fireEvent.click(screen.getByLabelText('Aplicar a F001-00000002'))
    fireEvent.change(screen.getByLabelText('Monto para F001-00000002'), { target: { value: '20' } })
    fireEvent.change(screen.getByLabelText('Medio'), { target: { value: '003' } })
    fireEvent.change(screen.getByLabelText('N.º de operación'), { target: { value: 'OP-9' } })
    expect(screen.getByText(/S\/\s80\.00/)).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Monto para F001-00000001'), { target: { value: '61' } })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    expect(await screen.findByText(/El monto de F001-00000001 va de 0,01 a su saldo/)).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Monto para F001-00000001'), { target: { value: '60' } })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar cobro' }))
    await screen.findByText(/Se registró el cobro/)
    const envio = fetch.mock.calls.find(([u, i]) => u === '/api/tesoreria/operaciones' && i?.method === 'POST')!
    expect(JSON.parse(envio[1]!.body as string)).toEqual({
      tipo: 'COBRO', fecha: '2026-12-15', medio: '003', numeroOperacion: 'OP-9',
      aplicaciones: [{ cuentaId: 1, monto: 60 }, { cuentaId: 2, monto: 20 }],
    })
  })

  it('la antigüedad muestra los tramos y el total por moneda', async () => {
    const tramos = { porVencer: 20, d1a30: 10, d31a60: 0, d61a90: 0, mas90: 0, vencido: 10, total: 30 }
    montarApp('CONTADOR', '/informes/antiguedad', (url) => {
      if (url.pathname === '/api/tesoreria/antiguedad') {
        return { corte: '2026-12-15', filas: [{ documento: '20100070970', nombre: 'Cliente SAC', moneda: 'PEN', comprobantes: 2, diasMaximoVencido: 11, tramos }],
          totales: [{ moneda: 'PEN', tramos }] }
      }
      return undefined
    })
    expect(await screen.findByText('Cliente SAC')).toBeInTheDocument()
    expect(screen.getByText(/hasta 11 días vencido/)).toBeInTheDocument()
    expect(screen.getByText('Total soles')).toBeInTheDocument()
    await waitFor(() => expect(screen.getAllByText(/S\/\s30\.00/)).toHaveLength(2))
  })
})
