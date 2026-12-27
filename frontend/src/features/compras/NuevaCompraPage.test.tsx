import { fireEvent, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { montarApp, pagina } from '../../test/montar'

const parametros = {
  margenVenta: 40, tasaIgv: 0.18,
  tiposComprobante: [{ codigo: '01', descripcion: 'Factura' }, { codigo: '03', descripcion: 'Boleta de venta' }],
  monedas: [{ codigo: 'PEN', descripcion: 'Soles' }, { codigo: 'USD', descripcion: 'Dólares' }],
  mediosPago: [{ codigo: '008', descripcion: 'Efectivo' }, { codigo: '003', descripcion: 'Transferencia de fondos' }],
}
const almacen = { id: 5, codigo: 'PRI', nombre: 'Principal', direccion: null, activo: true, creadoEn: '', version: 0 }
const proveedor = { id: 7, tipoDocumento: '6', numeroDocumento: '20100070970', nombre: 'Distribuidora SAC', direccion: null,
  email: null, telefono: null, activo: true, creadoEn: '', version: 0 }
const producto = { id: 9, codigo: 'GAS-500', descripcion: 'Gaseosa 500 ml', categoria: null, unidad: { codigo: 'NIU', descripcion: 'Unidad' },
  afectacion: { codigo: '10', descripcion: 'Gravado' }, precioVenta: null, controlaStock: true, activo: true, imagenPrincipalId: null }

function montar() {
  return montarApp('ALMACEN', '/compras/nueva', (url, init) => {
    if (url.pathname === '/api/compras/parametros') return parametros
    if (url.pathname === '/api/almacenes') return pagina([almacen])
    if (url.pathname === '/api/proveedores') return pagina([proveedor])
    if (url.pathname === '/api/productos') return pagina([producto])
    if (url.pathname === '/api/compras' && init?.method === 'POST') {
      return { id: 1, tipoDescripcion: 'Factura', referencia: 'F001-00000123' }
    }
    return undefined
  })
}

async function elegir(campo: HTMLElement, opcion: RegExp) {
  fireEvent.focus(campo)
  fireEvent.mouseDown(await screen.findByRole('option', { name: opcion }))
}

afterEach(() => vi.unstubAllGlobals())

describe('Nueva compra', () => {
  it('propone el precio de venta y lo deja cambiar antes de registrar', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva compra' })
    await elegir(screen.getByLabelText('Proveedor'), /Distribuidora SAC/)
    await elegir(screen.getByPlaceholderText('Código o descripción'), /GAS-500/)
    expect(screen.getByText('Primera compra: aún sin precio')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Serie'), { target: { value: 'f001' } })
    fireEvent.change(screen.getByLabelText('Número'), { target: { value: '123' } })
    fireEvent.change(screen.getByLabelText('Cantidad, línea 1'), { target: { value: '10' } })
    fireEvent.change(screen.getByLabelText('Precio unitario, línea 1'), { target: { value: '5.90' } })

    const venta = screen.getByLabelText('Precio de venta, línea 1')
    expect(venta).toHaveAttribute('placeholder', '8.26')
    expect(screen.getByText('Propuesto (+40 %)')).toBeInTheDocument()
    expect(screen.getAllByText(/59\.00/).length).toBeGreaterThan(0)
    expect(screen.getByText(/IGV S\/\s9\.00/)).toBeInTheDocument()

    fireEvent.change(venta, { target: { value: '9.50' } })
    expect(screen.getByRole('button', { name: /Usar el propuesto \(8\.26\)/ })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Registrar compra' }))

    await screen.findByText(/Se registró Factura F001-00000123/)
    const envio = fetch.mock.calls.find(([u, i]) => u === '/api/compras' && i?.method === 'POST')!
    expect(JSON.parse(envio[1]!.body as string)).toMatchObject({
      proveedorId: 7, tipoComprobante: '01', serie: 'F001', numero: 123, almacenId: 5, moneda: 'PEN',
      lineas: [{ productoId: 9, cantidad: 10, precioUnitario: 5.9, precioVenta: 9.5 }], formaPago: 'CONTADO',
    })
  })

  it('sin precio de venta escrito, deja que el servidor use el propuesto', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva compra' })
    await elegir(screen.getByLabelText('Proveedor'), /Distribuidora SAC/)
    await elegir(screen.getByPlaceholderText('Código o descripción'), /GAS-500/)
    fireEvent.change(screen.getByLabelText('Serie'), { target: { value: 'F001' } })
    fireEvent.change(screen.getByLabelText('Número'), { target: { value: '9' } })
    fireEvent.change(screen.getByLabelText('Precio unitario, línea 1'), { target: { value: '118' } })
    expect(screen.getByLabelText('Precio de venta, línea 1')).toHaveAttribute('placeholder', '165.20')
    fireEvent.click(screen.getByRole('button', { name: 'Registrar compra' }))
    await waitFor(() => expect(fetch.mock.calls.some(([u, i]) => u === '/api/compras' && i?.method === 'POST')).toBe(true))
    const envio = fetch.mock.calls.find(([u, i]) => u === '/api/compras' && i?.method === 'POST')!
    expect(JSON.parse(envio[1]!.body as string).lineas[0].precioVenta).toBeUndefined()
  })

  it('avisa lo que falta sin llamar al servidor', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva compra' })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar compra' }))
    expect(await screen.findByText('Elige el proveedor')).toBeInTheDocument()
    expect(fetch.mock.calls.some(([u, i]) => u === '/api/compras' && i?.method === 'POST')).toBe(false)
  })
})
