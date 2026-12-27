import { useState, type ReactNode } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Campo, Cargando, Encabezado, Etiqueta, Input } from '../../components/ui'
import { descargar } from '../../lib/descarga'
import { fechaLocal, formatoNumero, hoyIso, nombreMes } from '../../lib/formato'
import { excelRegistro, type Registro } from './api'
import { useRegistroCompras, useRegistroVentas } from './hooks'

const TITULOS: Record<Registro, { titulo: string; descripcion: string; archivo: string }> = {
  ventas: {
    titulo: 'Registro de Ventas 14.1', archivo: 'RegistroVentas',
    descripcion: 'Facturas, boletas y notas del mes, en soles. Las anuladas conservan su número con importes en cero; las notas de crédito restan.',
  },
  compras: {
    titulo: 'Registro de Compras 8.1', archivo: 'RegistroCompras',
    descripcion: 'Compras registradas del mes, en soles. En las facturas, la base y el IGV de lo gravado son crédito fiscal; lo demás va como no gravado.',
  },
}

const dinero = (n: number) => formatoNumero(n)

/** Un registro de SUNAT de un mes: vista previa y descarga en Excel. */
export function RegistroPage({ registro }: { registro: Registro }) {
  const t = TITULOS[registro]
  const { empresa } = useAuth()
  const [periodo, setPeriodo] = useState(hoyIso().slice(0, 7))
  const [error, setError] = useState<string | null>(null)
  const [bajando, setBajando] = useState(false)

  const bajar = async () => {
    setError(null)
    setBajando(true)
    try {
      descargar(await excelRegistro(registro, periodo), `${t.archivo}_${empresa?.ruc ?? ''}_${periodo.replace('-', '')}.xlsx`)
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBajando(false)
    }
  }

  return (
    <>
      <Encabezado titulo={t.titulo} descripcion={t.descripcion}
        accion={<button type="button" className="btn-pri" onClick={bajar} disabled={bajando || !periodo}>
          {bajando ? 'Generando…' : 'Descargar Excel'}</button>} />
      {error && <div className="mb-4"><Aviso>{error}</Aviso></div>}
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <Campo etiqueta="Período" htmlFor="r_periodo" ayuda={periodo ? nombreMes(periodo) : undefined}>
          <Input id="r_periodo" type="month" className="w-auto" max={hoyIso().slice(0, 7)} value={periodo}
            onChange={(e) => setPeriodo(e.target.value)} />
        </Campo>
      </div>
      {registro === 'ventas' ? <TablaVentas periodo={periodo} /> : <TablaCompras periodo={periodo} />}
    </>
  )
}

function Tabla({ cabecera, filas, pie, vacia, columnas }: { cabecera: ReactNode; filas: ReactNode; pie: ReactNode; vacia: boolean; columnas: number }) {
  return (
    <div className="tarjeta overflow-x-auto">
      <table className="tabla min-w-[1100px] text-sm">
        <thead>{cabecera}</thead>
        <tbody>
          {vacia ? <tr><td colSpan={columnas} className="py-8 text-center text-tenue">No hay comprobantes en el período.</td></tr> : filas}
        </tbody>
        {!vacia && <tfoot>{pie}</tfoot>}
      </table>
    </div>
  )
}

function TablaVentas({ periodo }: { periodo: string }) {
  const { data, isLoading, error } = useRegistroVentas(periodo)
  if (isLoading) return <Cargando />
  if (error || !data) return <Aviso>{(error as Error)?.message ?? 'Elige el período'}</Aviso>
  const t = data.totales
  return (
    <Tabla columnas={12} vacia={data.filas.length === 0}
      cabecera={<tr><th>N.º</th><th>Emisión</th><th>Comprobante</th><th>Cliente</th><th className="text-right">Exportación</th>
        <th className="text-right">Base gravada</th><th className="text-right">Exonerada</th><th className="text-right">Inafecta</th>
        <th className="text-right">IGV</th><th className="text-right">Total</th><th>Modifica a</th><th>Estado</th></tr>}
      filas={data.filas.map((f) => (
        <tr key={f.correlativo} className={f.estado === 'ANULADO' ? 'text-tenue' : ''}>
          <td className="tabular-nums">{f.correlativo}</td>
          <td className="tabular-nums">{fechaLocal(f.fechaEmision)}</td>
          <td className="whitespace-nowrap tabular-nums">{f.tipo} {f.serie}-{f.numero}
            {f.moneda === 'USD' && <span className="block text-xs text-tenue">USD · TC {f.tipoCambio.toFixed(3)}</span>}</td>
          <td><div>{f.cliente}</div><div className="text-xs tabular-nums text-tenue">{f.tipoDocumento} · {f.documento}</div></td>
          <td className="text-right tabular-nums">{dinero(f.exportacion)}</td>
          <td className="text-right tabular-nums">{dinero(f.baseGravada)}</td>
          <td className="text-right tabular-nums">{dinero(f.exonerada)}</td>
          <td className="text-right tabular-nums">{dinero(f.inafecta)}</td>
          <td className="text-right tabular-nums">{dinero(f.igv)}</td>
          <td className="text-right font-medium tabular-nums">{dinero(f.total)}</td>
          <td className="whitespace-nowrap tabular-nums">{f.referenciaSerie ? `${f.referenciaTipo} ${f.referenciaSerie}-${f.referenciaNumero}` : ''}</td>
          <td>{f.estado === 'ANULADO' ? <Etiqueta color="rojo">Anulado</Etiqueta> : null}</td>
        </tr>
      ))}
      pie={<tr className="font-semibold"><td colSpan={4}>Totales (S/)</td><td className="text-right tabular-nums">{dinero(t.exportacion)}</td>
        <td className="text-right tabular-nums">{dinero(t.baseGravada)}</td><td className="text-right tabular-nums">{dinero(t.exonerada)}</td>
        <td className="text-right tabular-nums">{dinero(t.inafecta)}</td><td className="text-right tabular-nums">{dinero(t.igv)}</td>
        <td className="text-right tabular-nums">{dinero(t.total)}</td><td colSpan={2} /></tr>} />
  )
}

function TablaCompras({ periodo }: { periodo: string }) {
  const { data, isLoading, error } = useRegistroCompras(periodo)
  if (isLoading) return <Cargando />
  if (error || !data) return <Aviso>{(error as Error)?.message ?? 'Elige el período'}</Aviso>
  const t = data.totales
  return (
    <Tabla columnas={9} vacia={data.filas.length === 0}
      cabecera={<tr><th>N.º</th><th>Emisión</th><th>Vence</th><th>Comprobante</th><th>Proveedor</th>
        <th className="text-right">Base gravada</th><th className="text-right">IGV</th><th className="text-right">No gravada</th>
        <th className="text-right">Total</th></tr>}
      filas={data.filas.map((f) => (
        <tr key={f.correlativo}>
          <td className="tabular-nums">{f.correlativo}</td>
          <td className="tabular-nums">{fechaLocal(f.fechaEmision)}</td>
          <td className="tabular-nums">{fechaLocal(f.fechaVencimiento)}</td>
          <td className="whitespace-nowrap tabular-nums">{f.tipo} {f.serie}-{f.numero}
            {f.moneda === 'USD' && <span className="block text-xs text-tenue">USD · TC {f.tipoCambio.toFixed(3)}</span>}</td>
          <td><div>{f.proveedor}</div><div className="text-xs tabular-nums text-tenue">{f.tipoDocumento} · {f.documento}</div></td>
          <td className="text-right tabular-nums">{dinero(f.baseGravada)}</td>
          <td className="text-right tabular-nums">{dinero(f.igv)}</td>
          <td className="text-right tabular-nums">{dinero(f.noGravada)}</td>
          <td className="text-right font-medium tabular-nums">{dinero(f.total)}</td>
        </tr>
      ))}
      pie={<tr className="font-semibold"><td colSpan={5}>Totales (S/)</td><td className="text-right tabular-nums">{dinero(t.baseGravada)}</td>
        <td className="text-right tabular-nums">{dinero(t.igv)}</td><td className="text-right tabular-nums">{dinero(t.noGravada)}</td>
        <td className="text-right tabular-nums">{dinero(t.total)}</td></tr>} />
  )
}
