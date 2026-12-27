import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Campo, Cargando, Dato, Encabezado, Etiqueta, Input, Modal, Select, erroresDeApi } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoMoneda } from '../../lib/formato'
import type { CotizacionFila, EstadoCotizacion, Tercero } from '../../lib/types'
import { useTipoCambioDelDia } from '../compras/hooks'
import { listarCotizaciones, pdfCotizacion } from './api'
import { abrirPdf, sumarDias, totalesVenta } from './calculo'
import { CampoCliente } from './ClienteVenta'
import { CLAVE_COTIZACIONES, useAnularCotizacion, useCotizacion, useCrearCotizacion, useParametrosVenta } from './hooks'
import { LineasVenta, ResumenTotales, lineaLista, lineaVacia, num, precioDe, type LineaEditable } from './LineasVenta'

const ESTADOS: Record<EstadoCotizacion, { texto: string; color: 'verde' | 'azul' | 'rojo' | 'gris' }> = {
  VIGENTE: { texto: 'Vigente', color: 'verde' },
  FACTURADA: { texto: 'Facturada', color: 'azul' },
  ANULADA: { texto: 'Anulada', color: 'rojo' },
  VENCIDA: { texto: 'Vencida', color: 'gris' },
}
const EstadoCot = ({ estado }: { estado: EstadoCotizacion }) => <Etiqueta color={ESTADOS[estado].color}>{ESTADOS[estado].texto}</Etiqueta>

/** Listado de cotizaciones; con ?nueva, el formulario. */
export function CotizacionesPage() {
  const [params, setParams] = useSearchParams()
  const [estado, setEstado] = useState('')
  const [abierta, setAbierta] = useState<number | null>(null)
  const [creada, setCreada] = useState<{ id: number; referencia: string } | null>(null)
  if (params.has('nueva')) {
    return <NuevaCotizacion onCreada={(c) => { setCreada(c); setParams({}) }} />
  }
  const filtro = { estado: estado || undefined }
  return (
    <>
      <Encabezado titulo="Cotizaciones" descripcion="Propuestas de precio para el cliente. No mueven el inventario; al aceptarlas se convierten en factura o boleta."
        accion={<button type="button" className="btn-pri" onClick={() => setParams({ nueva: '' })}>+ Nueva cotización</button>} />
      {creada && (
        <div className="mb-4">
          <Aviso tipo="ok">Se creó la cotización {creada.referencia}.{' '}
            <button type="button" className="underline" onClick={() => setAbierta(creada.id)}>Verla</button>
          </Aviso>
        </div>
      )}
      <TablaPaginada<CotizacionFila>
        clave={[CLAVE_COTIZACIONES, 'lista', filtro]}
        cargar={(q, page) => listarCotizaciones(q, page, filtro)}
        placeholder="Cliente, documento o número"
        vacio="Aún no hay cotizaciones."
        onFila={(c) => setAbierta(c.id)}
        filtros={
          <Select aria-label="Estado" className="w-auto" value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todas</option>
            <option value="VIGENTE">Vigentes</option>
            <option value="FACTURADA">Facturadas</option>
            <option value="ANULADA">Anuladas</option>
          </Select>
        }
        columnas={[
          { titulo: 'Fecha', celda: (c) => <span className="tabular-nums">{fechaLocal(c.fecha)}</span> },
          { titulo: 'Número', celda: (c) => <span className="font-medium tabular-nums">{c.referencia}</span> },
          { titulo: 'Cliente', celda: (c) => <div><div>{c.clienteNombre}</div><div className="text-xs tabular-nums text-tenue">{c.clienteDocumento}</div></div> },
          { titulo: 'Válida hasta', celda: (c) => <span className="tabular-nums">{fechaLocal(c.validaHasta)}</span> },
          { titulo: 'Total', className: 'text-right', celda: (c) => <span className="tabular-nums">{formatoMoneda(c.total, c.moneda)}</span> },
          { titulo: 'Estado', celda: (c) => <EstadoCot estado={c.estado} /> },
        ]}
      />
      <Modal abierto={abierta != null} titulo="Cotización" onCerrar={() => setAbierta(null)} ancho="w-[min(900px,96vw)]">
        {abierta != null && <DetalleCotizacion id={abierta} />}
      </Modal>
    </>
  )
}

function DetalleCotizacion({ id }: { id: number }) {
  const { data: c, isLoading, error } = useCotizacion(id)
  const anular = useAnularCotizacion()
  const tasa = useParametrosVenta().data?.tasaIgv ?? 0.18
  const [errorAccion, setErrorAccion] = useState<string | null>(null)
  if (isLoading) return <Cargando />
  if (error || !c) return <Aviso>{(error as Error)?.message ?? 'No se encontró la cotización'}</Aviso>
  const operaciones = { '10': c.totales.opGravadas, '20': c.totales.opExoneradas, '30': c.totales.opInafectas, '40': c.totales.opExportacion }
  const pdf = () => {
    setErrorAccion(null)
    abrirPdf(() => pdfCotizacion(c.id)).catch((e: Error) => setErrorAccion(e.message))
  }
  const anularla = () => {
    setErrorAccion(null)
    anular.mutateAsync({ id: c.id, version: c.version }).catch((e: Error) => setErrorAccion(e.message))
  }
  return (
    <div className="space-y-5">
      {errorAccion && <Aviso>{errorAccion}</Aviso>}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xl font-semibold tabular-nums">{c.referencia}</p>
          <EstadoCot estado={c.estado} />
        </div>
        <div className="flex flex-wrap gap-2">
          <button type="button" className="btn-sec" onClick={pdf}>Ver PDF</button>
          {c.estado === 'VIGENTE' && <Link to={`/ventas/nueva?cotizacion=${c.id}`} className="btn-pri">Facturar</Link>}
        </div>
      </div>
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Fecha">{fechaLocal(c.fecha)}</Dato>
        <Dato titulo="Válida hasta">{fechaLocal(c.validaHasta)}</Dato>
        <Dato titulo="Cliente">{c.cliente.nombre}<div className="text-tenue">{c.cliente.tipoDocumentoDescripcion} {c.cliente.documento}</div></Dato>
        {c.observacion && <Dato titulo="Observación">{c.observacion}</Dato>}
      </dl>
      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead><tr><th>Producto</th><th className="text-right">Cantidad</th><th className="text-right">Precio</th><th className="text-right">Importe</th></tr></thead>
          <tbody>
            {c.lineas.map((l) => (
              <tr key={l.numero}>
                <td><span className="font-medium">{l.codigo}</span> <span className="text-tenue">{l.descripcion}</span></td>
                <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.precioUnitario, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.importe, c.moneda)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="flex justify-end">
        <ResumenTotales operaciones={operaciones} igv={c.totales.igv} total={c.totales.total} moneda={c.moneda} tasaIgv={tasa} />
      </div>
      {c.estado === 'VIGENTE' && (
        <div className="flex justify-end border-t border-borde pt-4">
          <button type="button" className="btn-sec text-peligro" disabled={anular.isPending} onClick={anularla}>Anular la cotización</button>
        </div>
      )}
    </div>
  )
}

function NuevaCotizacion({ onCreada }: { onCreada: (c: { id: number; referencia: string }) => void }) {
  const parametros = useParametrosVenta()
  const crear = useCrearCotizacion()
  const navegar = useNavigate()
  const [cliente, setCliente] = useState<Tercero | null>(null)
  const [nombreLibre, setNombreLibre] = useState('')
  const [moneda, setMoneda] = useState('PEN')
  const [validaHasta, setValidaHasta] = useState('')
  const [observacion, setObservacion] = useState('')
  const [lineas, setLineas] = useState<LineaEditable[]>([lineaVacia()])
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const p = parametros.data
  const hoy = p?.hoy ?? ''
  const enDolares = moneda === 'USD'
  const tc = useTipoCambioDelDia(hoy, enDolares)
  const tipoCambio = enDolares ? tc.data?.venta ?? null : 1
  if (parametros.isLoading) return <Cargando />
  if (parametros.error) return <Aviso>{(parametros.error as Error).message}</Aviso>
  const tasa = p!.tasaIgv
  const hasta = validaHasta || sumarDias(hoy, 15)
  const listas = lineas.filter((l) => lineaLista(l, tipoCambio))
  const total = totalesVenta(listas.map((l) => ({ cantidad: num(l.cantidad), precioUnitario: precioDe(l, tipoCambio), afectacion: l.producto!.afectacion.codigo })), tasa)

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    const llenas = lineas.filter((l) => l.producto)
    if (llenas.length === 0) return setError('Agrega al menos un producto')
    const mala = llenas.find((l) => !lineaLista(l, tipoCambio))
    if (mala) return setError(`Revisa la cantidad y el precio de ${mala.producto!.codigo}`)
    if (enDolares && tipoCambio == null) return setError('Registra el tipo de cambio de hoy para cotizar en dólares')
    setEnviando(true)
    try {
      const c = await crear.mutateAsync({
        validaHasta: hasta, clienteId: cliente?.id, clienteNombre: !cliente && nombreLibre.trim() ? nombreLibre.trim() : undefined,
        moneda, observacion: observacion.trim() || undefined,
        lineas: llenas.map((l) => ({ productoId: l.producto!.id, cantidad: num(l.cantidad), precioUnitario: l.precio.trim() === '' ? undefined : num(l.precio) })),
      })
      onCreada({ id: c.id, referencia: c.referencia })
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Encabezado titulo="Nueva cotización" descripcion="Con los precios de lista de hoy, que puedes ajustar. No reserva stock." />
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}
      <section className="tarjeta mb-6 space-y-4 p-5">
        <CampoCliente cliente={cliente} setCliente={setCliente} nombreLibre={nombreLibre} setNombreLibre={setNombreLibre} admiteVarios
          ayuda="Vacío: clientes varios. Para facturarla después, elige un cliente con RUC" />
        <div className="grid gap-4 md:grid-cols-3">
          <Campo etiqueta="Válida hasta" htmlFor="q_hasta" ayuda="Hasta 90 días">
            <Input id="q_hasta" type="date" min={hoy} max={sumarDias(hoy, 90)} value={hasta} onChange={(e) => setValidaHasta(e.target.value)} />
          </Campo>
          <Campo etiqueta="Moneda" htmlFor="q_mon" error={enDolares && !tc.isLoading && tipoCambio == null ? 'No hay tipo de cambio de hoy' : undefined}>
            <Select id="q_mon" value={moneda} onChange={(e) => setMoneda(e.target.value)}>
              {p!.monedas.map((m) => <option key={m.codigo} value={m.codigo}>{m.descripcion}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Observación" htmlFor="q_obs">
            <Input id="q_obs" maxLength={300} value={observacion} onChange={(e) => setObservacion(e.target.value)} placeholder="Condiciones, plazo de entrega…" />
          </Campo>
        </div>
      </section>
      <section className="tarjeta mb-6 overflow-hidden">
        <h2 className="border-b border-borde px-4 py-3 font-semibold">Productos</h2>
        <LineasVenta lineas={lineas} setLineas={setLineas} moneda={moneda} tipoCambio={tipoCambio} tasaIgv={tasa} />
        <div className="flex flex-wrap items-start justify-between gap-6 border-t border-borde p-4">
          <button type="button" className="btn-sec" onClick={() => setLineas((ls) => [...ls, lineaVacia()])}>+ Agregar producto</button>
          <ResumenTotales operaciones={total.operaciones} igv={total.igv} total={total.total} moneda={moneda} tasaIgv={tasa} />
        </div>
      </section>
      <div className="flex flex-wrap justify-end gap-2">
        <button type="button" className="btn-sec" onClick={() => navegar('/ventas/cotizaciones')}>Cancelar</button>
        <button type="submit" className="btn-pri" disabled={enviando}>{enviando ? 'Guardando…' : 'Crear cotización'}</button>
      </div>
    </form>
  )
}
