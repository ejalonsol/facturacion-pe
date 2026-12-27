import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { Aviso, Etiqueta } from '../../components/ui'
import { fechaLocal, formatoMoneda } from '../../lib/formato'
import type { Cartera, Monto } from '../../lib/types'
import { useResumen } from '../informes/hooks'

/** Un indicador: etiqueta, valor (uno por moneda) y una línea de detalle. */
function Indicador({ etiqueta, valores, detalle, enlace }: { etiqueta: string; valores: ReactNode[]; detalle?: ReactNode; enlace?: string }) {
  const cuerpo = (
    <>
      <p className="text-sm text-tenue">{etiqueta}</p>
      {valores.map((v, i) => <p key={i} className="mt-1 text-2xl font-semibold tracking-tight">{v}</p>)}
      {detalle && <div className="mt-2 text-sm text-tenue">{detalle}</div>}
    </>
  )
  return enlace
    ? <Link to={enlace} className="tarjeta block p-5 transition-colors hover:border-marca/40">{cuerpo}</Link>
    : <div className="tarjeta p-5">{cuerpo}</div>
}

const montos = (m: Monto[]) => (m.length === 0 ? [formatoMoneda(0, 'PEN')] : m.map((x) => formatoMoneda(x.monto, x.moneda)))
const cuantos = (m: Monto[], uno: string, varios: string) => {
  const n = m.reduce((s, x) => s + x.cantidad, 0)
  return `${n} ${n === 1 ? uno : varios}`
}

function Pendiente({ etiqueta, c, enlace }: { etiqueta: string; c: Cartera; enlace: string }) {
  const vencido = c.pendiente.filter((p) => p.vencido > 0)
  return (
    <Indicador etiqueta={etiqueta} enlace={enlace}
      valores={c.pendiente.length === 0 ? [formatoMoneda(0, 'PEN')] : c.pendiente.map((p) => formatoMoneda(p.total, p.moneda))}
      detalle={vencido.length === 0 ? 'Nada vencido'
        : <span className="flex flex-wrap items-center gap-2"><Etiqueta color="rojo">Vencido</Etiqueta>
          {vencido.map((p) => formatoMoneda(p.vencido, p.moneda)).join(' · ')}</span>} />
  )
}

/** Resumen del día: cada rol ve solo lo de su módulo (el servidor no envía el resto). */
export function ResumenDelDia() {
  const { data: r, error } = useResumen()
  if (error) return <div className="mt-6"><Aviso>{(error as Error).message}</Aviso></div>
  if (!r) return null
  const hay = r.ventasHoy || r.porPagar
  if (!hay) return null
  const deudores = [...(r.porCobrar?.principales ?? [])]
  return (
    <section className="mt-8">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <h2 className="text-lg font-semibold">Resumen del día</h2>
        <span className="text-sm tabular-nums text-tenue">{fechaLocal(r.hoy)}</span>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {r.ventasHoy && <Indicador etiqueta="Ventas de hoy" valores={montos(r.ventasHoy)} enlace="/ventas/comprobantes"
          detalle={`${cuantos(r.ventasHoy, 'factura o boleta', 'facturas y boletas')} · neto de notas`} />}
        {r.ventasMes && <Indicador etiqueta="Ventas del mes" valores={montos(r.ventasMes)}
          detalle={cuantos(r.ventasMes, 'factura o boleta', 'facturas y boletas')} />}
        {r.cobrosHoy && <Indicador etiqueta="Cobrado hoy" valores={montos(r.cobrosHoy)} enlace="/tesoreria/cobros"
          detalle={cuantos(r.cobrosHoy, 'cobro', 'cobros')} />}
        {r.porCobrar && <Pendiente etiqueta="Por cobrar" c={r.porCobrar} enlace="/tesoreria/por-cobrar" />}
        {r.porPagar && <Pendiente etiqueta="Por pagar" c={r.porPagar} enlace="/tesoreria/por-pagar" />}
        {r.pagosHoy && <Indicador etiqueta="Pagado hoy" valores={montos(r.pagosHoy)} enlace="/tesoreria/pagos"
          detalle={cuantos(r.pagosHoy, 'pago', 'pagos')} />}
      </div>
      {deudores.length > 0 && (
        <div className="tarjeta mt-3 overflow-x-auto">
          <table className="tabla">
            <caption className="px-4 pt-3 text-left text-sm font-semibold">Clientes con más saldo vencido</caption>
            <thead><tr><th>Cliente</th><th className="text-right">Vencido</th><th className="text-right">Total</th><th className="text-right">Días</th></tr></thead>
            <tbody>
              {deudores.map((d) => (
                <tr key={`${d.documento ?? d.nombre}-${d.moneda}`}>
                  <td><div>{d.nombre}</div><div className="text-xs tabular-nums text-tenue">{d.documento ?? 'Sin documento'}</div></td>
                  <td className="text-right tabular-nums">{formatoMoneda(d.vencido, d.moneda)}</td>
                  <td className="text-right tabular-nums">{formatoMoneda(d.total, d.moneda)}</td>
                  <td className="text-right tabular-nums">{d.diasMaximoVencido}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
