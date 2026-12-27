import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { EFECTIVO, MedioPago } from '../../components/MedioPago'
import { Aviso, Campo, Cargando, Casilla, Encabezado, Input, Select, erroresDeApi } from '../../components/ui'
import { formatoMoneda, formatoSoles } from '../../lib/formato'
import type { Cotizacion, ProductoFila, Tercero } from '../../lib/types'
import { redondear2 } from '../compras/calculo'
import { useTipoCambioDelDia } from '../compras/hooks'
import { useAlmacenes } from '../inventario/hooks'
import { detraccionPrevia, repartirCuotas, sumarDias, totalesVenta } from './calculo'
import { CampoCliente, RUC, clienteComoTercero } from './ClienteVenta'
import { LineasVenta, ResumenTotales, lineaLista, lineaVacia, num, precioDe, type LineaEditable } from './LineasVenta'
import { useCotizacion, useEmitirVenta, useParametrosVenta } from './hooks'

interface CuotaEditable { clave: number; monto: string; fecha: string }
let claveCuota = 1

/** La línea de una cotización como producto del buscador: lleva el precio cotizado. */
function lineasDeCotizacion(c: Cotizacion): LineaEditable[] {
  return c.lineas.filter((l) => l.productoId != null).map((l) => {
    const producto: ProductoFila = {
      id: l.productoId!, codigo: l.codigo ?? '', descripcion: l.descripcion, categoria: null,
      unidad: { codigo: l.unidad, descripcion: l.unidad }, afectacion: { codigo: l.afectacion, descripcion: l.afectacion },
      precioVenta: null, controlaStock: true, activo: true, imagenPrincipalId: null, detraccion: null,
    }
    return lineaVacia(producto, String(l.cantidad), String(l.precioUnitario), 'Precio cotizado')
  })
}

export function NuevaVentaPage() {
  const navegar = useNavigate()
  const [params] = useSearchParams()
  const cotizacionId = params.get('cotizacion') ? Number(params.get('cotizacion')) : null
  const parametros = useParametrosVenta()
  const almacenes = useAlmacenes()
  const cotizacion = useCotizacion(cotizacionId)
  const emitir = useEmitirVenta()

  const [tipo, setTipo] = useState<'01' | '03'>('01')
  const [serie, setSerie] = useState('')
  const [fecha, setFecha] = useState('')
  const [cliente, setCliente] = useState<Tercero | null>(null)
  const [nombreLibre, setNombreLibre] = useState('')
  const [moneda, setMoneda] = useState('PEN')
  const [almacenId, setAlmacenId] = useState<number | ''>('')
  const [formaPago, setFormaPago] = useState<'CONTADO' | 'CREDITO'>('CONTADO')
  const [cuotas, setCuotas] = useState<CuotaEditable[]>([])
  const [observacion, setObservacion] = useState('')
  const [cobroMedio, setCobroMedio] = useState(EFECTIVO)
  const [cobroNumero, setCobroNumero] = useState('')
  const [enviar, setEnviar] = useState(false)
  const [correo, setCorreo] = useState('')
  const [lineas, setLineas] = useState<LineaEditable[]>([lineaVacia()])
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const p = parametros.data
  const hoy = p?.hoy ?? ''
  const fechaEmision = fecha || hoy

  // Una cotización precarga cliente, moneda y productos (una sola vez).
  const [precargada, setPrecargada] = useState(false)
  useEffect(() => {
    const c = cotizacion.data
    if (!c || precargada) return
    setPrecargada(true)
    const t = clienteComoTercero(c.cliente)
    setCliente(t)
    setTipo(t?.tipoDocumento === RUC ? '01' : '03')
    if (!t && c.cliente.nombre !== 'CLIENTES VARIOS') setNombreLibre(c.cliente.nombre)
    setMoneda(c.moneda)
    setLineas(lineasDeCotizacion(c))
    if (c.observacion) setObservacion(c.observacion)
  }, [cotizacion.data, precargada])

  // El correo propuesto es el del cliente.
  useEffect(() => { setCorreo(cliente?.email ?? '') }, [cliente])

  const series = useMemo(() => (p?.series ?? []).filter((s) => s.tipoComprobante === tipo), [p, tipo])
  const serieElegida = series.some((s) => s.serie === serie) ? serie : series[0]?.serie ?? ''
  const siguiente = series.find((s) => s.serie === serieElegida)?.siguiente

  const enDolares = moneda === 'USD'
  const tc = useTipoCambioDelDia(fechaEmision, enDolares)
  const tipoCambio = enDolares ? tc.data?.venta ?? null : 1
  const tasa = p?.tasaIgv ?? 0.18

  const listas = lineas.filter((l) => lineaLista(l, tipoCambio))
  const total = totalesVenta(listas.map((l) => ({
    cantidad: num(l.cantidad), precioUnitario: precioDe(l, tipoCambio), afectacion: l.producto!.afectacion.codigo,
  })), tasa)
  const detraccion = tipo === '01' && tipoCambio != null
    ? detraccionPrevia(listas.map((l) => l.producto!.detraccion?.codigo ?? null), total.total, tipoCambio, p?.detracciones ?? [])
    : null
  const neto = detraccion && detraccion !== 'varios' ? detraccion.neto : total.total
  const enSoles = tipoCambio != null ? redondear2(total.total * tipoCambio) : 0
  const necesitaAlmacen = lineas.some((l) => l.producto?.controlaStock)
  const almacenElegido = almacenId === '' && almacenes.activos.length === 1 ? almacenes.activos[0].id : almacenId

  // Al pasar a crédito se propone una cuota a 30 días por el neto; luego se edita a mano.
  const cambiarForma = (f: 'CONTADO' | 'CREDITO') => {
    setFormaPago(f)
    if (f === 'CREDITO' && cuotas.length === 0) setCuotas([{ clave: claveCuota++, monto: neto.toFixed(2), fecha: sumarDias(fechaEmision, 30) }])
  }
  const repartir = (n: number) => {
    const montos = repartirCuotas(neto, n)
    setCuotas(montos.map((m, i) => ({ clave: claveCuota++, monto: m.toFixed(2), fecha: sumarDias(fechaEmision, 30 * (i + 1)) })))
  }
  const sumaCuotas = redondear2(cuotas.reduce((s, c) => s + (num(c.monto) || 0), 0))

  if (parametros.isLoading || almacenes.isLoading || (cotizacionId != null && cotizacion.isLoading)) return <Cargando />
  if (parametros.error) return <Aviso>{(parametros.error as Error).message}</Aviso>
  if (cotizacion.error) return <Aviso>{(cotizacion.error as Error).message}</Aviso>

  const errorCliente = tipo === '01' && cliente && cliente.tipoDocumento !== RUC ? 'Este cliente no tiene RUC: emítele una boleta' : undefined

  const enviarForm = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    const llenas = lineas.filter((l) => l.producto)
    if (!serieElegida) return setError('No hay una serie activa para este comprobante')
    if (tipo === '01' && !cliente) return setError('Elige el cliente: una factura exige un cliente con RUC')
    if (errorCliente) return setError(errorCliente)
    if (llenas.length === 0) return setError('Agrega al menos un producto')
    const sinPrecio = llenas.find((l) => !lineaLista(l, tipoCambio))
    if (sinPrecio) return setError(`Revisa la cantidad y el precio de ${sinPrecio.producto!.codigo}`)
    if (enDolares && tipoCambio == null) return setError('Registra el tipo de cambio del día para vender en dólares')
    if (tipo === '03' && !cliente && enSoles > p!.umbralBoletaSinDocumento) {
      return setError(`Una boleta de más de ${formatoSoles(p!.umbralBoletaSinDocumento)} exige el documento del cliente`)
    }
    if (necesitaAlmacen && almacenElegido === '') return setError('Elige el almacén del que sale la mercadería')
    if (detraccion === 'varios') return setError('Una factura lleva un solo tipo de detracción: sepárala en dos')
    if (detraccion && !p!.cuentaDetracciones) return setError('La venta está sujeta a detracción: registra la cuenta del Banco de la Nación en Mi empresa')
    if (formaPago === 'CREDITO' && sumaCuotas !== redondear2(neto)) {
      return setError(`Las cuotas deben sumar ${formatoMoneda(neto, moneda)}`)
    }
    if (enviar && !/^\S+@\S+\.\S+$/.test(correo.trim())) return setError('Indica un correo válido para el envío')
    setEnviando(true)
    try {
      const v = await emitir.mutateAsync({
        tipoComprobante: tipo, serie: serieElegida, fechaEmision, clienteId: cliente?.id,
        clienteNombre: !cliente && nombreLibre.trim() ? nombreLibre.trim() : undefined, moneda,
        almacenId: almacenElegido === '' ? undefined : almacenElegido, formaPago,
        cuotas: formaPago === 'CREDITO' ? cuotas.map((c) => ({ monto: num(c.monto), fechaVencimiento: c.fecha })) : undefined,
        observacion: observacion.trim() || undefined, cotizacionId: cotizacionId ?? undefined,
        lineas: llenas.map((l) => ({
          productoId: l.producto!.id, cantidad: num(l.cantidad),
          precioUnitario: l.precio.trim() === '' ? undefined : num(l.precio),
        })),
        enviarA: enviar ? correo.trim() : undefined,
        cobroMedio: formaPago === 'CONTADO' && cobroMedio !== '' ? cobroMedio : undefined,
        cobroNumeroOperacion: formaPago === 'CONTADO' && cobroMedio !== '' && cobroNumero.trim() ? cobroNumero.trim() : undefined,
      })
      navegar('/ventas/comprobantes', { state: { emitida: `${v.tipoDescripcion} ${v.referencia}`, id: v.id } })
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form onSubmit={enviarForm} noValidate>
      <Encabezado titulo="Nueva factura o boleta"
        descripcion={cotizacion.data ? `Desde la cotización ${cotizacion.data.referencia}. La mercadería sale del almacén al emitir.`
          : 'El número se asigna al emitir y la mercadería sale del almacén en el mismo momento.'} />
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}
      {series.length === 0 && (
        <div className="mb-4"><Aviso tipo="aviso">No hay una serie activa de {tipo === '01' ? 'facturas' : 'boletas'}. <Link className="underline" to="/series">Créala en Series</Link>.</Aviso></div>
      )}

      <section className="tarjeta mb-6 space-y-4 p-5">
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <Campo etiqueta="Comprobante" htmlFor="v_tipo">
            <Select id="v_tipo" value={tipo} onChange={(e) => setTipo(e.target.value as '01' | '03')}>
              <option value="01">Factura</option>
              <option value="03">Boleta de venta</option>
            </Select>
          </Campo>
          <Campo etiqueta="Serie" htmlFor="v_serie" ayuda={siguiente ? `Será el número ${siguiente}` : undefined}>
            <Select id="v_serie" value={serieElegida} onChange={(e) => setSerie(e.target.value)} disabled={series.length === 0}>
              {series.map((s) => <option key={s.serie} value={s.serie}>{s.serie}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Fecha de emisión" htmlFor="v_fecha"
            ayuda={p!.diasEmisionAtrasada > 0 ? `Hasta ${p!.diasEmisionAtrasada} días atrás` : 'Solo la de hoy'}>
            <Input id="v_fecha" type="date" min={sumarDias(hoy, -p!.diasEmisionAtrasada)} max={hoy} value={fechaEmision}
              onChange={(e) => setFecha(e.target.value)} />
          </Campo>
          <Campo etiqueta="Moneda" htmlFor="v_mon"
            ayuda={enDolares ? (tc.isLoading ? 'Buscando el tipo de cambio…' : tipoCambio ? `Tipo de cambio venta: ${tipoCambio.toFixed(3)}` : undefined) : undefined}
            error={enDolares && !tc.isLoading && tipoCambio == null ? 'No hay tipo de cambio para esa fecha' : undefined}>
            <Select id="v_mon" value={moneda} onChange={(e) => setMoneda(e.target.value)}>
              {p!.monedas.map((m) => <option key={m.codigo} value={m.codigo}>{m.descripcion}</option>)}
            </Select>
          </Campo>
        </div>
        <CampoCliente cliente={cliente} setCliente={setCliente} nombreLibre={nombreLibre} setNombreLibre={setNombreLibre}
          admiteVarios={tipo === '03'} error={errorCliente} />
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <Campo etiqueta="Almacén de salida" htmlFor="v_alm" ayuda={necesitaAlmacen ? undefined : 'Solo si vendes productos con stock'}>
            <Select id="v_alm" value={almacenElegido} onChange={(e) => setAlmacenId(e.target.value === '' ? '' : Number(e.target.value))}>
              <option value="">Elige…</option>
              {almacenes.activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Forma de pago" htmlFor="v_forma">
            <Select id="v_forma" value={formaPago} onChange={(e) => cambiarForma(e.target.value as 'CONTADO' | 'CREDITO')}>
              <option value="CONTADO">Contado</option>
              <option value="CREDITO">Crédito (en cuotas)</option>
            </Select>
          </Campo>
          {formaPago === 'CONTADO' && (
            <MedioPago id="v_cobro" etiqueta="Cobrada con" medios={parametros.data!.mediosPago} medio={cobroMedio}
              numero={cobroNumero} onMedio={setCobroMedio} onNumero={setCobroNumero} pendiente="Pendiente de cobro" />
          )}
          <div className="md:col-span-2">
            <Campo etiqueta="Observación" htmlFor="v_obs">
              <Input id="v_obs" maxLength={300} value={observacion} onChange={(e) => setObservacion(e.target.value)} />
            </Campo>
          </div>
        </div>
      </section>

      <section className="tarjeta mb-6 overflow-hidden">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-borde px-4 py-3">
          <h2 className="font-semibold">Productos</h2>
          <span className="text-sm text-tenue">Precios con IGV{enDolares ? ', en dólares' : ''}. Solo se venden productos con al menos una compra.</span>
        </div>
        <LineasVenta lineas={lineas} setLineas={setLineas} moneda={moneda} tipoCambio={tipoCambio} tasaIgv={tasa} />
        <div className="flex flex-wrap items-start justify-between gap-6 border-t border-borde p-4">
          <button type="button" className="btn-sec" onClick={() => setLineas((ls) => [...ls, lineaVacia()])}>+ Agregar producto</button>
          <ResumenTotales operaciones={total.operaciones} igv={total.igv} total={total.total} moneda={moneda} tasaIgv={tasa}
            extra={detraccion && detraccion !== 'varios' ? [
              { etiqueta: `Detracción ${detraccion.tasa.porcentaje} %`, valor: formatoSoles(detraccion.monto) },
              { etiqueta: 'Neto a cobrar', valor: formatoMoneda(detraccion.neto, moneda), fuerte: true },
            ] : undefined} />
        </div>
      </section>

      {detraccion && detraccion !== 'varios' && (
        <div className="mb-4">
          <Aviso tipo={p!.cuentaDetracciones ? 'info' : 'aviso'}>
            Sujeta a detracción ({detraccion.tasa.codigo} {detraccion.tasa.descripcion}): el cliente deposita {formatoSoles(detraccion.monto)} en
            la cuenta del Banco de la Nación y te paga el resto.
            {!p!.cuentaDetracciones && <> Antes de emitir, registra esa cuenta en <Link className="underline" to="/empresas">Mi empresa</Link>.</>}
          </Aviso>
        </div>
      )}
      {detraccion === 'varios' && <div className="mb-4"><Aviso tipo="aviso">Hay productos con distintos tipos de detracción: una factura lleva uno solo.</Aviso></div>}

      {formaPago === 'CREDITO' && (
        <section className="tarjeta mb-6 p-5">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
            <h2 className="font-semibold">Cuotas</h2>
            <div className="flex items-center gap-2 text-sm">
              <span className="text-tenue">Repartir en</span>
              {[1, 2, 3, 6].map((n) => <button key={n} type="button" className="btn-sec px-3 py-1" onClick={() => repartir(n)}>{n}</button>)}
            </div>
          </div>
          <ul className="space-y-2">
            {cuotas.map((c, i) => (
              <li key={c.clave} className="grid grid-cols-[auto_1fr_1fr_auto] items-center gap-3">
                <span className="w-16 text-sm text-tenue">Cuota {i + 1}</span>
                <Input aria-label={`Monto, cuota ${i + 1}`} className="text-right tabular-nums" inputMode="decimal" value={c.monto}
                  onChange={(e) => setCuotas((cs) => cs.map((x) => x.clave === c.clave ? { ...x, monto: e.target.value } : x))} />
                <Input aria-label={`Vencimiento, cuota ${i + 1}`} type="date" min={sumarDias(fechaEmision, 1)} value={c.fecha}
                  onChange={(e) => setCuotas((cs) => cs.map((x) => x.clave === c.clave ? { ...x, fecha: e.target.value } : x))} />
                <button type="button" className="btn-ghost px-2 text-lg" aria-label={`Quitar cuota ${i + 1}`} disabled={cuotas.length === 1}
                  onClick={() => setCuotas((cs) => cs.filter((x) => x.clave !== c.clave))}>×</button>
              </li>
            ))}
          </ul>
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3 text-sm">
            <button type="button" className="btn-sec" disabled={cuotas.length >= 36}
              onClick={() => setCuotas((cs) => [...cs, { clave: claveCuota++, monto: '', fecha: sumarDias(cs.at(-1)?.fecha ?? fechaEmision, 30) }])}>
              + Agregar cuota
            </button>
            <span className={sumaCuotas === redondear2(neto) ? 'text-tenue' : 'text-peligro'}>
              Suman {formatoMoneda(sumaCuotas, moneda)} de {formatoMoneda(neto, moneda)}
            </span>
          </div>
        </section>
      )}

      <section className="tarjeta mb-6 space-y-3 p-5">
        <Casilla texto="Enviar el PDF por correo al emitir" checked={enviar} disabled={!p!.correoConfigurado}
          onChange={(e) => setEnviar(e.target.checked)} />
        {!p!.correoConfigurado && <p className="text-sm text-tenue">El correo no está configurado en el servidor: podrás descargar el PDF.</p>}
        {enviar && (
          <Campo etiqueta="Correo del cliente" htmlFor="v_correo">
            <Input id="v_correo" type="email" maxLength={150} value={correo} onChange={(e) => setCorreo(e.target.value)} />
          </Campo>
        )}
      </section>

      <div className="flex flex-wrap justify-end gap-2">
        <Link to="/ventas/comprobantes" className="btn-sec">Cancelar</Link>
        <button type="submit" className="btn-pri" disabled={enviando || series.length === 0}>
          {enviando ? 'Emitiendo…' : `Emitir ${tipo === '01' ? 'factura' : 'boleta'}${total.total > 0 ? ` por ${formatoMoneda(total.total, moneda)}` : ''}`}
        </button>
      </div>
    </form>
  )
}
