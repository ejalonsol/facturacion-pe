import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Anulacion } from '../../components/Anulacion'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Dato, Encabezado, Etiqueta, Input, Modal, Select } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoCosto, formatoSoles } from '../../lib/formato'
import type { DocumentoInventario, MovimientoFila } from '../../lib/types'
import { listarDocumentos, listarMovimientos } from './api'
import { DocumentoForm } from './DocumentoForm'
import { CLAVE_INVENTARIO, useAlmacenes, useAnularDocumento, useDocumento } from './hooks'

type Vista = 'movimientos' | 'documentos'

export function MovimientosPage() {
  const { puede } = useAuth()
  const puedeRegistrar = puede('ALMACEN')
  const { activos, porId } = useAlmacenes()
  const [vista, setVista] = useState<Vista>('movimientos')
  const [almacenId, setAlmacenId] = useState<number | null>(null)
  const [desde, setDesde] = useState('')
  const [hasta, setHasta] = useState('')
  const [tipoDoc, setTipoDoc] = useState('')
  const [nuevo, setNuevo] = useState<'AJUSTE' | 'TRANSFERENCIA' | null>(null)
  const [documento, setDocumento] = useState<number | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)
  const filtro = { almacenId, desde: desde || undefined, hasta: hasta || undefined }
  const nombreAlmacen = (id: number | null) => (id == null ? '' : porId.get(id)?.codigo ?? `#${id}`)

  return (
    <>
      <Encabezado titulo="Movimientos de inventario"
        descripcion="Entradas y salidas valorizadas: compras, ajustes y transferencias, con el saldo después de cada una."
        accion={puedeRegistrar ? (
          <div className="flex flex-wrap gap-2">
            <button type="button" className="btn-sec" onClick={() => setNuevo('TRANSFERENCIA')}>Nueva transferencia</button>
            <button type="button" className="btn-pri" onClick={() => setNuevo('AJUSTE')}>+ Nuevo ajuste</button>
          </div>
        ) : undefined} />
      {aviso && <div className="mb-4"><Aviso tipo="ok">{aviso}</Aviso></div>}

      <div role="tablist" aria-label="Vista" className="mb-4 flex gap-1 border-b border-borde">
        {(['movimientos', 'documentos'] as Vista[]).map((v) => (
          <button key={v} type="button" role="tab" aria-selected={vista === v}
            className={`-mb-px border-b-2 px-4 py-2 text-sm font-medium ${vista === v ? 'border-marca text-texto' : 'border-transparent text-tenue hover:text-texto'}`}
            onClick={() => setVista(v)}>
            {v === 'movimientos' ? 'Movimientos' : 'Ajustes y transferencias'}
          </button>
        ))}
      </div>

      {vista === 'movimientos' ? (
        <TablaPaginada<MovimientoFila>
          clave={[CLAVE_INVENTARIO, 'movimientos', filtro]}
          cargar={(_q, page) => listarMovimientos(page, filtro)}
          sinBusqueda
          vacio="Aún no hay movimientos."
          filtros={
            <>
              <Select aria-label="Almacén" className="w-auto" value={almacenId ?? ''}
                onChange={(e) => setAlmacenId(e.target.value === '' ? null : Number(e.target.value))}>
                <option value="">Todos los almacenes</option>
                {activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
              </Select>
              <Input type="date" aria-label="Desde" className="w-auto" value={desde} onChange={(e) => setDesde(e.target.value)} />
              <Input type="date" aria-label="Hasta" className="w-auto" value={hasta} onChange={(e) => setHasta(e.target.value)} />
            </>
          }
          columnas={[
            { titulo: 'Fecha', celda: (m) => <span className="tabular-nums">{fechaLocal(m.fecha)}</span> },
            {
              titulo: 'Documento', celda: (m) => (
                <div>
                  <span className="tabular-nums">{m.referencia}</span>
                  {m.anulado && <span className="ml-2"><Etiqueta color="rojo">Anulado</Etiqueta></span>}
                  <div className="text-xs text-tenue">{m.operacion} · {m.operacionDescripcion}</div>
                </div>
              ),
            },
            { titulo: 'Producto', celda: (m) => <><span className="font-medium">{m.producto.codigo}</span> <span className="text-tenue">{m.producto.descripcion}</span></> },
            { titulo: 'Almacén', celda: (m) => m.almacen.codigo },
            {
              titulo: 'Cantidad', className: 'text-right', celda: (m) => (
                <span className={`tabular-nums ${m.sentido === 'ENTRADA' ? 'text-marca' : 'text-peligro'} ${m.anulado ? 'line-through opacity-60' : ''}`}>
                  {m.sentido === 'ENTRADA' ? '+' : '−'}{formatoCantidad(m.cantidad)}
                </span>
              ),
            },
            { titulo: 'Costo unit.', className: 'text-right', celda: (m) => <span className="tabular-nums">{formatoCosto(m.costoUnitario)}</span> },
            { titulo: 'Valor', className: 'text-right', celda: (m) => <span className="tabular-nums">{formatoSoles(m.valor)}</span> },
            {
              titulo: 'Saldo', className: 'text-right', celda: (m) => m.anulado ? <span className="text-tenue">—</span> : (
                <div className="tabular-nums">{formatoCantidad(m.saldoCantidad)}<div className="text-xs text-tenue">{formatoSoles(m.saldoValor)}</div></div>
              ),
            },
          ]}
        />
      ) : (
        <TablaPaginada<DocumentoInventario>
          clave={[CLAVE_INVENTARIO, 'documentos', tipoDoc]}
          cargar={(_q, page) => listarDocumentos(page, tipoDoc || null)}
          sinBusqueda
          vacio="Aún no hay ajustes ni transferencias."
          onFila={(d) => setDocumento(d.id)}
          filtros={
            <Select aria-label="Tipo" className="w-auto" value={tipoDoc} onChange={(e) => setTipoDoc(e.target.value)}>
              <option value="">Ajustes y transferencias</option>
              <option value="AJUSTE">Ajustes</option>
              <option value="TRANSFERENCIA">Transferencias</option>
            </Select>
          }
          columnas={[
            { titulo: 'Fecha', celda: (d) => <span className="tabular-nums">{fechaLocal(d.fecha)}</span> },
            { titulo: 'Documento', celda: (d) => <span className="font-medium tabular-nums">{d.referencia}</span> },
            {
              titulo: 'Motivo', celda: (d) => d.tipo === 'TRANSFERENCIA' ? 'Transferencia'
                : <>{d.operacionDescripcion} <span className="text-tenue">({d.sentido === 'ENTRADA' ? 'entrada' : 'salida'})</span></>,
            },
            { titulo: 'Almacén', celda: (d) => d.tipo === 'TRANSFERENCIA' ? `${nombreAlmacen(d.almacenId)} → ${nombreAlmacen(d.almacenDestinoId)}` : nombreAlmacen(d.almacenId) },
            { titulo: 'Estado', celda: (d) => d.anulado ? <Etiqueta color="rojo">Anulado</Etiqueta> : <Etiqueta color="verde">Vigente</Etiqueta> },
          ]}
        />
      )}

      <Modal abierto={nuevo != null} titulo={nuevo === 'TRANSFERENCIA' ? 'Nueva transferencia' : 'Nuevo ajuste'}
        onCerrar={() => setNuevo(null)} ancho="w-[min(820px,96vw)]">
        {nuevo && (
          <DocumentoForm key={nuevo} tipo={nuevo} onCancelar={() => setNuevo(null)}
            onRegistrado={(ref) => { setNuevo(null); setAviso(`Se registró ${ref}.`) }} />
        )}
      </Modal>
      <Modal abierto={documento != null} titulo="Documento de inventario" onCerrar={() => setDocumento(null)} ancho="w-[min(820px,96vw)]">
        {documento != null && <DetalleDocumento id={documento} puedeAnular={puedeRegistrar} nombreAlmacen={nombreAlmacen} />}
      </Modal>
    </>
  )
}

function DetalleDocumento({ id, puedeAnular, nombreAlmacen }: { id: number; puedeAnular: boolean; nombreAlmacen: (id: number | null) => string }) {
  const { data: d, isLoading, error } = useDocumento(id)
  const anular = useAnularDocumento()
  if (isLoading) return <Cargando />
  if (error || !d) return <Aviso>{(error as Error)?.message ?? 'No se encontró el documento'}</Aviso>
  const transferencia = d.tipo === 'TRANSFERENCIA'
  return (
    <div className="space-y-5">
      {d.anulado && <Aviso>Anulado: {d.motivoAnulacion}</Aviso>}
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Documento">{d.referencia}</Dato>
        <Dato titulo="Fecha">{fechaLocal(d.fecha)}</Dato>
        <Dato titulo={transferencia ? 'Almacenes' : 'Almacén'}>
          {transferencia ? `${nombreAlmacen(d.almacenId)} → ${nombreAlmacen(d.almacenDestinoId)}` : nombreAlmacen(d.almacenId)}
        </Dato>
        {!transferencia && <Dato titulo="Motivo">{d.operacion} · {d.operacionDescripcion} ({d.sentido === 'ENTRADA' ? 'entrada' : 'salida'})</Dato>}
        {d.observacion && <Dato titulo="Observación">{d.observacion}</Dato>}
      </dl>
      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead><tr><th>Producto</th><th className="text-right">Cantidad</th><th className="text-right">Costo unitario</th></tr></thead>
          <tbody>
            {(d.lineas ?? []).map((l) => (
              <tr key={l.numero}>
                <td><span className="font-medium">{l.codigo}</span> <span className="text-tenue">{l.descripcion}</span></td>
                <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)}</td>
                <td className="text-right tabular-nums">{l.costoUnitario != null ? formatoCosto(l.costoUnitario) : <span className="text-tenue">Promedio</span>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {puedeAnular && !d.anulado && (
        <Anulacion que="el documento"
          aviso="Sus movimientos salen del kardex y los saldos se recalculan desde su fecha."
          onAnular={(motivo) => anular.mutateAsync({ id: d.id, motivo, version: d.version })} />
      )}
    </div>
  )
}
