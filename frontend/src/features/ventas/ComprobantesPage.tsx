import { useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { Anulacion } from '../../components/Anulacion'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Dato, Encabezado, Etiqueta, Input, Modal, Select } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoMoneda, formatoSoles } from '../../lib/formato'
import type { ComprobanteVenta, ComprobanteVentaFila } from '../../lib/types'
import { useAlmacenes } from '../inventario/hooks'
import { listarComprobantes, pdfComprobante } from './api'
import { abrirPdf } from './calculo'
import { ResumenTotales } from './LineasVenta'
import { CLAVE_VENTAS, useAnularComprobante, useComprobante, useEnviarComprobante, useEnvios, useParametrosVenta } from './hooks'

export const TIPOS_VENTA = [
  { codigo: '01', texto: 'Facturas' }, { codigo: '03', texto: 'Boletas' },
  { codigo: '07', texto: 'Notas de crédito' }, { codigo: '08', texto: 'Notas de débito' },
]

export function EstadoVenta({ estado }: { estado: string }) {
  return estado === 'ANULADO' ? <Etiqueta color="rojo">Anulado</Etiqueta> : <Etiqueta color="verde">Emitido</Etiqueta>
}

/** Columnas comunes del listado de comprobantes y del de notas. */
export const columnasComprobante = [
  { titulo: 'Fecha', celda: (c: ComprobanteVentaFila) => <span className="tabular-nums">{fechaLocal(c.fechaEmision)}</span> },
  {
    titulo: 'Comprobante',
    celda: (c: ComprobanteVentaFila) => (
      <div><span className="text-tenue">{c.tipoDescripcion}</span> <span className="font-medium tabular-nums">{c.referencia}</span>
        {c.motivo && <div className="text-xs text-tenue">{c.motivo}</div>}</div>
    ),
  },
  { titulo: 'Cliente', celda: (c: ComprobanteVentaFila) => <div><div>{c.clienteNombre}</div><div className="text-xs tabular-nums text-tenue">{c.clienteDocumento}</div></div> },
  { titulo: 'Total', className: 'text-right', celda: (c: ComprobanteVentaFila) => <span className="tabular-nums">{formatoMoneda(c.total, c.moneda)}</span> },
  { titulo: 'Estado', celda: (c: ComprobanteVentaFila) => <EstadoVenta estado={c.estado} /> },
]

export function ComprobantesPage() {
  const loc = useLocation()
  const recien = loc.state as { emitida?: string; id?: number } | null
  const [tipo, setTipo] = useState('')
  const [estado, setEstado] = useState('')
  const [desde, setDesde] = useState('')
  const [hasta, setHasta] = useState('')
  const [abierto, setAbierto] = useState<number | null>(null)
  const { puede } = useAuth()
  const filtro = { tipo: tipo || undefined, estado: estado || undefined, desde: desde || undefined, hasta: hasta || undefined }

  return (
    <>
      <Encabezado titulo="Comprobantes de venta" descripcion="Facturas, boletas y sus notas. Un comprobante emitido no se edita: se corrige con una nota."
        accion={puede('VENDEDOR') ? <Link to="/ventas/nueva" className="btn-pri">+ Nueva factura o boleta</Link> : undefined} />
      {recien?.emitida && (
        <div className="mb-4">
          <Aviso tipo="ok">Se emitió {recien.emitida}.{' '}
            {recien.id != null && <button type="button" className="underline" onClick={() => setAbierto(recien.id!)}>Ver el comprobante</button>}
          </Aviso>
        </div>
      )}
      <TablaPaginada<ComprobanteVentaFila>
        clave={[CLAVE_VENTAS, 'lista', filtro]}
        cargar={(q, page) => listarComprobantes(q, page, filtro)}
        placeholder="Cliente, documento o serie-número"
        vacio="Aún no hay comprobantes emitidos."
        onFila={(c) => setAbierto(c.id)}
        filtros={
          <>
            <Select aria-label="Tipo" className="w-auto" value={tipo} onChange={(e) => setTipo(e.target.value)}>
              <option value="">Todos</option>
              {TIPOS_VENTA.map((t) => <option key={t.codigo} value={t.codigo}>{t.texto}</option>)}
            </Select>
            <Select aria-label="Estado" className="w-auto" value={estado} onChange={(e) => setEstado(e.target.value)}>
              <option value="">Emitidos y anulados</option>
              <option value="EMITIDO">Emitidos</option>
              <option value="ANULADO">Anulados</option>
            </Select>
            <Input type="date" aria-label="Desde" className="w-auto" value={desde} onChange={(e) => setDesde(e.target.value)} />
            <Input type="date" aria-label="Hasta" className="w-auto" value={hasta} onChange={(e) => setHasta(e.target.value)} />
          </>
        }
        columnas={columnasComprobante}
      />
      <Modal abierto={abierto != null} titulo="Comprobante de venta" onCerrar={() => setAbierto(null)} ancho="w-[min(1000px,96vw)]">
        {abierto != null && <DetalleComprobante id={abierto} onAbrir={setAbierto} />}
      </Modal>
    </>
  )
}

/** Detalle con todo lo que se hace con un comprobante: PDF, correo, notas y anulación. */
export function DetalleComprobante({ id, onAbrir }: { id: number; onAbrir: (id: number) => void }) {
  const { data: c, isLoading, error } = useComprobante(id)
  const { porId } = useAlmacenes()
  const { puede } = useAuth()
  const anular = useAnularComprobante()
  const tasa = useParametrosVenta().data?.tasaIgv ?? 0.18
  const [errorPdf, setErrorPdf] = useState<string | null>(null)
  if (isLoading) return <Cargando />
  if (error || !c) return <Aviso>{(error as Error)?.message ?? 'No se encontró el comprobante'}</Aviso>
  const almacen = c.almacenId != null ? porId.get(c.almacenId) : null
  const esNota = c.tipoComprobante === '07' || c.tipoComprobante === '08'
  const vigente = c.estado === 'EMITIDO'
  const notasVigentes = c.notas.filter((n) => n.estado === 'EMITIDO')
  const operaciones = { '10': c.totales.opGravadas, '20': c.totales.opExoneradas, '30': c.totales.opInafectas, '40': c.totales.opExportacion }

  const pdf = () => {
    setErrorPdf(null)
    abrirPdf(() => pdfComprobante(c.id)).catch((e: Error) => setErrorPdf(e.message))
  }

  return (
    <div className="space-y-5">
      {c.estado === 'ANULADO' && <Aviso>Anulado el {fechaLocal(c.anuladoEn ?? '')}: {c.motivoAnulacion}</Aviso>}
      {errorPdf && <Aviso>{errorPdf}</Aviso>}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm text-tenue">{c.tipoDescripcion}</p>
          <p className="text-xl font-semibold tabular-nums">{c.referencia}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button type="button" className="btn-sec" onClick={pdf}>Ver PDF</button>
          {!esNota && vigente && puede('CONTADOR') && (
            <Link to={`/ventas/notas?comprobante=${c.id}`} className="btn-sec">Emitir nota</Link>
          )}
        </div>
      </div>
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Fecha de emisión">{fechaLocal(c.fechaEmision)}</Dato>
        <Dato titulo="Cliente">{c.cliente.nombre}<div className="text-tenue">{c.cliente.tipoDocumentoDescripcion} {c.cliente.documento}</div></Dato>
        <Dato titulo="Moneda">{c.moneda === 'USD' ? `Dólares · TC ${c.tipoCambio.toFixed(3)}` : 'Soles'}</Dato>
        {!esNota && <Dato titulo="Forma de pago">{c.formaPago === 'CREDITO' ? `Crédito · ${c.cuotas.length} cuota${c.cuotas.length === 1 ? '' : 's'}` : 'Contado'}</Dato>}
        {almacen && <Dato titulo="Almacén">{almacen.codigo} · {almacen.nombre}</Dato>}
        {c.documentoModificado && (
          <Dato titulo="Modifica a">
            <button type="button" className="font-medium underline" onClick={() => onAbrir(c.documentoModificado!.id)}>
              {c.documentoModificado.tipoDescripcion} {c.documentoModificado.referencia}
            </button>
          </Dato>
        )}
        {c.motivo && <Dato titulo="Motivo">{c.motivo}<div className="text-tenue">{c.sustento}</div></Dato>}
        {c.observacion && <Dato titulo="Observación">{c.observacion}</Dato>}
      </dl>
      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead>
            <tr>
              <th>Descripción</th>
              <th className="text-right">Cantidad</th>
              <th className="text-right">Precio</th>
              <th className="text-right">Valor</th>
              <th className="text-right">IGV</th>
              <th className="text-right">Importe</th>
            </tr>
          </thead>
          <tbody>
            {c.lineas.map((l) => (
              <tr key={l.numero}>
                <td>{l.codigo && <span className="font-medium">{l.codigo} </span>}<span className={l.codigo ? 'text-tenue' : ''}>{l.descripcion}</span></td>
                <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)} <span className="text-xs text-tenue">{l.unidad}</span></td>
                <td className="text-right tabular-nums">{formatoMoneda(l.precioUnitario, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.valorVenta, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.igv, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.importe, c.moneda)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="flex flex-wrap items-start justify-between gap-6">
        <div className="space-y-3 text-sm">
          {c.detraccion && (
            <Aviso tipo="info">
              Detracción {c.detraccion.porcentaje} % ({c.detraccion.codigo} {c.detraccion.descripcion}): {formatoSoles(c.detraccion.monto)} a
              la cuenta {c.detraccion.cuenta} del Banco de la Nación.
            </Aviso>
          )}
          {c.cuotas.length > 0 && (
            <table className="text-sm">
              <thead><tr className="text-tenue"><th className="pr-6 text-left font-medium">Cuota</th><th className="pr-6 text-left font-medium">Vence</th><th className="text-right font-medium">Monto</th></tr></thead>
              <tbody>
                {c.cuotas.map((q) => (
                  <tr key={q.numero}><td className="pr-6">{q.numero}</td><td className="pr-6 tabular-nums">{fechaLocal(q.fechaVencimiento)}</td>
                    <td className="text-right tabular-nums">{formatoMoneda(q.monto, c.moneda)}</td></tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        <ResumenTotales operaciones={operaciones} igv={c.totales.igv} total={c.totales.total} moneda={c.moneda} tasaIgv={tasa}
          extra={c.detraccion ? [{ etiqueta: 'Neto a cobrar', valor: formatoMoneda(c.montoNeto, c.moneda), fuerte: true }] : undefined} />
      </div>

      {c.notas.length > 0 && (
        <section>
          <h3 className="mb-2 font-semibold">Notas</h3>
          <ul className="divide-y divide-borde rounded-md border border-borde text-sm">
            {c.notas.map((n) => (
              <li key={n.id} className="flex flex-wrap items-center justify-between gap-3 px-3 py-2">
                <button type="button" className="text-left underline" onClick={() => onAbrir(n.id)}>
                  {n.tipoDescripcion} {n.referencia}
                </button>
                <span className="text-tenue">{n.motivo}</span>
                <span className="tabular-nums">{formatoMoneda(n.total, n.moneda)}</span>
                <EstadoVenta estado={n.estado} />
              </li>
            ))}
          </ul>
        </section>
      )}

      <Envios comprobante={c} />

      {vigente && puede('CONTADOR') && (
        notasVigentes.length > 0
          ? <p className="border-t border-borde pt-4 text-right text-sm text-tenue">Tiene notas vigentes: para anularlo, anula primero sus notas.</p>
          : <Anulacion que={esNota ? 'la nota' : 'el comprobante'}
              aviso={esNota
                ? 'Se deshace el efecto de la nota: si devolvió mercadería, esta vuelve a salir del almacén.'
                : 'Anulación interna: la mercadería vuelve al almacén y el número queda usado. Desde la facturación electrónica se hará con una comunicación de baja.'}
              onAnular={(motivo) => anular.mutateAsync({ id: c.id, motivo, version: c.version })} />
      )}
    </div>
  )
}

function Envios({ comprobante: c }: { comprobante: ComprobanteVenta }) {
  const envios = useEnvios(c.id)
  const enviar = useEnviarComprobante(c.id)
  const [correo, setCorreo] = useState(c.cliente.email ?? '')
  const [error, setError] = useState<string | null>(null)
  const mandar = async () => {
    setError(null)
    try {
      await enviar.mutateAsync(correo.trim())
    } catch (e) {
      setError((e as Error).message)
    }
  }
  return (
    <section>
      <h3 className="mb-2 font-semibold">Envíos por correo</h3>
      {error && <div className="mb-2"><Aviso>{error}</Aviso></div>}
      {envios.data && envios.data.length > 0 && (
        <ul className="mb-3 divide-y divide-borde rounded-md border border-borde text-sm">
          {envios.data.map((e) => (
            <li key={e.id} className="flex flex-wrap items-center justify-between gap-3 px-3 py-2">
              <span>{e.destinatario}</span>
              {e.estado === 'ENVIADO'
                ? <Etiqueta color="verde">Enviado {e.enviadoEn ? fechaLocal(e.enviadoEn) : ''}</Etiqueta>
                : e.intentos === 0 ? <Etiqueta color="azul">Enviando…</Etiqueta>
                : <span className="flex items-center gap-2"><Etiqueta color="ambar">Pendiente</Etiqueta>
                    <span className="text-xs text-peligro">{e.ultimoError}</span></span>}
            </li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap gap-2">
        <Input aria-label="Correo de destino" type="email" className="max-w-xs" maxLength={150} value={correo}
          onChange={(e) => setCorreo(e.target.value)} placeholder="cliente@correo.pe" />
        <button type="button" className="btn-sec" disabled={!correo.trim() || enviar.isPending} onClick={mandar}>
          {envios.data?.length ? 'Reenviar' : 'Enviar'} PDF
        </button>
      </div>
    </section>
  )
}
