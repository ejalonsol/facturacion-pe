import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { EFECTIVO, MedioPago } from '../../components/MedioPago'
import { Aviso, Campo, Cargando, Encabezado, Input, Select, erroresDeApi } from '../../components/ui'
import { formatoMoneda, formatoSoles, hoyIso } from '../../lib/formato'
import type { FormaPago, ProductoFila, Tercero } from '../../lib/types'
import { sumarDias } from '../ventas/calculo'
import { listarTerceros } from '../terceros/api'
import { buscarProductos, useAlmacenes } from '../inventario/hooks'
import { daCreditoFiscal, importesLinea, precioPropuesto, totales } from './calculo'
import { useParametrosCompra, useRegistrarCompra, useTipoCambioDelDia } from './hooks'

interface Linea {
  clave: number
  producto: ProductoFila | null
  cantidad: string
  precio: string
  /** Lo escrito a mano; vacío = el propuesto. */
  precioVenta: string
}

let siguienteClave = 1
const lineaVacia = (): Linea => ({ clave: siguienteClave++, producto: null, cantidad: '1', precio: '', precioVenta: '' })
const num = (s: string) => (s.trim() === '' ? NaN : Number(s.replace(',', '.')))

const buscarProveedores = (q: string) =>
  listarTerceros('proveedores', q, 0, 15).then((p) => p.content.filter((t) => t.activo))
const buscarProductosCompra = buscarProductos(false)

export function NuevaCompraPage() {
  const navegar = useNavigate()
  const parametros = useParametrosCompra()
  const almacenes = useAlmacenes()
  const registrar = useRegistrarCompra()
  // Pagar es de Contabilidad: Almacén registra la compra y el pago queda pendiente.
  const { puede } = useAuth()
  const paga = puede('CONTADOR')

  const [proveedor, setProveedor] = useState<Tercero | null>(null)
  const [tipo, setTipo] = useState('01')
  const [serie, setSerie] = useState('')
  const [numero, setNumero] = useState('')
  const [fecha, setFecha] = useState(hoyIso())
  const [almacenId, setAlmacenId] = useState<number | ''>('')
  const [moneda, setMoneda] = useState('PEN')
  const [observacion, setObservacion] = useState('')
  const [formaPago, setFormaPago] = useState<FormaPago>('CONTADO')
  const [vencimiento, setVencimiento] = useState('')
  const [pagoMedio, setPagoMedio] = useState(paga ? EFECTIVO : '')
  const [pagoNumero, setPagoNumero] = useState('')
  const [lineas, setLineas] = useState<Linea[]>([lineaVacia()])
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const enDolares = moneda === 'USD'
  const tc = useTipoCambioDelDia(fecha, enDolares)
  const tipoCambio = enDolares ? tc.data?.venta ?? null : 1
  const margen = parametros.data?.margenVenta ?? 0
  const tasa = parametros.data?.tasaIgv ?? 0.18
  const credito = daCreditoFiscal(tipo)

  const calculables = lineas.filter((l) => l.producto && num(l.cantidad) > 0 && num(l.precio) >= 0)
  const total = totales(calculables.map((l) => ({
    cantidad: num(l.cantidad), precioUnitario: num(l.precio), afectacion: l.producto!.afectacion.codigo,
  })), credito, tasa)

  const almacenElegido = almacenId === '' && almacenes.activos.length === 1 ? almacenes.activos[0].id : almacenId

  if (parametros.isLoading || almacenes.isLoading) return <Cargando />
  if (parametros.error) return <Aviso>{(parametros.error as Error).message}</Aviso>

  const cambiar = (clave: number, cambio: Partial<Linea>) =>
    setLineas((ls) => ls.map((l) => (l.clave === clave ? { ...l, ...cambio } : l)))

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    const llenas = lineas.filter((l) => l.producto)
    if (!proveedor) return setError('Elige el proveedor')
    if (almacenElegido === '') return setError('Elige el almacén donde entra la mercadería')
    if (!/^[A-Za-z0-9]{4}$/.test(serie.trim())) return setError('La serie tiene 4 letras o dígitos, por ejemplo F001')
    if (!(Number(numero) >= 1)) return setError('Indica el número del comprobante')
    if (llenas.length === 0) return setError('Agrega al menos un producto')
    const mala = llenas.findIndex((l) => !(num(l.cantidad) > 0) || !(num(l.precio) >= 0)
      || (l.precioVenta.trim() !== '' && !(num(l.precioVenta) >= 0)))
    if (mala >= 0) return setError(`Revisa la cantidad y los precios del producto ${llenas[mala].producto!.codigo}`)
    if (enDolares && tipoCambio == null) return setError('Registra el tipo de cambio del día para comprar en dólares')
    const vence = vencimiento || sumarDias(fecha, 30)
    if (formaPago === 'CREDITO' && vence <= fecha) return setError('Al crédito, el vencimiento es posterior a la fecha de emisión')
    const pagada = formaPago === 'CONTADO' && paga && pagoMedio !== ''
    setEnviando(true)
    try {
      const c = await registrar.mutateAsync({
        proveedorId: proveedor.id, tipoComprobante: tipo, serie: serie.trim().toUpperCase(), numero: Number(numero),
        fechaEmision: fecha, almacenId: almacenElegido, moneda, observacion: observacion.trim() || undefined,
        lineas: llenas.map((l) => ({
          productoId: l.producto!.id, cantidad: num(l.cantidad), precioUnitario: num(l.precio),
          precioVenta: l.precioVenta.trim() === '' ? undefined : num(l.precioVenta),
        })),
        formaPago,
        fechaVencimiento: formaPago === 'CREDITO' ? vence : undefined,
        pagoMedio: pagada ? pagoMedio : undefined,
        pagoNumeroOperacion: pagada && pagoNumero.trim() ? pagoNumero.trim() : undefined,
      })
      navegar('/compras/comprobantes', { state: { registrada: `${c.tipoDescripcion} ${c.referencia}` } })
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Encabezado titulo="Nueva compra"
        descripcion={`Registra el comprobante del proveedor. La mercadería entra al almacén y cada producto toma el precio de venta (por defecto, compra con IGV + ${margen} %).`} />
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}
      {almacenes.activos.length === 0 && (
        <div className="mb-4"><Aviso tipo="aviso">No hay almacenes activos. <Link className="underline" to="/almacenes">Crea uno</Link> antes de comprar.</Aviso></div>
      )}

      <section className="tarjeta mb-6 grid gap-4 p-5 md:grid-cols-2 xl:grid-cols-4">
        <div className="md:col-span-2">
          <Campo etiqueta="Proveedor" htmlFor="c_prov">
            <BuscadorRemoto<Tercero> id="c_prov" clave="proveedores" buscar={buscarProveedores} valor={proveedor}
              onElegir={setProveedor} texto={(t) => t.nombre} detalle={(t) => `${t.tipoDocumento === '6' ? 'RUC' : 'Doc.'} ${t.numeroDocumento}`}
              placeholder="Busca por nombre o RUC" autoFocus />
          </Campo>
        </div>
        <Campo etiqueta="Comprobante" htmlFor="c_tipo">
          <Select id="c_tipo" value={tipo} onChange={(e) => setTipo(e.target.value)}>
            {parametros.data!.tiposComprobante.map((t) => <option key={t.codigo} value={t.codigo}>{t.descripcion}</option>)}
          </Select>
        </Campo>
        <div className="grid grid-cols-[96px_1fr] gap-3">
          <Campo etiqueta="Serie" htmlFor="c_serie">
            <Input id="c_serie" className="uppercase" maxLength={4} value={serie} onChange={(e) => setSerie(e.target.value)} placeholder="F001" />
          </Campo>
          <Campo etiqueta="Número" htmlFor="c_num">
            <Input id="c_num" inputMode="numeric" value={numero} onChange={(e) => setNumero(e.target.value.replace(/\D/g, '').slice(0, 8))} />
          </Campo>
        </div>
        <Campo etiqueta="Fecha de emisión" htmlFor="c_fecha">
          <Input id="c_fecha" type="date" max={hoyIso()} value={fecha} onChange={(e) => setFecha(e.target.value)} />
        </Campo>
        <Campo etiqueta="Almacén de ingreso" htmlFor="c_alm">
          <Select id="c_alm" value={almacenElegido} onChange={(e) => setAlmacenId(e.target.value === '' ? '' : Number(e.target.value))}>
            <option value="">Elige…</option>
            {almacenes.activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
          </Select>
        </Campo>
        <Campo etiqueta="Moneda" htmlFor="c_mon"
          ayuda={enDolares ? (tc.isLoading ? 'Buscando el tipo de cambio…' : tipoCambio ? `Tipo de cambio venta: ${tipoCambio.toFixed(3)}` : undefined) : undefined}
          error={enDolares && !tc.isLoading && tipoCambio == null ? 'No hay tipo de cambio para esa fecha' : undefined}>
          <Select id="c_mon" value={moneda} onChange={(e) => setMoneda(e.target.value)}>
            {parametros.data!.monedas.map((m) => <option key={m.codigo} value={m.codigo}>{m.descripcion}</option>)}
          </Select>
        </Campo>
        <Campo etiqueta="Forma de pago" htmlFor="c_forma">
          <Select id="c_forma" value={formaPago} onChange={(e) => setFormaPago(e.target.value as FormaPago)}>
            <option value="CONTADO">Contado</option>
            <option value="CREDITO">Crédito</option>
          </Select>
        </Campo>
        {formaPago === 'CREDITO' ? (
          <Campo etiqueta="Vence" htmlFor="c_vence" ayuda="Queda en cuentas por pagar hasta que registres el pago">
            <Input id="c_vence" type="date" min={sumarDias(fecha, 1)} value={vencimiento || sumarDias(fecha, 30)}
              onChange={(e) => setVencimiento(e.target.value)} />
          </Campo>
        ) : paga ? (
          <MedioPago id="c_pago" etiqueta="Pagada con" medios={parametros.data!.mediosPago} medio={pagoMedio}
            numero={pagoNumero} onMedio={setPagoMedio} onNumero={setPagoNumero} pendiente="Pendiente de pago" />
        ) : null}
        <Campo etiqueta="Observación" htmlFor="c_obs">
          <Input id="c_obs" maxLength={300} value={observacion} onChange={(e) => setObservacion(e.target.value)} />
        </Campo>
      </section>

      <section className="tarjeta mb-6 overflow-hidden">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-borde px-4 py-3">
          <h2 className="font-semibold">Productos</h2>
          <span className="text-sm text-tenue">Precios con IGV{enDolares ? ', en dólares' : ''}. El precio de venta va en soles.</span>
        </div>
        <div className="overflow-x-auto">
          <table className="tabla min-w-[960px]">
            <thead>
              <tr>
                <th className="w-[34%]">Producto</th>
                <th className="w-28 text-right">Cantidad</th>
                <th className="w-32 text-right">Precio unitario</th>
                <th className="w-28 text-right">Importe</th>
                <th className="w-44 text-right">Precio de venta</th>
                <th className="w-12"><span className="sr-only">Quitar</span></th>
              </tr>
            </thead>
            <tbody>
              {lineas.map((l, i) => {
                const cantidad = num(l.cantidad)
                const precio = num(l.precio)
                const listo = l.producto && cantidad > 0 && precio >= 0
                const imp = listo ? importesLinea({ cantidad, precioUnitario: precio, afectacion: l.producto!.afectacion.codigo }, credito, tasa) : null
                const propuesto = precio >= 0 && tipoCambio != null ? precioPropuesto(precio, tipoCambio, margen) : null
                return (
                  <tr key={l.clave} className="align-top">
                    <td>
                      <BuscadorRemoto<ProductoFila> clave="productos" buscar={buscarProductosCompra} valor={l.producto}
                        onElegir={(p) => cambiar(l.clave, { producto: p })} texto={(p) => `${p.codigo} · ${p.descripcion}`}
                        detalle={(p) => `${p.unidad.descripcion} · ${p.afectacion.descripcion}${p.controlaStock ? '' : ' · sin stock'}`}
                        placeholder="Código o descripción" />
                      {l.producto && (
                        <p className="mt-1 text-xs text-tenue">
                          {l.producto.precioVenta != null ? `Precio actual ${formatoSoles(l.producto.precioVenta)}` : 'Primera compra: aún sin precio'}
                          {!l.producto.controlaStock && ' · no entra al almacén'}
                        </p>
                      )}
                    </td>
                    <td>
                      <Input aria-label={`Cantidad, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal"
                        value={l.cantidad} onChange={(e) => cambiar(l.clave, { cantidad: e.target.value })} />
                    </td>
                    <td>
                      <Input aria-label={`Precio unitario, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal"
                        value={l.precio} onChange={(e) => cambiar(l.clave, { precio: e.target.value })} placeholder="0.00" />
                    </td>
                    <td className="pt-5 text-right tabular-nums">
                      {imp ? formatoMoneda(imp.importe, moneda) : '—'}
                      {imp && imp.igv > 0 && <div className="text-xs text-tenue">IGV {formatoMoneda(imp.igv, moneda)}</div>}
                    </td>
                    <td>
                      <Input aria-label={`Precio de venta, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal"
                        value={l.precioVenta} placeholder={propuesto != null ? propuesto.toFixed(2) : ''}
                        onChange={(e) => cambiar(l.clave, { precioVenta: e.target.value })} />
                      <p className="mt-1 text-right text-xs text-tenue">
                        {l.precioVenta.trim() === ''
                          ? (propuesto != null ? `Propuesto (+${margen} %)` : '')
                          : <button type="button" className="underline" onClick={() => cambiar(l.clave, { precioVenta: '' })}>
                              Usar el propuesto{propuesto != null ? ` (${propuesto.toFixed(2)})` : ''}
                            </button>}
                      </p>
                    </td>
                    <td className="pt-4">
                      <button type="button" className="btn-ghost px-2 text-lg" aria-label={`Quitar línea ${i + 1}`}
                        disabled={lineas.length === 1} onClick={() => setLineas((ls) => ls.filter((x) => x.clave !== l.clave))}>×</button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
        <div className="flex flex-wrap items-start justify-between gap-6 border-t border-borde p-4">
          <button type="button" className="btn-sec" onClick={() => setLineas((ls) => [...ls, lineaVacia()])}>+ Agregar producto</button>
          <dl className="grid min-w-[260px] grid-cols-[1fr_auto] gap-x-6 gap-y-1 text-sm">
            <dt className="text-tenue">{credito ? 'Valor de compra' : 'Subtotal'}</dt>
            <dd className="text-right tabular-nums">{formatoMoneda(total.base, moneda)}</dd>
            <dt className="text-tenue">IGV {credito ? '(crédito fiscal)' : ''}</dt>
            <dd className="text-right tabular-nums">{formatoMoneda(total.igv, moneda)}</dd>
            <dt className="text-base font-semibold">Total</dt>
            <dd className="text-right text-base font-semibold tabular-nums">{formatoMoneda(total.total, moneda)}</dd>
          </dl>
        </div>
      </section>
      {!credito && <div className="mb-4"><Aviso tipo="info">Una boleta no da crédito fiscal: su IGV no va al Registro de Compras. El costo es el precio con IGV, igual que en una factura.</Aviso></div>}

      <div className="flex flex-wrap justify-end gap-2">
        <Link to="/compras/comprobantes" className="btn-sec">Cancelar</Link>
        <button type="submit" className="btn-pri" disabled={enviando || almacenes.activos.length === 0}>
          {enviando ? 'Registrando…' : 'Registrar compra'}
        </button>
      </div>
    </form>
  )
}
