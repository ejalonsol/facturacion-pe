import { useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { Anulacion } from '../../components/Anulacion'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Dato, Encabezado, Etiqueta, Input, Modal, Select } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoCosto, formatoMoneda, formatoSoles } from '../../lib/formato'
import type { CompraFila } from '../../lib/types'
import { useAlmacenes } from '../inventario/hooks'
import { listarCompras } from './api'
import { CLAVE_COMPRAS, useAnularCompra, useCompra } from './hooks'

export function ComprasPage() {
  const loc = useLocation()
  const registrada = (loc.state as { registrada?: string } | null)?.registrada
  const [estado, setEstado] = useState('')
  const [desde, setDesde] = useState('')
  const [hasta, setHasta] = useState('')
  const [abierta, setAbierta] = useState<number | null>(null)
  const filtro = { estado: estado || undefined, desde: desde || undefined, hasta: hasta || undefined }

  return (
    <>
      <Encabezado titulo="Comprobantes de compra"
        descripcion="Facturas y boletas de proveedores. Al registrarlas entran al almacén y fijan el precio de venta."
        accion={<Link to="/compras/nueva" className="btn-pri">+ Nueva compra</Link>} />
      {registrada && <div className="mb-4"><Aviso tipo="ok">Se registró {registrada}.</Aviso></div>}
      <TablaPaginada<CompraFila>
        clave={[CLAVE_COMPRAS, filtro]}
        cargar={(q, page) => listarCompras(q, page, filtro)}
        placeholder="Proveedor, RUC o serie-número"
        vacio="Aún no hay compras registradas."
        onFila={(c) => setAbierta(c.id)}
        filtros={
          <>
            <Select aria-label="Estado" className="w-auto" value={estado} onChange={(e) => setEstado(e.target.value)}>
              <option value="">Todas</option>
              <option value="REGISTRADA">Registradas</option>
              <option value="ANULADA">Anuladas</option>
            </Select>
            <Input type="date" aria-label="Desde" className="w-auto" value={desde} onChange={(e) => setDesde(e.target.value)} />
            <Input type="date" aria-label="Hasta" className="w-auto" value={hasta} onChange={(e) => setHasta(e.target.value)} />
          </>
        }
        columnas={[
          { titulo: 'Fecha', celda: (c) => <span className="tabular-nums">{fechaLocal(c.fechaEmision)}</span> },
          { titulo: 'Comprobante', celda: (c) => <><span className="text-tenue">{c.tipoDescripcion}</span> <span className="font-medium tabular-nums">{c.referencia}</span></> },
          { titulo: 'Proveedor', celda: (c) => <div><div>{c.proveedorNombre}</div><div className="text-xs tabular-nums text-tenue">{c.proveedorDocumento}</div></div> },
          { titulo: 'Total', className: 'text-right', celda: (c) => <span className="tabular-nums">{formatoMoneda(c.total, c.moneda)}</span> },
          { titulo: 'Estado', celda: (c) => c.estado === 'ANULADA' ? <Etiqueta color="rojo">Anulada</Etiqueta> : <Etiqueta color="verde">Registrada</Etiqueta> },
        ]}
      />
      <Modal abierto={abierta != null} titulo="Comprobante de compra" onCerrar={() => setAbierta(null)} ancho="w-[min(960px,96vw)]">
        {abierta != null && <DetalleCompra id={abierta} />}
      </Modal>
    </>
  )
}

function DetalleCompra({ id }: { id: number }) {
  const { data: c, isLoading, error } = useCompra(id)
  const { porId } = useAlmacenes()
  const anular = useAnularCompra()
  if (isLoading) return <Cargando />
  if (error || !c) return <Aviso>{(error as Error)?.message ?? 'No se encontró la compra'}</Aviso>
  const almacen = porId.get(c.almacenId)
  return (
    <div className="space-y-5">
      {c.estado === 'ANULADA' && <Aviso>Anulada: {c.motivoAnulacion}</Aviso>}
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Comprobante">{c.tipoDescripcion} {c.referencia}</Dato>
        <Dato titulo="Fecha de emisión">{fechaLocal(c.fechaEmision)}</Dato>
        <Dato titulo="Almacén">{almacen ? `${almacen.codigo} · ${almacen.nombre}` : '—'}</Dato>
        <Dato titulo="Proveedor">{c.proveedorNombre}<div className="text-tenue">{c.proveedorDocumento}</div></Dato>
        <Dato titulo="Moneda">{c.moneda === 'USD' ? `Dólares · TC ${c.tipoCambio.toFixed(3)}` : 'Soles'}</Dato>
        {c.observacion && <Dato titulo="Observación">{c.observacion}</Dato>}
      </dl>
      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead>
            <tr>
              <th>Producto</th>
              <th className="text-right">Cantidad</th>
              <th className="text-right">Precio</th>
              <th className="text-right">Importe</th>
              <th className="text-right">Costo unit. (S/)</th>
              <th className="text-right">Precio de venta</th>
            </tr>
          </thead>
          <tbody>
            {c.lineas.map((l) => (
              <tr key={l.numero}>
                <td><span className="font-medium">{l.codigo}</span> <span className="text-tenue">{l.descripcion}</span>
                  {!l.controlaStock && <span className="ml-2"><Etiqueta>sin stock</Etiqueta></span>}</td>
                <td className="text-right tabular-nums">{formatoCantidad(l.cantidad)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.precioUnitario, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoMoneda(l.importe, c.moneda)}</td>
                <td className="text-right tabular-nums">{formatoCosto(l.costoUnitario)}</td>
                <td className="text-right tabular-nums">{formatoSoles(l.precioVenta)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <dl className="ml-auto grid w-fit grid-cols-[1fr_auto] gap-x-8 gap-y-1 text-sm">
        <dt className="text-tenue">Valor</dt><dd className="text-right tabular-nums">{formatoMoneda(c.totalBase, c.moneda)}</dd>
        <dt className="text-tenue">IGV</dt><dd className="text-right tabular-nums">{formatoMoneda(c.totalIgv, c.moneda)}</dd>
        <dt className="font-semibold">Total</dt><dd className="text-right font-semibold tabular-nums">{formatoMoneda(c.total, c.moneda)}</dd>
      </dl>
      {c.estado === 'REGISTRADA' && (
        <Anulacion que="la compra"
          aviso="La mercadería sale del kardex y los saldos se recalculan desde la fecha de la compra. El precio de venta de los productos no cambia."
          onAnular={(motivo) => anular.mutateAsync({ id: c.id, motivo, version: c.version })} />
      )}
    </div>
  )
}
