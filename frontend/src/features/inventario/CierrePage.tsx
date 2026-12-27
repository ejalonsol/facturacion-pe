import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Cargando, Encabezado, Etiqueta } from '../../components/ui'
import { nombreMes } from '../../lib/formato'
import { useCerrarMes, usePeriodos, useReabrirMes } from './hooks'

/** Cierre mensual: un mes cerrado ya no admite movimientos, así el kardex declarado no cambia. */
export function CierrePage() {
  const { puede, esAdmin } = useAuth()
  const { data, isLoading, error } = usePeriodos()
  const cerrar = useCerrarMes()
  const reabrir = useReabrirMes()
  const [confirmar, setConfirmar] = useState(false)
  const [aviso, setAviso] = useState<{ tipo: 'ok' | 'error'; texto: string } | null>(null)

  if (isLoading) return <Cargando />
  if (error || !data) return <Aviso>{(error as Error)?.message ?? 'No se pudo leer el estado'}</Aviso>

  const accion = async (fn: () => Promise<unknown>, ok: string) => {
    setAviso(null)
    try {
      await fn()
      setAviso({ tipo: 'ok', texto: ok })
    } catch (e) {
      setAviso({ tipo: 'error', texto: (e as Error).message })
    } finally {
      setConfirmar(false)
    }
  }
  const siguiente = data.siguienteACerrar

  return (
    <>
      <Encabezado titulo="Cierre de período"
        descripcion="Los meses se cierran en orden. Un mes cerrado no admite compras, ajustes ni transferencias con fecha en él." />
      {aviso && <div className="mb-4"><Aviso tipo={aviso.tipo}>{aviso.texto}</Aviso></div>}

      <section className="tarjeta mb-6 flex flex-wrap items-center justify-between gap-4 p-5">
        <div>
          <div className="text-sm text-tenue">Inventario cerrado hasta</div>
          <div className="text-xl font-semibold first-letter:uppercase">{data.cerradoHasta ? nombreMes(data.cerradoHasta) : 'Ningún mes cerrado'}</div>
        </div>
        {puede('CONTADOR') && (
          confirmar ? (
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-sm">¿Cerrar {nombreMes(siguiente)}?</span>
              <button type="button" className="btn-sec" onClick={() => setConfirmar(false)}>No</button>
              <button type="button" className="btn-pri" disabled={cerrar.isPending}
                onClick={() => accion(() => cerrar.mutateAsync(siguiente), `Se cerró ${nombreMes(siguiente)}.`)}>Sí, cerrar</button>
            </div>
          ) : (
            <button type="button" className="btn-pri" onClick={() => setConfirmar(true)}>Cerrar {nombreMes(siguiente)}</button>
          )
        )}
      </section>

      <div className="tarjeta overflow-hidden">
        {data.historial.length === 0 ? <p className="px-6 py-14 text-center text-tenue">Aún no se ha cerrado ningún mes.</p> : (
          <table className="tabla">
            <thead><tr><th>Mes</th><th>Estado</th><th>Cerrado el</th><th>Reabierto el</th><th><span className="sr-only">Acciones</span></th></tr></thead>
            <tbody>
              {data.historial.map((p) => (
                <tr key={p.mes}>
                  <td className="first-letter:uppercase">{nombreMes(p.mes)}</td>
                  <td>{p.cerrado ? <Etiqueta color="azul">Cerrado</Etiqueta> : <Etiqueta>Abierto</Etiqueta>}</td>
                  <td className="tabular-nums text-tenue">{p.cerradoEn ? new Date(p.cerradoEn).toLocaleString('es-PE') : '—'}</td>
                  <td className="tabular-nums text-tenue">{p.reabiertoEn ? new Date(p.reabiertoEn).toLocaleString('es-PE') : '—'}</td>
                  <td className="text-right">
                    {esAdmin && p.cerrado && p.mes === data.cerradoHasta && (
                      <button type="button" className="btn-ghost" disabled={reabrir.isPending}
                        onClick={() => accion(() => reabrir.mutateAsync(p.mes), `Se reabrió ${nombreMes(p.mes)}.`)}>Reabrir</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
      {esAdmin && <p className="mt-3 text-sm text-tenue">Solo se puede reabrir el último mes cerrado; queda registrado quién y cuándo.</p>}
    </>
  )
}
