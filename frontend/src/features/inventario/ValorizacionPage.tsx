import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Campo, Cargando, Encabezado, Input, Select } from '../../components/ui'
import { fechaLocal, formatoCantidad, formatoCosto, formatoSoles, hoyIso } from '../../lib/formato'
import { useAlmacenes, useValorizacion } from './hooks'

/** Cuánto vale el inventario a una fecha: el último saldo de cada producto en cada almacén hasta ese día. */
export function ValorizacionPage() {
  const { empresa } = useAuth()
  const { activos } = useAlmacenes()
  const [fecha, setFecha] = useState(hoyIso())
  const [almacenId, setAlmacenId] = useState<number | null>(null)
  const { data: v, isLoading, error } = useValorizacion(fecha, almacenId)

  return (
    <>
      <div className="print:hidden">
        <Encabezado titulo="Valorización a una fecha"
          descripcion="Existencias y su valor a costo promedio ponderado al cierre del día elegido."
          accion={v && v.filas.length > 0 ? <button type="button" className="btn-sec" onClick={() => window.print()}>Imprimir</button> : undefined} />
        <div className="tarjeta mb-6 grid gap-4 p-4 sm:grid-cols-2 lg:w-2/3">
          <Campo etiqueta="Al" htmlFor="v_fecha"><Input id="v_fecha" type="date" max={hoyIso()} value={fecha} onChange={(e) => setFecha(e.target.value)} /></Campo>
          <Campo etiqueta="Almacén" htmlFor="v_alm">
            <Select id="v_alm" value={almacenId ?? ''} onChange={(e) => setAlmacenId(e.target.value === '' ? null : Number(e.target.value))}>
              <option value="">Todos los almacenes</option>
              {activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
            </Select>
          </Campo>
        </div>
      </div>
      {error ? <Aviso>{(error as Error).message}</Aviso> : isLoading ? <Cargando /> : v && (
        <article className="tarjeta overflow-hidden print:border-0 print:shadow-none">
          <header className="flex flex-wrap items-baseline justify-between gap-2 border-b border-borde p-5">
            <div>
              <h2 className="font-semibold">Inventario valorizado al {fechaLocal(v.fecha)}</h2>
              <p className="text-sm text-tenue">{empresa?.razonSocial} · RUC {empresa?.ruc} · {v.almacen ? `${v.almacen.codigo} · ${v.almacen.descripcion}` : 'Todos los almacenes'}</p>
            </div>
            <div className="text-right">
              <div className="text-sm text-tenue">Valor total</div>
              <div className="text-2xl font-semibold tabular-nums">{formatoSoles(v.total)}</div>
            </div>
          </header>
          {v.filas.length === 0 ? <p className="px-6 py-14 text-center text-tenue">No había existencias a esa fecha.</p> : (
            <div className="overflow-x-auto">
              <table className="tabla">
                <thead>
                  <tr><th>Producto</th><th>Almacén</th><th className="text-right">Cantidad</th><th className="text-right">Costo promedio</th><th className="text-right">Valor</th></tr>
                </thead>
                <tbody>
                  {v.filas.map((f) => (
                    <tr key={`${f.producto.id}-${f.almacen.id}`}>
                      <td><span className="font-medium">{f.producto.codigo}</span> <span className="text-tenue">{f.producto.descripcion}</span></td>
                      <td>{f.almacen.codigo}</td>
                      <td className="text-right tabular-nums">{formatoCantidad(f.cantidad)} <span className="text-tenue">{f.unidad}</span></td>
                      <td className="text-right tabular-nums">{formatoCosto(f.costoPromedio)}</td>
                      <td className="text-right tabular-nums">{formatoSoles(f.valor)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot className="border-t-2 border-borde font-semibold">
                  <tr><td colSpan={4}>Total</td><td className="text-right tabular-nums">{formatoSoles(v.total)}</td></tr>
                </tfoot>
              </table>
            </div>
          )}
        </article>
      )}
    </>
  )
}
