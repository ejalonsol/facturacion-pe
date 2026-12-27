import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { Aviso, Campo, Cargando, Encabezado, Input, Select } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoCosto, formatoNumero, hoyIso, inicioDeMes } from '../../lib/formato'
import type { Importe, ProductoFila } from '../../lib/types'
import { buscarProductos, useAlmacenes, useKardex } from './hooks'

const buscarConStock = buscarProductos(true)

/** Registro de inventario permanente valorizado, formato 13.1 de SUNAT, de un producto en un almacén. */
export function KardexPage() {
  const { empresa } = useAuth()
  const { activos } = useAlmacenes()
  const [producto, setProducto] = useState<ProductoFila | null>(null)
  const [almacenId, setAlmacenId] = useState<number | null>(null)
  const [desde, setDesde] = useState(inicioDeMes(hoyIso()))
  const [hasta, setHasta] = useState(hoyIso())
  const almacen = almacenId ?? (activos.length === 1 ? activos[0].id : null)
  const { data: k, isLoading, error, fetchStatus } = useKardex(producto?.id ?? null, almacen, desde, hasta)

  return (
    <>
      <div className="print:hidden">
        <Encabezado titulo="Kardex"
          descripcion="Registro de inventario permanente valorizado (formato 13.1), a costo promedio ponderado."
          accion={k ? <button type="button" className="btn-sec" onClick={() => window.print()}>Imprimir</button> : undefined} />
        <div className="tarjeta mb-6 grid gap-4 p-4 sm:grid-cols-2 xl:grid-cols-[2fr_1fr_1fr_1fr]">
          <Campo etiqueta="Producto" htmlFor="k_prod">
            <BuscadorRemoto<ProductoFila> id="k_prod" clave="productos-stock" buscar={buscarConStock} valor={producto}
              onElegir={setProducto} texto={(p) => `${p.codigo} · ${p.descripcion}`} placeholder="Código o descripción" autoFocus />
          </Campo>
          <Campo etiqueta="Almacén" htmlFor="k_alm">
            <Select id="k_alm" value={almacen ?? ''} onChange={(e) => setAlmacenId(e.target.value === '' ? null : Number(e.target.value))}>
              <option value="">Elige…</option>
              {activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Desde" htmlFor="k_desde"><Input id="k_desde" type="date" value={desde} onChange={(e) => setDesde(e.target.value)} /></Campo>
          <Campo etiqueta="Hasta" htmlFor="k_hasta"><Input id="k_hasta" type="date" value={hasta} onChange={(e) => setHasta(e.target.value)} /></Campo>
        </div>
      </div>

      {!producto || almacen == null ? <p className="py-10 text-center text-tenue print:hidden">Elige un producto y un almacén.</p>
        : error ? <Aviso>{(error as Error).message}</Aviso>
        : isLoading && fetchStatus !== 'idle' ? <Cargando />
        : k && (
          <article className="tarjeta overflow-hidden print:border-0 print:shadow-none">
            <header className="space-y-1 border-b border-borde p-5 text-sm">
              <h2 className="text-base font-semibold">FORMATO 13.1: Registro de inventario permanente valorizado — detalle del inventario valorizado</h2>
              <dl className="grid gap-x-8 gap-y-1 sm:grid-cols-2">
                <Fila t="Período" v={`${fechaLocal(k.desde)} al ${fechaLocal(k.hasta)}`} />
                <Fila t="RUC" v={empresa?.ruc ?? ''} />
                <Fila t="Razón social" v={empresa?.razonSocial ?? ''} />
                <Fila t="Establecimiento" v={`${k.almacen.codigo} · ${k.almacen.descripcion}`} />
                <Fila t="Código de la existencia" v={k.producto.codigo} />
                <Fila t="Descripción" v={k.producto.descripcion} />
                <Fila t="Unidad de medida" v={k.unidad} />
                <Fila t="Método de valuación" v="Promedio ponderado" />
              </dl>
            </header>
            <div className="overflow-x-auto">
              <table className="tabla min-w-[1000px] text-[13px]">
                <thead>
                  <tr>
                    <th rowSpan={2}>Fecha</th>
                    <th rowSpan={2}>Documento</th>
                    <th rowSpan={2}>Tipo de operación</th>
                    <th colSpan={3} className="border-l border-borde text-center">Entradas</th>
                    <th colSpan={3} className="border-l border-borde text-center">Salidas</th>
                    <th colSpan={3} className="border-l border-borde text-center">Saldo final</th>
                  </tr>
                  <tr>
                    {[0, 1, 2].map((g) => (
                      <Columnas key={g} />
                    ))}
                  </tr>
                </thead>
                <tbody>
                  <tr className="bg-panel-2/50">
                    <td className="tabular-nums">{fechaLocal(k.desde)}</td>
                    <td colSpan={2} className="text-tenue">Saldo inicial</td>
                    <Celdas i={null} /><Celdas i={null} /><Celdas i={k.saldoInicial} />
                  </tr>
                  {k.filas.map((f, n) => (
                    <tr key={n}>
                      <td className="tabular-nums">{fechaLocal(f.fecha)}</td>
                      <td className="tabular-nums">{f.referencia}</td>
                      <td>{f.operacion} · {f.operacionDescripcion}</td>
                      <Celdas i={f.entrada} /><Celdas i={f.salida} /><Celdas i={f.saldo} />
                    </tr>
                  ))}
                  {k.filas.length === 0 && (
                    <tr><td colSpan={12} className="py-6 text-center text-tenue">Sin movimientos en el período.</td></tr>
                  )}
                </tbody>
                <tfoot className="border-t-2 border-borde font-semibold">
                  <tr>
                    <td colSpan={3}>Totales</td>
                    <Celdas i={k.totalEntradas} /><Celdas i={k.totalSalidas} /><Celdas i={k.saldoFinal} />
                  </tr>
                </tfoot>
              </table>
            </div>
          </article>
        )}
    </>
  )
}

function Fila({ t, v }: { t: string; v: string }) {
  return <div className="flex gap-2"><dt className="text-tenue">{t}:</dt><dd className="font-medium">{v}</dd></div>
}

function Columnas() {
  return (
    <>
      <th className="border-l border-borde text-right">Cantidad</th>
      <th className="text-right">Costo unitario</th>
      <th className="text-right">Costo total</th>
    </>
  )
}

function Celdas({ i }: { i: Importe | null }) {
  if (!i) return <><td className="border-l border-borde" /><td /><td /></>
  return (
    <>
      <td className="border-l border-borde text-right tabular-nums">{formatoCantidad(i.cantidad)}</td>
      <td className="text-right tabular-nums">{i.costoUnitario != null ? formatoCosto(i.costoUnitario) : ''}</td>
      <td className="text-right tabular-nums">{formatoNumero(i.total)}</td>
    </>
  )
}
