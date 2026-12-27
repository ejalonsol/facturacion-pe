import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { TablaPaginada } from '../../components/TablaPaginada'
import { Aviso, Cargando, Casilla, Dato, Encabezado, Etiqueta, Modal, Select } from '../../components/ui'
import { fechaLocal, formatoMoneda } from '../../lib/formato'
import type { CuentaFila, TipoCuenta } from '../../lib/types'
import { listarCuentas } from './api'
import { CLAVE_TESORERIA, useCuenta } from './hooks'

export const TEXTOS = {
  COBRAR: {
    titulo: 'Cuentas por cobrar', tercero: 'Cliente', operacion: 'cobro', operaciones: 'Cobros', ruta: '/tesoreria/cobros',
    descripcion: 'Facturas, boletas y notas de débito con saldo. Las notas de crédito y los cobros lo reducen.',
  },
  PAGAR: {
    titulo: 'Cuentas por pagar', tercero: 'Proveedor', operacion: 'pago', operaciones: 'Pagos', ruta: '/tesoreria/pagos',
    descripcion: 'Compras con saldo por pagar a proveedores, con su fecha de vencimiento.',
  },
} as const

/** Vencida, por vencer o pagada, según el saldo y el primer vencimiento pendiente. */
export function EstadoCuenta({ c }: { c: CuentaFila }) {
  if (c.estado === 'ANULADA') return <Etiqueta color="rojo">Anulada</Etiqueta>
  if (c.saldo < 0) return <Etiqueta color="azul">Saldo a favor</Etiqueta>
  if (c.saldo === 0) return <Etiqueta color="verde">Pagada</Etiqueta>
  if (c.diasVencido > 0) return <Etiqueta color="rojo">Vencida hace {c.diasVencido} d</Etiqueta>
  return <Etiqueta color="ambar">Por vencer</Etiqueta>
}

export function CuentasPage({ tipo }: { tipo: TipoCuenta }) {
  const t = TEXTOS[tipo]
  const [pendientes, setPendientes] = useState(true)
  const [moneda, setMoneda] = useState('')
  const [abierta, setAbierta] = useState<number | null>(null)
  const filtro = { pendientes, moneda: moneda || undefined }

  return (
    <>
      <Encabezado titulo={t.titulo} descripcion={t.descripcion}
        accion={<Link to={`${t.ruta}?nuevo`} className="btn-pri">+ Registrar {t.operacion}</Link>} />
      <TablaPaginada<CuentaFila>
        clave={[CLAVE_TESORERIA, 'cuentas', tipo, filtro]}
        cargar={(q, page) => listarCuentas(tipo, q, page, filtro)}
        placeholder={`${t.tercero}, documento o serie-número`}
        vacio={pendientes ? 'No hay saldos pendientes.' : 'Aún no hay comprobantes.'}
        onFila={(c) => setAbierta(c.id)}
        filtros={
          <>
            <Select aria-label="Moneda" className="w-auto" value={moneda} onChange={(e) => setMoneda(e.target.value)}>
              <option value="">Soles y dólares</option>
              <option value="PEN">Soles</option>
              <option value="USD">Dólares</option>
            </Select>
            <Casilla texto="Solo pendientes" checked={pendientes} onChange={(e) => setPendientes(e.target.checked)} />
          </>
        }
        columnas={[
          { titulo: 'Emisión', celda: (c) => <span className="tabular-nums">{fechaLocal(c.fechaEmision)}</span> },
          { titulo: 'Comprobante', celda: (c) => <span className="whitespace-nowrap font-medium tabular-nums">{c.referencia}</span> },
          { titulo: t.tercero, celda: (c) => <div><div>{c.terceroNombre}</div><div className="text-xs tabular-nums text-tenue">{c.terceroDocumento ?? 'Sin documento'}</div></div> },
          { titulo: 'Vence', celda: (c) => <span className="tabular-nums">{fechaLocal(c.vencimiento)}</span> },
          { titulo: 'Importe', className: 'text-right', celda: (c) => <span className="tabular-nums text-tenue">{formatoMoneda(c.importe, c.moneda)}</span> },
          { titulo: 'Saldo', className: 'text-right', celda: (c) => <span className="font-medium tabular-nums">{formatoMoneda(c.saldo, c.moneda)}</span> },
          { titulo: 'Estado', celda: (c) => <EstadoCuenta c={c} /> },
        ]}
      />
      <Modal abierto={abierta != null} titulo={t.titulo.replace('Cuentas', 'Cuenta')} onCerrar={() => setAbierta(null)} ancho="w-[min(760px,96vw)]">
        {abierta != null && <DetalleCuenta id={abierta} tipo={tipo} />}
      </Modal>
    </>
  )
}

function DetalleCuenta({ id, tipo }: { id: number; tipo: TipoCuenta }) {
  const t = TEXTOS[tipo]
  const { puede } = useAuth()
  const { data, isLoading, error } = useCuenta(id)
  if (isLoading) return <Cargando />
  if (error || !data) return <Aviso>{(error as Error)?.message ?? 'No se encontró la cuenta'}</Aviso>
  const c = data.cuenta
  const m = (n: number) => formatoMoneda(n, c.moneda)
  const notas = data.abonos.filter((a) => a.tipo === 'NOTA_CREDITO')
  const registra = tipo === 'COBRAR' ? puede('VENDEDOR', 'CONTADOR') : puede('CONTADOR')
  return (
    <div className="space-y-5">
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
        <Dato titulo="Comprobante">{c.referencia}</Dato>
        <Dato titulo="Emisión">{fechaLocal(c.fechaEmision)}</Dato>
        <Dato titulo="Estado"><EstadoCuenta c={c} /></Dato>
        <Dato titulo={t.tercero}>{c.terceroNombre}<div className="text-tenue">{c.terceroDocumento ?? 'Sin documento'}</div></Dato>
        <Dato titulo="Importe">{m(c.importe)}</Dato>
        <Dato titulo="Saldo"><span className="font-semibold">{m(c.saldo)}</span></Dato>
      </dl>

      <div className="overflow-x-auto rounded-md border border-borde">
        <table className="tabla">
          <thead><tr><th>Vencimiento</th><th>Fecha</th><th className="text-right">Monto</th><th className="text-right">Pendiente</th></tr></thead>
          <tbody>
            {data.vencimientos.map((v) => (
              <tr key={v.numero}>
                <td className="tabular-nums">{data.vencimientos.length > 1 ? `Cuota ${v.numero}` : 'Único'}</td>
                <td className="tabular-nums">{fechaLocal(v.fecha)}</td>
                <td className="text-right tabular-nums">{m(v.monto)}</td>
                <td className="text-right tabular-nums">{v.pendiente > 0 ? m(v.pendiente) : <span className="text-tenue">—</span>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <section>
        <h3 className="mb-2 text-sm font-semibold">{t.operaciones} y notas de crédito</h3>
        {data.operaciones.length === 0 && notas.length === 0 ? (
          <p className="text-sm text-tenue">Sin {t.operaciones.toLowerCase()} registrados.</p>
        ) : (
          <ul className="divide-y divide-borde rounded-md border border-borde text-sm">
            {data.operaciones.map((o) => {
              const aplicado = data.abonos.find((a) => a.tipo !== 'NOTA_CREDITO' && a.origenId === o.id)
              return (
                <li key={`o${o.id}`} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2">
                  <span><span className="tabular-nums">{fechaLocal(o.fecha)}</span> · {o.medioDescripcion}
                    {o.numeroOperacion && <span className="text-tenue"> · {o.numeroOperacion}</span>}</span>
                  <span className="tabular-nums">{m(aplicado?.monto ?? o.total)}</span>
                </li>
              )
            })}
            {notas.map((a) => (
              <li key={`n${a.origenId}`} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2">
                <span><span className="tabular-nums">{fechaLocal(a.fecha)}</span> · Nota de crédito</span>
                <span className="tabular-nums">{m(a.monto)}</span>
              </li>
            ))}
          </ul>
        )}
      </section>

      {registra && c.estado === 'VIGENTE' && c.saldo > 0 && (
        <div className="flex justify-end border-t border-borde pt-4">
          <Link to={`${t.ruta}?nuevo&cuenta=${c.id}`} className="btn-pri">Registrar {t.operacion}</Link>
        </div>
      )}
    </div>
  )
}
