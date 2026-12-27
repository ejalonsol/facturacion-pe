import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { Etiqueta, Input } from '../../components/ui'
import { formatoMoneda, formatoSoles } from '../../lib/formato'
import type { ProductoFila } from '../../lib/types'
import { redondear2 } from '../compras/calculo'
import { buscarProductos } from '../inventario/hooks'
import { importesVenta } from './calculo'

export interface LineaEditable {
  clave: number
  producto: ProductoFila | null
  cantidad: string
  /** Lo escrito a mano; vacío = el precio de venta del producto (en la moneda del comprobante). */
  precio: string
  /** En vez del precio de lista, por ejemplo «Precio cotizado». */
  nota?: string
}

let siguienteClave = 1
export const lineaVacia = (producto: ProductoFila | null = null, cantidad = '1', precio = '', nota?: string): LineaEditable =>
  ({ clave: siguienteClave++, producto, cantidad, precio, nota })

export const num = (s: string) => (s.trim() === '' ? NaN : Number(s.replace(',', '.')))

/** El precio de la línea: el escrito o el de lista del producto pasado a la moneda del comprobante. */
export function precioDe(l: LineaEditable, tipoCambio: number | null): number {
  if (l.precio.trim() !== '') return num(l.precio)
  if (l.producto?.precioVenta == null || tipoCambio == null) return NaN
  return redondear2(l.producto.precioVenta / tipoCambio)
}

export const lineaLista = (l: LineaEditable, tipoCambio: number | null) =>
  l.producto != null && num(l.cantidad) > 0 && precioDe(l, tipoCambio) > 0

const buscar = (q: string) => buscarProductos(false)(q)

/** Productos de una venta o cotización: solo se ofrecen los que tienen precio (al menos una compra). */
export function LineasVenta({ lineas, setLineas, moneda, tipoCambio, tasaIgv }: {
  lineas: LineaEditable[]
  setLineas: (f: (ls: LineaEditable[]) => LineaEditable[]) => void
  moneda: string
  tipoCambio: number | null
  tasaIgv: number
}) {
  const cambiar = (clave: number, cambio: Partial<LineaEditable>) =>
    setLineas((ls) => ls.map((l) => (l.clave === clave ? { ...l, ...cambio } : l)))

  return (
    <div className="overflow-x-auto">
        <table className="tabla min-w-[620px]">
          <thead>
            <tr>
              <th>Producto</th>
              <th className="w-24 text-right">Cantidad</th>
              <th className="w-32 text-right">Precio con IGV</th>
              <th className="w-28 text-right">Importe</th>
              <th className="w-12"><span className="sr-only">Quitar</span></th>
            </tr>
          </thead>
          <tbody>
            {lineas.map((l, i) => {
              const cantidad = num(l.cantidad)
              const precio = precioDe(l, tipoCambio)
              const imp = l.producto && cantidad > 0 && precio > 0
                ? importesVenta({ cantidad, precioUnitario: precio, afectacion: l.producto.afectacion.codigo }, tasaIgv) : null
              const lista = l.producto?.precioVenta != null && tipoCambio != null ? redondear2(l.producto.precioVenta / tipoCambio) : null
              return (
                <tr key={l.clave} className="align-top">
                  <td>
                    <BuscadorRemoto<ProductoFila> clave="productos-venta" buscar={buscar} valor={l.producto}
                      onElegir={(p) => cambiar(l.clave, { producto: p, precio: '', nota: undefined })} texto={(p) => `${p.codigo} · ${p.descripcion}`}
                      detalle={(p) => p.precioVenta == null ? 'Sin precio: aún no tiene compras'
                        : `${formatoSoles(p.precioVenta)} · ${p.unidad.descripcion} · ${p.afectacion.descripcion}${p.detraccion ? ' · detracción' : ''}`}
                      placeholder="Código o descripción" />
                    {l.producto && (
                      <p className="mt-1 flex flex-wrap items-center gap-2 text-xs text-tenue">
                        {l.nota ? <span>{l.nota}</span> : l.producto.precioVenta == null
                          ? <span className="text-peligro">Sin precio: regístrale una compra antes de venderlo</span>
                          : <span>Precio de lista {formatoSoles(l.producto.precioVenta)}</span>}
                        {l.producto.afectacion.codigo !== '10' && <Etiqueta>{l.producto.afectacion.descripcion}</Etiqueta>}
                        {l.producto.detraccion && <Etiqueta color="ambar">Detracción {l.producto.detraccion.codigo}</Etiqueta>}
                      </p>
                    )}
                  </td>
                  <td>
                    <Input aria-label={`Cantidad, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal"
                      value={l.cantidad} onChange={(e) => cambiar(l.clave, { cantidad: e.target.value })} />
                  </td>
                  <td>
                    <Input aria-label={`Precio, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal"
                      value={l.precio} placeholder={lista != null ? lista.toFixed(2) : ''}
                      onChange={(e) => cambiar(l.clave, { precio: e.target.value })} />
                    {l.precio.trim() !== '' && lista != null && (
                      <p className="mt-1 text-right text-xs">
                        <button type="button" className="text-tenue underline" onClick={() => cambiar(l.clave, { precio: '' })}>
                          Precio de lista ({lista.toFixed(2)})
                        </button>
                      </p>
                    )}
                  </td>
                  <td className="pt-5 text-right tabular-nums">
                    {imp ? formatoMoneda(imp.importe, moneda) : '—'}
                    {imp && imp.igv > 0 && <div className="text-xs text-tenue">IGV {formatoMoneda(imp.igv, moneda)}</div>}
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
  )
}

/** Resumen de importes al pie de un comprobante: solo las operaciones que tienen importe. */
export function ResumenTotales({ operaciones, igv, total, moneda, tasaIgv, extra }: {
  operaciones: Record<string, number>
  igv: number
  total: number
  moneda: string
  tasaIgv: number
  extra?: { etiqueta: string; valor: string; fuerte?: boolean }[]
}) {
  const nombres: [string, string][] = [['10', 'Op. gravadas'], ['20', 'Op. exoneradas'], ['30', 'Op. inafectas'], ['40', 'Exportación']]
  return (
    <dl className="grid min-w-[260px] grid-cols-[1fr_auto] gap-x-6 gap-y-1 text-sm">
      {nombres.filter(([c]) => (operaciones[c] ?? 0) > 0 || (c === '10' && total === 0)).map(([c, n]) => (
        <Fila key={c} etiqueta={n} valor={formatoMoneda(operaciones[c] ?? 0, moneda)} />
      ))}
      <Fila etiqueta={`IGV ${Math.round(tasaIgv * 100)} %`} valor={formatoMoneda(igv, moneda)} />
      <dt className="text-base font-semibold">Total</dt>
      <dd className="text-right text-base font-semibold tabular-nums">{formatoMoneda(total, moneda)}</dd>
      {extra?.map((x) => <Fila key={x.etiqueta} etiqueta={x.etiqueta} valor={x.valor} fuerte={x.fuerte} />)}
    </dl>
  )
}

function Fila({ etiqueta, valor, fuerte }: { etiqueta: string; valor: string; fuerte?: boolean }) {
  return (
    <>
      <dt className={fuerte ? 'font-semibold' : 'text-tenue'}>{etiqueta}</dt>
      <dd className={`text-right tabular-nums ${fuerte ? 'font-semibold' : ''}`}>{valor}</dd>
    </>
  )
}
