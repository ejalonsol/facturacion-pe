import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Campo, Cargando, Casilla, Encabezado, Input, Modal, Select, erroresDeApi } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoMoneda } from '../../lib/formato'
import type { ComprobanteVentaFila, DisponibleNota, ParametrosVenta } from '../../lib/types'
import { redondear2 } from '../compras/calculo'
import { listarComprobantes } from './api'
import { sumarDias, totalesVenta } from './calculo'
import { CLAVE_VENTAS, useDisponible, useEmitirNota, useParametrosVenta } from './hooks'
import { ResumenTotales, num } from './LineasVenta'
import { DetalleComprobante, columnasComprobante } from './ComprobantesPage'

/** Listado de notas; con ?comprobante=ID o ?nueva, el formulario para emitir una. */
export function NotasPage() {
  const [params, setParams] = useSearchParams()
  const [abierta, setAbierta] = useState<number | null>(null)
  const origen = params.get('comprobante')
  if (origen != null || params.has('nueva')) {
    return <NuevaNota comprobanteId={origen ? Number(origen) : null} onElegir={(id) => setParams({ comprobante: String(id) })} />
  }
  return (
    <>
      <Encabezado titulo="Notas de crédito y débito"
        descripcion="Corrigen un comprobante emitido: la de crédito lo reduce (y devuelve mercadería si corresponde); la de débito lo aumenta."
        accion={<button type="button" className="btn-pri" onClick={() => setParams({ nueva: '' })}>+ Nueva nota</button>} />
      <TablaPaginada<ComprobanteVentaFila>
        clave={[CLAVE_VENTAS, 'notas']}
        cargar={(q, page) => listarComprobantes(q, page, { notas: true })}
        placeholder="Cliente, documento o serie-número"
        vacio="Aún no hay notas emitidas."
        onFila={(c) => setAbierta(c.id)}
        columnas={columnasComprobante}
      />
      <Modal abierto={abierta != null} titulo="Nota" onCerrar={() => setAbierta(null)} ancho="w-[min(1000px,96vw)]">
        {abierta != null && <DetalleComprobante id={abierta} onAbrir={setAbierta} />}
      </Modal>
    </>
  )
}

const buscarOrigen = (q: string) =>
  listarComprobantes(q, 0, { notas: false, estado: 'EMITIDO' }, 15).then((p) => p.content)

/** Una fila de la nota: sobre una línea del comprobante o un concepto libre. */
interface FilaNota {
  clave: number
  /** Número de línea del comprobante, o '' para un concepto libre. */
  linea: number | ''
  descripcion: string
  afectacion: string
  cantidad: string
  precio: string
}
let claveFila = 1

function NuevaNota({ comprobanteId, onElegir }: { comprobanteId: number | null; onElegir: (id: number) => void }) {
  const parametros = useParametrosVenta()
  const disponible = useDisponible(comprobanteId)
  if (parametros.isLoading || (comprobanteId != null && disponible.isLoading)) return <Cargando />
  if (parametros.error) return <Aviso>{(parametros.error as Error).message}</Aviso>
  return (
    <>
      <Encabezado titulo="Nueva nota" descripcion="Elige el comprobante que corriges y el motivo según los catálogos 09 y 10 de SUNAT." />
      <section className="tarjeta mb-6 p-5">
        <Campo etiqueta="Comprobante que modifica" htmlFor="n_origen">
          <BuscadorRemoto<ComprobanteVentaFila> id="n_origen" clave="comprobantes-origen" buscar={buscarOrigen}
            valor={disponible.data?.comprobante ?? null} onElegir={(c) => c && onElegir(c.id)}
            texto={(c) => `${c.tipoDescripcion} ${c.referencia}`}
            detalle={(c) => `${fechaLocal(c.fechaEmision)} · ${c.clienteNombre} · ${formatoMoneda(c.total, c.moneda)}`}
            placeholder="Serie-número o cliente" autoFocus={comprobanteId == null} />
        </Campo>
      </section>
      {disponible.error && <Aviso>{(disponible.error as Error).message}</Aviso>}
      {disponible.data && <FormularioNota key={comprobanteId} d={disponible.data} p={parametros.data!} />}
      {comprobanteId == null && (
        <div className="flex justify-end"><Link to="/ventas/notas" className="btn-sec">Cancelar</Link></div>
      )}
    </>
  )
}

function FormularioNota({ d, p }: { d: DisponibleNota; p: ParametrosVenta }) {
  const navegar = useNavigate()
  const emitir = useEmitirNota()
  const origen = d.comprobante
  const letra = origen.serie[0]
  const [tipo, setTipo] = useState<'07' | '08'>('07')
  const [motivo, setMotivo] = useState('')
  const [serie, setSerie] = useState('')
  const [fecha, setFecha] = useState(p.hoy)
  const [sustento, setSustento] = useState('')
  const [cantidades, setCantidades] = useState<Record<number, string>>({})
  const [filas, setFilas] = useState<FilaNota[]>([])
  const [enviar, setEnviar] = useState(false)
  const [correo, setCorreo] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const series = p.series.filter((s) => s.tipoComprobante === tipo && s.serie.startsWith(letra))
  const serieElegida = series.some((s) => s.serie === serie) ? serie : series[0]?.serie ?? ''
  const motivos = tipo === '07' ? p.motivosCredito : p.motivosDebito.map((m) => ({ ...m, alcance: 'IMPORTE' as const, devuelveStock: false }))
  const elegido = motivos.find((m) => m.codigo === motivo) ?? null
  const alcance = elegido?.alcance ?? null
  const afectaciones = tipo === '07' ? [...new Set(d.lineas.map((l) => l.afectacion))] : p.afectaciones.map((a) => a.codigo)
  const nombreAfectacion = (c: string) => p.afectaciones.find((a) => a.codigo === c)?.descripcion ?? c
  const tasa = p.tasaIgv

  // Cambiar de tipo o de motivo vacía lo escrito: cada alcance pide líneas distintas.
  useEffect(() => { setMotivo('') }, [tipo])
  useEffect(() => {
    setCantidades({})
    setFilas(alcance === 'IMPORTE' ? [{ clave: claveFila++, linea: '', descripcion: '', afectacion: afectaciones[0] ?? '10', cantidad: '1', precio: '' }] : [])
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [motivo])

  // Las líneas que irán en la nota, para la vista previa y el envío.
  const porItem = d.lineas
    .filter((l) => num(cantidades[l.numero] ?? '') > 0)
    .map((l) => ({ lineaOrigen: l.numero, cantidad: num(cantidades[l.numero]), precioUnitario: l.precioUnitario, afectacion: l.afectacion }))
  const porImporte = filas.filter((f) => num(f.cantidad) > 0 && num(f.precio) > 0).map((f) => {
    const base = f.linea === '' ? null : d.lineas.find((l) => l.numero === f.linea)!
    return { lineaOrigen: base?.numero, descripcion: base ? undefined : f.descripcion.trim(), afectacion: base ? base.afectacion : f.afectacion,
      cantidad: num(f.cantidad), precioUnitario: num(f.precio) }
  })
  const previa = alcance === 'TOTAL'
    ? d.lineas.map((l) => ({ cantidad: l.cantidad, precioUnitario: l.precioUnitario, afectacion: l.afectacion }))
    : alcance === 'ITEM' ? porItem : alcance === 'IMPORTE' ? porImporte : []
  const total = totalesVenta(previa, tasa)
  const excede = tipo === '07' && total.total > d.porAcreditar

  const enviarForm = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    if (!serieElegida) return setError(`No hay una serie activa de ${tipo === '07' ? 'notas de crédito' : 'notas de débito'} que empiece por ${letra}`)
    if (!elegido) return setError('Elige el motivo')
    if (!sustento.trim()) return setError('Explica el sustento de la nota')
    if (alcance === 'TOTAL' && d.acreditado > 0) return setError('Ya hay notas de crédito sobre este comprobante: usa una devolución por ítem o un descuento')
    if (alcance === 'ITEM') {
      if (porItem.length === 0) return setError('Indica la cantidad que se devuelve de al menos una línea')
      const pasada = d.lineas.find((l) => num(cantidades[l.numero] ?? '') > l.porDevolver)
      if (pasada) return setError(`De la línea ${pasada.numero} quedan ${formatoCantidad(pasada.porDevolver)} por devolver`)
    }
    if (alcance === 'IMPORTE') {
      if (porImporte.length === 0) return setError('Agrega al menos una línea con cantidad y precio')
      if (porImporte.some((l) => l.lineaOrigen == null && !l.descripcion)) return setError('Describe cada concepto libre')
    }
    if (excede) return setError(`La nota no puede pasar de ${formatoMoneda(d.porAcreditar, origen.moneda)}, lo que queda por acreditar`)
    if (enviar && !/^\S+@\S+\.\S+$/.test(correo.trim())) return setError('Indica un correo válido para el envío')
    setEnviando(true)
    try {
      const n = await emitir.mutateAsync({
        comprobanteId: origen.id, tipoComprobante: tipo, serie: serieElegida, fechaEmision: fecha, motivo, sustento: sustento.trim(),
        lineas: alcance === 'ITEM' ? porItem.map(({ lineaOrigen, cantidad }) => ({ lineaOrigen, cantidad }))
          : alcance === 'IMPORTE' ? porImporte : [],
        enviarA: enviar ? correo.trim() : undefined,
      })
      navegar('/ventas/comprobantes', { state: { emitida: `${n.tipoDescripcion} ${n.referencia}`, id: n.id } })
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  const cambiarFila = (clave: number, cambio: Partial<FilaNota>) => setFilas((fs) => fs.map((f) => (f.clave === clave ? { ...f, ...cambio } : f)))

  return (
    <form onSubmit={enviarForm} noValidate>
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}
      <section className="tarjeta mb-6 space-y-4 p-5">
        <p className="text-sm text-tenue">
          {origen.clienteNombre} · total {formatoMoneda(d.total, origen.moneda)}
          {d.acreditado > 0 && <> · ya acreditado {formatoMoneda(d.acreditado, origen.moneda)} · queda {formatoMoneda(d.porAcreditar, origen.moneda)}</>}
        </p>
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <Campo etiqueta="Tipo de nota" htmlFor="n_tipo">
            <Select id="n_tipo" value={tipo} onChange={(e) => setTipo(e.target.value as '07' | '08')}>
              <option value="07">Nota de crédito</option>
              <option value="08">Nota de débito</option>
            </Select>
          </Campo>
          <Campo etiqueta="Serie" htmlFor="n_serie" ayuda={series.length === 0 ? undefined : `Empieza por ${letra}, como el comprobante`}
            error={series.length === 0 ? `No hay una serie activa que empiece por ${letra}` : undefined}>
            <Select id="n_serie" value={serieElegida} onChange={(e) => setSerie(e.target.value)} disabled={series.length === 0}>
              {series.map((s) => <option key={s.serie} value={s.serie}>{s.serie}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Fecha de emisión" htmlFor="n_fecha">
            <Input id="n_fecha" type="date" min={[origen.fechaEmision, sumarDias(p.hoy, -p.diasEmisionAtrasada)].sort().at(-1)} max={p.hoy}
              value={fecha} onChange={(e) => setFecha(e.target.value)} />
          </Campo>
          <Campo etiqueta="Motivo" htmlFor="n_motivo">
            <Select id="n_motivo" value={motivo} onChange={(e) => setMotivo(e.target.value)}>
              <option value="">Elige…</option>
              {motivos.map((m) => <option key={m.codigo} value={m.codigo}>{m.codigo} · {m.descripcion}</option>)}
            </Select>
          </Campo>
        </div>
        <Campo etiqueta="Sustento" htmlFor="n_sust" ayuda="Va impreso en la nota">
          <Input id="n_sust" maxLength={250} value={sustento} onChange={(e) => setSustento(e.target.value)} />
        </Campo>
        {elegido && tipo === '07' && (
          <Aviso tipo="info">{elegido.devuelveStock ? 'La mercadería vuelve al almacén al costo con que salió.' : 'Solo ajusta importes: no mueve el inventario.'}</Aviso>
        )}
      </section>

      {alcance === 'TOTAL' && (
        <section className="tarjeta mb-6 overflow-hidden">
          <h2 className="border-b border-borde px-4 py-3 font-semibold">Se acredita el comprobante completo</h2>
          <TablaOrigen d={d} />
        </section>
      )}

      {alcance === 'ITEM' && (
        <section className="tarjeta mb-6 overflow-hidden">
          <h2 className="border-b border-borde px-4 py-3 font-semibold">Cantidades que se devuelven</h2>
          <div className="overflow-x-auto">
            <table className="tabla min-w-[720px]">
              <thead><tr><th>Producto</th><th className="text-right">Vendido</th><th className="text-right">Por devolver</th>
                <th className="text-right">Precio</th><th className="w-36 text-right">Devuelve</th></tr></thead>
              <tbody>
                {d.lineas.map((l) => (
                  <tr key={l.numero}>
                    <td>{l.codigo && <span className="font-medium">{l.codigo} </span>}<span className="text-tenue">{l.descripcion}</span></td>
                    <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)}</td>
                    <td className="text-right tabular-nums">{formatoCantidad(l.porDevolver)}</td>
                    <td className="text-right tabular-nums">{formatoMoneda(l.precioUnitario, origen.moneda)}</td>
                    <td>
                      <Input aria-label={`Devuelve, línea ${l.numero}`} className="text-right tabular-nums" inputMode="decimal"
                        disabled={l.porDevolver <= 0} value={cantidades[l.numero] ?? ''} placeholder="0"
                        onChange={(e) => setCantidades((c) => ({ ...c, [l.numero]: e.target.value }))} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {alcance === 'IMPORTE' && (
        <section className="tarjeta mb-6 overflow-hidden">
          <h2 className="border-b border-borde px-4 py-3 font-semibold">{tipo === '07' ? 'Importes que se acreditan' : 'Importes que se cobran'}</h2>
          <div className="overflow-x-auto">
            <table className="tabla min-w-[860px]">
              <thead><tr><th className="w-64">Sobre</th><th>Descripción</th><th className="w-40">Afectación</th>
                <th className="w-24 text-right">Cantidad</th><th className="w-32 text-right">Precio con IGV</th><th className="w-12"><span className="sr-only">Quitar</span></th></tr></thead>
              <tbody>
                {filas.map((f, i) => (
                  <tr key={f.clave}>
                    <td>
                      <Select aria-label={`Sobre, fila ${i + 1}`} value={f.linea}
                        onChange={(e) => cambiarFila(f.clave, { linea: e.target.value === '' ? '' : Number(e.target.value) })}>
                        <option value="">Concepto libre</option>
                        {d.lineas.map((l) => <option key={l.numero} value={l.numero}>Línea {l.numero}: {l.codigo ?? l.descripcion}</option>)}
                      </Select>
                    </td>
                    <td>
                      {f.linea === ''
                        ? <Input aria-label={`Descripción, fila ${i + 1}`} maxLength={250} value={f.descripcion}
                            placeholder={tipo === '07' ? 'Descuento por pronto pago' : 'Intereses por mora'}
                            onChange={(e) => cambiarFila(f.clave, { descripcion: e.target.value })} />
                        : <span className="text-tenue">{d.lineas.find((l) => l.numero === f.linea)?.descripcion}</span>}
                    </td>
                    <td>
                      {f.linea === ''
                        ? <Select aria-label={`Afectación, fila ${i + 1}`} value={f.afectacion} onChange={(e) => cambiarFila(f.clave, { afectacion: e.target.value })}>
                            {afectaciones.map((a) => <option key={a} value={a}>{nombreAfectacion(a)}</option>)}
                          </Select>
                        : <span className="text-tenue">{nombreAfectacion(d.lineas.find((l) => l.numero === f.linea)!.afectacion)}</span>}
                    </td>
                    <td><Input aria-label={`Cantidad, fila ${i + 1}`} className="text-right tabular-nums" inputMode="decimal" value={f.cantidad}
                      onChange={(e) => cambiarFila(f.clave, { cantidad: e.target.value })} /></td>
                    <td><Input aria-label={`Precio, fila ${i + 1}`} className="text-right tabular-nums" inputMode="decimal" value={f.precio} placeholder="0.00"
                      onChange={(e) => cambiarFila(f.clave, { precio: e.target.value })} /></td>
                    <td><button type="button" className="btn-ghost px-2 text-lg" aria-label={`Quitar fila ${i + 1}`} disabled={filas.length === 1}
                      onClick={() => setFilas((fs) => fs.filter((x) => x.clave !== f.clave))}>×</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="border-t border-borde p-4">
            <button type="button" className="btn-sec"
              onClick={() => setFilas((fs) => [...fs, { clave: claveFila++, linea: '', descripcion: '', afectacion: afectaciones[0] ?? '10', cantidad: '1', precio: '' }])}>
              + Agregar fila
            </button>
          </div>
        </section>
      )}

      {alcance && (
        <div className="mb-6 flex justify-end">
          <div className="tarjeta p-4">
            <ResumenTotales operaciones={total.operaciones} igv={total.igv} total={total.total} moneda={origen.moneda} tasaIgv={tasa}
              extra={tipo === '07' ? [{ etiqueta: 'Queda por acreditar', valor: formatoMoneda(redondear2(d.porAcreditar - total.total), origen.moneda) }] : undefined} />
            {excede && <p className="mt-2 text-sm text-peligro">Pasa de lo que queda por acreditar</p>}
          </div>
        </div>
      )}

      <section className="tarjeta mb-6 space-y-3 p-5">
        <Casilla texto="Enviar el PDF por correo al emitir" checked={enviar} disabled={!p.correoConfigurado} onChange={(e) => setEnviar(e.target.checked)} />
        {enviar && (
          <Campo etiqueta="Correo del cliente" htmlFor="n_correo">
            <Input id="n_correo" type="email" maxLength={150} value={correo} onChange={(e) => setCorreo(e.target.value)} />
          </Campo>
        )}
      </section>

      <div className="flex flex-wrap justify-end gap-2">
        <Link to="/ventas/notas" className="btn-sec">Cancelar</Link>
        <button type="submit" className="btn-pri" disabled={enviando || !alcance || series.length === 0}>
          {enviando ? 'Emitiendo…' : `Emitir nota de ${tipo === '07' ? 'crédito' : 'débito'}`}
        </button>
      </div>
    </form>
  )
}

function TablaOrigen({ d }: { d: DisponibleNota }) {
  return (
    <div className="overflow-x-auto">
      <table className="tabla">
        <thead><tr><th>Producto</th><th className="text-right">Cantidad</th><th className="text-right">Precio</th></tr></thead>
        <tbody>
          {d.lineas.map((l) => (
            <tr key={l.numero}>
              <td>{l.codigo && <span className="font-medium">{l.codigo} </span>}<span className="text-tenue">{l.descripcion}</span></td>
              <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)}</td>
              <td className="text-right tabular-nums">{formatoMoneda(l.precioUnitario, d.comprobante.moneda)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
