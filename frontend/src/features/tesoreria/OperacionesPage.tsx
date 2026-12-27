import { useEffect, useState, type FormEvent } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { Anulacion } from '../../components/Anulacion'
import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { EFECTIVO, MedioPago } from '../../components/MedioPago'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Campo, Cargando, Dato, Encabezado, Etiqueta, Input, Modal, Select, erroresDeApi } from '../../components/ui'
import { fechaLocal, formatoMoneda } from '../../lib/formato'
import type { CuentaFila, OperacionFila, TipoCuenta, TipoOperacion } from '../../lib/types'
import { redondear2 } from '../compras/calculo'
import { listarCuentas, listarOperaciones } from './api'
import { TEXTOS } from './CuentasPage'
import { CLAVE_TESORERIA, useAnularOperacion, useCuenta, useCuentasPendientes, useOperacion, useParametrosTesoreria, useRegistrarOperacion } from './hooks'

const CUENTA: Record<TipoOperacion, TipoCuenta> = { COBRO: 'COBRAR', PAGO: 'PAGAR' }

/** Cobros o pagos; con ?nuevo (y opcionalmente &cuenta=ID), el formulario para registrar uno. */
export function OperacionesPage({ tipo }: { tipo: TipoOperacion }) {
  const t = TEXTOS[CUENTA[tipo]]
  const [params, setParams] = useSearchParams()
  const loc = useLocation()
  const registrada = (loc.state as { registrada?: string } | null)?.registrada
  const [estado, setEstado] = useState('VIGENTE')
  const [desde, setDesde] = useState('')
  const [hasta, setHasta] = useState('')
  const [abierta, setAbierta] = useState<number | null>(null)
  const filtro = { estado: estado || undefined, desde: desde || undefined, hasta: hasta || undefined }

  if (params.has('nuevo')) {
    const cuenta = Number(params.get('cuenta'))
    return <NuevaOperacion tipo={tipo} cuentaInicial={cuenta > 0 ? cuenta : null} />
  }
  return (
    <>
      <Encabezado titulo={t.operaciones}
        descripcion={tipo === 'COBRO'
          ? 'Lo cobrado a clientes: total o parcial, a uno o varios comprobantes. Anular un cobro devuelve el saldo.'
          : 'Lo pagado a proveedores: total o parcial, a una o varias compras. Anular un pago devuelve el saldo.'}
        accion={<button type="button" className="btn-pri" onClick={() => setParams({ nuevo: '' })}>+ Registrar {t.operacion}</button>} />
      {registrada && <div className="mb-4"><Aviso tipo="ok">Se registró {registrada}.</Aviso></div>}
      <TablaPaginada<OperacionFila>
        clave={[CLAVE_TESORERIA, 'operaciones', tipo, filtro]}
        cargar={(q, page) => listarOperaciones(tipo, q, page, filtro)}
        placeholder={`${t.tercero}, documento o n.º de operación`}
        vacio={`Aún no hay ${t.operaciones.toLowerCase()}.`}
        onFila={(o) => setAbierta(o.id)}
        filtros={
          <>
            <Select aria-label="Estado" className="w-auto" value={estado} onChange={(e) => setEstado(e.target.value)}>
              <option value="VIGENTE">Vigentes</option>
              <option value="ANULADA">Anulados</option>
              <option value="">Todos</option>
            </Select>
            <Input type="date" aria-label="Desde" className="w-auto" value={desde} onChange={(e) => setDesde(e.target.value)} />
            <Input type="date" aria-label="Hasta" className="w-auto" value={hasta} onChange={(e) => setHasta(e.target.value)} />
          </>
        }
        columnas={[
          { titulo: 'Fecha', celda: (o) => <span className="tabular-nums">{fechaLocal(o.fecha)}</span> },
          { titulo: t.tercero, celda: (o) => <div><div>{o.terceroNombre}</div><div className="text-xs tabular-nums text-tenue">{o.terceroDocumento ?? 'Sin documento'}</div></div> },
          { titulo: 'Comprobantes', celda: (o) => <span className="tabular-nums">{o.comprobantes}</span> },
          { titulo: 'Medio', celda: (o) => <div><div>{o.medioDescripcion}</div>{o.numeroOperacion && <div className="text-xs text-tenue">{o.numeroOperacion}</div>}</div> },
          { titulo: 'Total', className: 'text-right', celda: (o) => <span className="font-medium tabular-nums">{formatoMoneda(o.total, o.moneda)}</span> },
          { titulo: 'Estado', celda: (o) => o.estado === 'ANULADA' ? <Etiqueta color="rojo">Anulado</Etiqueta>
            : o.inmediata ? <Etiqueta color="azul">Al contado</Etiqueta> : <Etiqueta color="verde">Vigente</Etiqueta> },
        ]}
      />
      <Modal abierto={abierta != null} titulo={tipo === 'COBRO' ? 'Cobro' : 'Pago'} onCerrar={() => setAbierta(null)} ancho="w-[min(720px,96vw)]">
        {abierta != null && <DetalleOperacion id={abierta} tipo={tipo} />}
      </Modal>
    </>
  )
}

function DetalleOperacion({ id, tipo }: { id: number; tipo: TipoOperacion }) {
  const { data, isLoading, error } = useOperacion(id)
  const anular = useAnularOperacion()
  if (isLoading) return <Cargando />
  if (error || !data) return <Aviso>{(error as Error)?.message ?? 'No se encontró'}</Aviso>
  const o = data.operacion
  const m = (n: number) => formatoMoneda(n, o.moneda)
  const que = tipo === 'COBRO' ? 'el cobro' : 'el pago'
  return (
    <div className="space-y-5">
      {o.estado === 'ANULADA' && <Aviso>Anulado: {data.motivoAnulacion}</Aviso>}
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Fecha">{fechaLocal(o.fecha)}</Dato>
        <Dato titulo={TEXTOS[CUENTA[tipo]].tercero}>{o.terceroNombre}<div className="text-tenue">{o.terceroDocumento ?? 'Sin documento'}</div></Dato>
        <Dato titulo="Medio">{o.medioDescripcion}{o.numeroOperacion && <div className="text-tenue">{o.numeroOperacion}</div>}</Dato>
        {data.observacion && <Dato titulo="Observación">{data.observacion}</Dato>}
        {o.inmediata && <Dato titulo="Origen">Registrado con el comprobante, al contado</Dato>}
      </dl>
      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead><tr><th>Comprobante</th><th className="text-right">Aplicado</th></tr></thead>
          <tbody>
            {data.aplicaciones.map((a) => (
              <tr key={a.numero}><td className="tabular-nums">{a.referencia}</td><td className="text-right tabular-nums">{m(a.monto)}</td></tr>
            ))}
          </tbody>
          <tfoot><tr><td className="font-semibold">Total</td><td className="text-right font-semibold tabular-nums">{m(o.total)}</td></tr></tfoot>
        </table>
      </div>
      {o.estado === 'VIGENTE' && (
        <Anulacion que={que}
          aviso={`Lo aplicado vuelve a quedar pendiente en ${data.aplicaciones.length === 1 ? 'el comprobante' : 'cada comprobante'}.`}
          onAnular={(motivo) => anular.mutateAsync({ id: o.id, motivo, version: data.version })} />
      )}
    </div>
  )
}

interface Fila {
  elegida: boolean
  monto: string
}

const num = (s: string) => (s.trim() === '' ? NaN : Number(s.replace(',', '.')))

function NuevaOperacion({ tipo, cuentaInicial }: { tipo: TipoOperacion; cuentaInicial: number | null }) {
  const cuentaTipo = CUENTA[tipo]
  const t = TEXTOS[cuentaTipo]
  const navegar = useNavigate()
  const parametros = useParametrosTesoreria()
  const registrar = useRegistrarOperacion()
  const inicial = useCuenta(cuentaInicial)
  const [primera, setPrimera] = useState<CuentaFila | null>(null)
  const [filas, setFilas] = useState<Record<number, Fila>>({})
  const [fecha, setFecha] = useState('')
  const [medio, setMedio] = useState(EFECTIVO)
  const [numero, setNumero] = useState('')
  const [observacion, setObservacion] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const elegir = (c: CuentaFila | null) => {
    setPrimera(c)
    setFilas(c ? { [c.id]: { elegida: true, monto: c.saldo.toFixed(2) } } : {})
  }
  useEffect(() => {
    if (inicial.data && primera == null) elegir(inicial.data.cuenta)
  }, [inicial.data]) // eslint-disable-line react-hooks/exhaustive-deps

  // Las demás pendientes del mismo tercero y moneda; clientes varios: solo la elegida.
  const documento = primera?.terceroDocumento ?? undefined
  const pendientes = useCuentasPendientes(cuentaTipo, { documento, moneda: primera?.moneda }, documento != null)
  const cuentas = documento != null ? pendientes.data?.content ?? (primera ? [primera] : []) : primera ? [primera] : []

  if (parametros.isLoading || (cuentaInicial != null && inicial.isLoading)) return <Cargando />
  if (parametros.error) return <Aviso>{(parametros.error as Error).message}</Aviso>
  const hoy = parametros.data!.hoy
  const fechaElegida = fecha || hoy

  const elegidas = cuentas.filter((c) => filas[c.id]?.elegida)
  const total = redondear2(elegidas.reduce((s, c) => s + (num(filas[c.id].monto) || 0), 0))
  const moneda = primera?.moneda ?? 'PEN'

  const cambiar = (c: CuentaFila, cambio: Partial<Fila>) =>
    setFilas((f) => ({ ...f, [c.id]: { ...(f[c.id] ?? { elegida: false, monto: c.saldo.toFixed(2) }), ...cambio } }))

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    if (elegidas.length === 0) return setError('Elige al menos un comprobante')
    const mala = elegidas.find((c) => !(num(filas[c.id].monto) > 0) || redondear2(num(filas[c.id].monto)) > c.saldo)
    if (mala) return setError(`El monto de ${mala.referencia} va de 0,01 a su saldo (${formatoMoneda(mala.saldo, mala.moneda)})`)
    if (fechaElegida > hoy) return setError(`La fecha del ${t.operacion} no puede ser futura`)
    setEnviando(true)
    try {
      const o = await registrar.mutateAsync({
        tipo, fecha: fechaElegida, medio, numeroOperacion: medio !== EFECTIVO && numero.trim() ? numero.trim() : undefined,
        observacion: observacion.trim() || undefined,
        aplicaciones: elegidas.map((c) => ({ cuentaId: c.id, monto: redondear2(num(filas[c.id].monto)) })),
      })
      navegar(t.ruta, { replace: true, state: { registrada: `el ${t.operacion} de ${formatoMoneda(o.operacion.total, o.operacion.moneda)}` } })
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form onSubmit={enviar} noValidate>
      <Encabezado titulo={`Registrar ${t.operacion}`}
        descripcion={`Elige un comprobante con saldo: se listan los demás pendientes del mismo ${t.tercero.toLowerCase()} y moneda para aplicarles el ${t.operacion}, total o parcial.`} />
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}

      <section className="tarjeta mb-6 grid gap-4 p-5 md:grid-cols-2 xl:grid-cols-4">
        <div className="md:col-span-2">
          <Campo etiqueta="Comprobante" htmlFor="o_cuenta">
            <BuscadorRemoto<CuentaFila> id="o_cuenta" clave={`${CLAVE_TESORERIA}-buscar-${cuentaTipo}`} valor={primera} onElegir={elegir}
              buscar={(q) => listarCuentas(cuentaTipo, q, 0, { pendientes: true }, 15).then((p) => p.content)}
              texto={(c) => `${c.referencia} · ${c.terceroNombre}`}
              detalle={(c) => `Saldo ${formatoMoneda(c.saldo, c.moneda)} · vence ${fechaLocal(c.vencimiento)}`}
              placeholder={`Busca por ${t.tercero.toLowerCase()}, documento o serie-número`} autoFocus={cuentaInicial == null} />
          </Campo>
        </div>
        <Campo etiqueta="Fecha" htmlFor="o_fecha">
          <Input id="o_fecha" type="date" max={hoy} value={fechaElegida} onChange={(e) => setFecha(e.target.value)} />
        </Campo>
        <MedioPago id="o_medio" etiqueta="Medio" medios={parametros.data!.mediosPago} medio={medio} numero={numero}
          onMedio={setMedio} onNumero={setNumero} />
        <div className="md:col-span-2">
          <Campo etiqueta="Observación" htmlFor="o_obs">
            <Input id="o_obs" maxLength={300} value={observacion} onChange={(e) => setObservacion(e.target.value)} />
          </Campo>
        </div>
      </section>

      {primera && (
        <section className="tarjeta mb-6 overflow-hidden">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-borde px-4 py-3">
            <h2 className="font-semibold">{primera.terceroNombre}</h2>
            <span className="text-sm text-tenue">
              {documento == null ? 'Sin documento: solo este comprobante' : `Pendientes en ${moneda === 'USD' ? 'dólares' : 'soles'}`}
            </span>
          </div>
          {pendientes.isLoading && documento != null ? <Cargando /> : (
            <div className="overflow-x-auto">
              <table className="tabla min-w-[620px]">
                <thead>
                  <tr>
                    <th className="w-10"><span className="sr-only">Aplicar</span></th>
                    <th>Comprobante</th>
                    <th>Vence</th>
                    <th className="text-right">Saldo</th>
                    <th className="w-40 text-right">A aplicar</th>
                  </tr>
                </thead>
                <tbody>
                  {cuentas.map((c) => {
                    const f = filas[c.id]
                    return (
                      <tr key={c.id}>
                        <td><input type="checkbox" className="casilla" aria-label={`Aplicar a ${c.referencia}`}
                          checked={!!f?.elegida} onChange={(e) => cambiar(c, { elegida: e.target.checked })} /></td>
                        <td className="font-medium tabular-nums">{c.referencia}</td>
                        <td className="tabular-nums">{fechaLocal(c.vencimiento)}
                          {c.diasVencido > 0 && <span className="ml-2"><Etiqueta color="rojo">{c.diasVencido} d</Etiqueta></span>}</td>
                        <td className="text-right tabular-nums">{formatoMoneda(c.saldo, c.moneda)}</td>
                        <td className="text-right">
                          <Input aria-label={`Monto para ${c.referencia}`} inputMode="decimal" className="text-right tabular-nums"
                            disabled={!f?.elegida} value={f?.monto ?? c.saldo.toFixed(2)} onChange={(e) => cambiar(c, { monto: e.target.value })} />
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}

      <div className="flex flex-wrap items-center justify-end gap-4">
        <span className="text-lg">Total del {t.operacion}: <span className="font-semibold tabular-nums">{formatoMoneda(total, moneda)}</span></span>
        <button type="button" className="btn-sec" onClick={() => navegar(t.ruta)}>Cancelar</button>
        <button type="submit" className="btn-pri" disabled={enviando || elegidas.length === 0}>
          {enviando ? 'Registrando…' : `Registrar ${t.operacion}`}
        </button>
      </div>
    </form>
  )
}
