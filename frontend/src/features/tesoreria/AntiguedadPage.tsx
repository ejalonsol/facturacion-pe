import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Campo, Cargando, Encabezado, Input, Select } from '../../components/ui'
import { fechaLocal, formatoMoneda } from '../../lib/formato'
import type { TipoCuenta, Tramos } from '../../lib/types'
import { useAntiguedad } from './hooks'

const TRAMOS: { clave: keyof Tramos; titulo: string }[] = [
  { clave: 'porVencer', titulo: 'Por vencer' },
  { clave: 'd1a30', titulo: '1 a 30 días' },
  { clave: 'd31a60', titulo: '31 a 60' },
  { clave: 'd61a90', titulo: '61 a 90' },
  { clave: 'mas90', titulo: 'Más de 90' },
  { clave: 'total', titulo: 'Total' },
]

/** Saldos pendientes por cliente o proveedor, en tramos según los días que llevan vencidos a la fecha de corte. */
export function AntiguedadPage() {
  const { puede } = useAuth()
  const [tipo, setTipo] = useState<TipoCuenta>('COBRAR')
  const [corte, setCorte] = useState('')
  const { data, isLoading, error } = useAntiguedad(tipo, corte)
  const tercero = tipo === 'COBRAR' ? 'Cliente' : 'Proveedor'

  return (
    <>
      <Encabezado titulo="Antigüedad de saldos"
        descripcion="Lo pendiente de cada vencimiento (cuota o fecha de pago), en tramos por los días vencidos a la fecha de corte. Los cobros y las notas de crédito cubren primero lo más antiguo." />
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <Campo etiqueta="Cuentas" htmlFor="a_tipo">
          <Select id="a_tipo" className="w-auto" value={tipo} onChange={(e) => setTipo(e.target.value as TipoCuenta)}>
            <option value="COBRAR">Por cobrar</option>
            {puede('CONTADOR') && <option value="PAGAR">Por pagar</option>}
          </Select>
        </Campo>
        <Campo etiqueta="Fecha de corte" htmlFor="a_corte">
          <Input id="a_corte" type="date" className="w-auto" value={corte || data?.corte || ''} onChange={(e) => setCorte(e.target.value)} />
        </Campo>
      </div>
      {isLoading ? <Cargando /> : error || !data ? <Aviso>{(error as Error)?.message ?? 'No se pudo calcular'}</Aviso> : (
        <div className="tarjeta overflow-x-auto">
          <table className="tabla min-w-[880px]">
            <thead>
              <tr>
                <th>{tercero}</th>
                <th className="text-right">Comprob.</th>
                {TRAMOS.map((t) => <th key={t.clave} className="text-right">{t.titulo}</th>)}
              </tr>
            </thead>
            <tbody>
              {data.filas.length === 0 && (
                <tr><td colSpan={TRAMOS.length + 2} className="py-8 text-center text-tenue">No hay saldos pendientes al {fechaLocal(data.corte)}.</td></tr>
              )}
              {data.filas.map((f) => (
                <tr key={`${f.documento ?? f.nombre}-${f.moneda}`}>
                  <td><div>{f.nombre}</div><div className="text-xs tabular-nums text-tenue">{f.documento ?? 'Sin documento'}
                    {f.diasMaximoVencido > 0 && ` · hasta ${f.diasMaximoVencido} ${f.diasMaximoVencido === 1 ? "día" : "días"} vencido`}</div></td>
                  <td className="text-right tabular-nums">{f.comprobantes}</td>
                  {TRAMOS.map((t) => (
                    <td key={t.clave} className={`text-right tabular-nums ${t.clave === 'total' ? 'font-medium' : ''} ${f.tramos[t.clave] === 0 ? 'text-tenue' : t.clave !== 'porVencer' && t.clave !== 'total' ? 'text-peligro' : ''}`}>
                      {f.tramos[t.clave] === 0 ? '—' : formatoMoneda(f.tramos[t.clave], f.moneda)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
            {data.totales.length > 0 && (
              <tfoot>
                {data.totales.map((t) => (
                  <tr key={t.moneda}>
                    <td className="font-semibold">Total {t.moneda === 'USD' ? 'dólares' : 'soles'}</td>
                    <td />
                    {TRAMOS.map((x) => <td key={x.clave} className="text-right font-semibold tabular-nums">{formatoMoneda(t.tramos[x.clave], t.moneda)}</td>)}
                  </tr>
                ))}
              </tfoot>
            )}
          </table>
        </div>
      )}
    </>
  )
}
