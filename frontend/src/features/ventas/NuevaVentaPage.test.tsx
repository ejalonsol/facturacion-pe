import { fireEvent, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { montarApp, pagina } from '../../test/montar'

const parametros = {
  tasaIgv: 0.18, umbralBoletaSinDocumento: 700, diasEmisionAtrasada: 3, hoy: '2026-12-15',
  series: [{ tipoComprobante: '01', serie: 'F001', siguiente: 8 }, { tipoComprobante: '03', serie: 'B001', siguiente: 2 }],
  correoConfigurado: true, cuentaDetracciones: true,
  monedas: [{ codigo: 'PEN', descripcion: 'Soles' }, { codigo: 'USD', descripcion: 'Dólares' }],
  mediosPago: [{ codigo: '008', descripcion: 'Efectivo' }, { codigo: '003', descripcion: 'Transferencia de fondos' }],
  afectaciones: [{ codigo: '10', descripcion: 'Gravado' }], motivosCredito: [], motivosDebito: [],
  detracciones: [{ codigo: '022', descripcion: 'Otros servicios empresariales', porcentaje: 12, umbral: 700 }],
}
const almacen = { id: 5, codigo: 'PRI', nombre: 'Principal', direccion: null, activo: true, creadoEn: '', version: 0 }
const empresa = { id: 7, tipoDocumento: '6', numeroDocumento: '20100070970', nombre: 'Cliente SAC', direccion: 'Av. Lima 1',
  email: 'compras@cliente.pe', telefono: null, activo: true, creadoEn: '', version: 0 }
const producto = (id: number, codigo: string, precioVenta: number | null, detraccion: string | null = null) => ({
  id, codigo, descripcion: codigo, categoria: null, unidad: { codigo: 'NIU', descripcion: 'Unidad' },
  afectacion: { codigo: '10', descripcion: 'Gravado' }, precioVenta, controlaStock: detraccion == null, activo: true,
  imagenPrincipalId: null, detraccion: detraccion ? { codigo: detraccion, descripcion: 'Servicio' } : null,
})

function montar() {
  return montarApp('VENDEDOR', '/ventas/nueva', (url, init) => {
    if (url.pathname === '/api/ventas/parametros') return parametros
    if (url.pathname === '/api/almacenes') return pagina([almacen])
    if (url.pathname === '/api/clientes') return pagina([empresa])
    if (url.pathname === '/api/productos') {
      return pagina([producto(9, 'GAS-500', 8.26), producto(8, 'NUEVO', null), producto(5, 'ASESORIA', 1180, '022')])
    }
    if (url.pathname === '/api/ventas/comprobantes' && init?.method === 'POST') {
      return { id: 70, tipoDescripcion: 'Factura', referencia: 'F001-00000008' }
    }
    return undefined
  })
}

async function elegir(campo: HTMLElement, opcion: RegExp) {
  fireEvent.focus(campo)
  fireEvent.mouseDown(await screen.findByRole('option', { name: opcion }))
}

const enviado = (fetch: ReturnType<typeof montar>) => {
  const envio = fetch.mock.calls.find(([u, i]) => u === '/api/ventas/comprobantes' && i?.method === 'POST')
  return envio ? JSON.parse(envio[1]!.body as string) : null
}

afterEach(() => vi.unstubAllGlobals())

describe('Nueva factura o boleta', () => {
  it('emite una factura con el precio de lista y la envía al correo del cliente', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva factura o boleta' })
    expect(screen.getByText('Será el número 8')).toBeInTheDocument()
    await elegir(screen.getByLabelText('Cliente'), /Cliente SAC/)
    await elegir(screen.getByPlaceholderText('Código o descripción'), /GAS-500/)
    expect(screen.getByLabelText('Precio, línea 1')).toHaveAttribute('placeholder', '8.26')
    fireEvent.change(screen.getByLabelText('Cantidad, línea 1'), { target: { value: '2' } })
    expect(screen.getByText(/IGV S\/\s2\.52/)).toBeInTheDocument()

    fireEvent.click(screen.getByLabelText('Enviar el PDF por correo al emitir'))
    expect(screen.getByLabelText('Correo del cliente')).toHaveValue('compras@cliente.pe')
    fireEvent.click(screen.getByRole('button', { name: /Emitir factura por S\/\s16\.52/ }))

    await screen.findByText(/Se emitió Factura F001-00000008/)
    expect(enviado(fetch)).toMatchObject({
      tipoComprobante: '01', serie: 'F001', fechaEmision: '2026-12-15', clienteId: 7, moneda: 'PEN', almacenId: 5,
      formaPago: 'CONTADO', lineas: [{ productoId: 9, cantidad: 2 }], enviarA: 'compras@cliente.pe',
      cobroMedio: '008',
    })
    expect(enviado(fetch).lineas[0].precioUnitario).toBeUndefined()
  })

  it('una factura exige cliente; un producto sin compras no se vende', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva factura o boleta' })
    await elegir(screen.getByPlaceholderText('Código o descripción'), /NUEVO/)
    expect(screen.getByText('Sin precio: regístrale una compra antes de venderlo')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Emitir factura/ }))
    expect(await screen.findByText(/una factura exige un cliente con RUC/)).toBeInTheDocument()
    await elegir(screen.getByLabelText('Cliente'), /Cliente SAC/)
    fireEvent.click(screen.getByRole('button', { name: /Emitir factura/ }))
    expect(await screen.findByText('Revisa la cantidad y el precio de NUEVO')).toBeInTheDocument()
    expect(enviado(fetch)).toBeNull()
  })

  it('una boleta de más de S/ 700 sin cliente se rechaza antes de enviarla', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva factura o boleta' })
    fireEvent.change(screen.getByLabelText('Comprobante'), { target: { value: '03' } })
    expect(screen.getByLabelText('Nombre del cliente (opcional)')).toBeInTheDocument()
    await elegir(screen.getByPlaceholderText('Código o descripción'), /GAS-500/)
    fireEvent.change(screen.getByLabelText('Cantidad, línea 1'), { target: { value: '100' } })
    fireEvent.click(screen.getByRole('button', { name: /Emitir boleta/ }))
    expect(await screen.findByText(/exige el documento del cliente/)).toBeInTheDocument()
    expect(enviado(fetch)).toBeNull()
  })

  it('anticipa la detracción y propone la cuota por el neto', async () => {
    const fetch = montar()
    await screen.findByRole('heading', { name: 'Nueva factura o boleta' })
    await elegir(screen.getByLabelText('Cliente'), /Cliente SAC/)
    await elegir(screen.getByPlaceholderText('Código o descripción'), /ASESORIA/)
    expect(screen.getByText(/Sujeta a detracción/)).toBeInTheDocument()
    expect(screen.getByText('Neto a cobrar')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Forma de pago'), { target: { value: 'CREDITO' } })
    expect(screen.getByLabelText('Monto, cuota 1')).toHaveValue('1038.00')
    expect(screen.getByLabelText('Vencimiento, cuota 1')).toHaveValue('2027-01-14')
    fireEvent.click(screen.getByRole('button', { name: /Emitir factura/ }))
    await screen.findByText(/Se emitió/)
    expect(enviado(fetch)).toMatchObject({ formaPago: 'CREDITO', cuotas: [{ monto: 1038, fechaVencimiento: '2027-01-14' }] })
    expect(enviado(fetch).cobroMedio).toBeUndefined()
  })
})
