import { useState, type FormEvent } from 'react'
import { BuscadorRemoto } from '../../components/BuscadorRemoto'
import { Aviso, Campo, Input, PieFormulario, Select, erroresDeApi } from '../../components/ui'
import { hoyIso } from '../../lib/formato'
import type { ProductoFila, Sentido } from '../../lib/types'
import { buscarProductos, useAlmacenes, useOperacionesDeAjuste, useRegistrarAjuste, useRegistrarTransferencia } from './hooks'

interface Linea { clave: number; producto: ProductoFila | null; cantidad: string; costo: string }

let siguiente = 1
const nueva = (): Linea => ({ clave: siguiente++, producto: null, cantidad: '', costo: '' })
const num = (s: string) => (s.trim() === '' ? NaN : Number(s.replace(',', '.')))
const buscarConStock = buscarProductos(true)

/** Ajuste (saldo inicial, mermas, diferencias…) o transferencia entre almacenes. */
export function DocumentoForm({ tipo, onRegistrado, onCancelar }: {
  tipo: 'AJUSTE' | 'TRANSFERENCIA'
  onRegistrado: (referencia: string) => void
  onCancelar: () => void
}) {
  const esAjuste = tipo === 'AJUSTE'
  const { activos } = useAlmacenes()
  const operaciones = useOperacionesDeAjuste()
  const ajuste = useRegistrarAjuste()
  const transferencia = useRegistrarTransferencia()

  const [fecha, setFecha] = useState(hoyIso())
  const [almacenId, setAlmacenId] = useState<number | ''>(activos.length === 1 ? activos[0].id : '')
  const [destinoId, setDestinoId] = useState<number | ''>('')
  const [operacion, setOperacion] = useState('16')
  const [sentido, setSentido] = useState<Sentido>('ENTRADA')
  const [observacion, setObservacion] = useState('')
  const [lineas, setLineas] = useState<Linea[]>([nueva()])
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const op = operaciones.data?.find((o) => o.codigo === operacion)
  const sentidos = op?.sentidos ?? ['ENTRADA', 'SALIDA']
  const sentidoEfectivo: Sentido = sentidos.includes(sentido) ? sentido : sentidos[0]
  const conCosto = esAjuste && sentidoEfectivo === 'ENTRADA'

  const cambiar = (clave: number, c: Partial<Linea>) => setLineas((ls) => ls.map((l) => (l.clave === clave ? { ...l, ...c } : l)))

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    const llenas = lineas.filter((l) => l.producto)
    if (almacenId === '') return setError(esAjuste ? 'Elige el almacén' : 'Elige el almacén de origen')
    if (!esAjuste && destinoId === '') return setError('Elige el almacén de destino')
    if (llenas.length === 0) return setError('Agrega al menos un producto')
    if (llenas.some((l) => !(num(l.cantidad) > 0))) return setError('Cada producto necesita una cantidad mayor que cero')
    if (conCosto && llenas.some((l) => l.costo.trim() !== '' && !(num(l.costo) >= 0))) return setError('Revisa los costos')
    const datos = llenas.map((l) => ({
      productoId: l.producto!.id, cantidad: num(l.cantidad),
      costoUnitario: conCosto && l.costo.trim() !== '' ? num(l.costo) : undefined,
    }))
    setEnviando(true)
    try {
      const d = esAjuste
        ? await ajuste.mutateAsync({ fecha, almacenId, operacion, sentido: sentidoEfectivo, observacion: observacion.trim() || undefined, lineas: datos })
        : await transferencia.mutateAsync({ fecha, almacenId, almacenDestinoId: destinoId as number, observacion: observacion.trim() || undefined, lineas: datos })
      onRegistrado(d.referencia)
    } catch (err) {
      setError(erroresDeApi(err, () => {}))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Fecha" htmlFor="d_fecha">
          <Input id="d_fecha" type="date" max={hoyIso()} value={fecha} onChange={(e) => setFecha(e.target.value)} />
        </Campo>
        <Campo etiqueta={esAjuste ? 'Almacén' : 'Sale de'} htmlFor="d_alm">
          <Select id="d_alm" value={almacenId} onChange={(e) => setAlmacenId(e.target.value === '' ? '' : Number(e.target.value))}>
            <option value="">Elige…</option>
            {activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
          </Select>
        </Campo>
        {esAjuste ? (
          <>
            <Campo etiqueta="Motivo (tabla 12 SUNAT)" htmlFor="d_op">
              <Select id="d_op" value={operacion} onChange={(e) => setOperacion(e.target.value)}>
                {(operaciones.data ?? []).map((o) => <option key={o.codigo} value={o.codigo}>{o.codigo} · {o.descripcion}</option>)}
              </Select>
            </Campo>
            <fieldset>
              <legend className="mb-1.5 block text-sm font-medium text-tenue">Movimiento</legend>
              <div className="flex min-h-[44px] items-center gap-5">
                {(['ENTRADA', 'SALIDA'] as Sentido[]).map((s) => (
                  <label key={s} className={`flex items-center gap-2 text-sm ${sentidos.includes(s) ? '' : 'opacity-50'}`}>
                    <input type="radio" name="sentido" value={s} disabled={!sentidos.includes(s)}
                      checked={sentidoEfectivo === s} onChange={() => setSentido(s)} />
                    {s === 'ENTRADA' ? 'Entrada' : 'Salida'}
                  </label>
                ))}
              </div>
            </fieldset>
          </>
        ) : (
          <Campo etiqueta="Entra a" htmlFor="d_dest">
            <Select id="d_dest" value={destinoId} onChange={(e) => setDestinoId(e.target.value === '' ? '' : Number(e.target.value))}>
              <option value="">Elige…</option>
              {activos.filter((a) => a.id !== almacenId).map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
            </Select>
          </Campo>
        )}
      </div>

      <div className="space-y-2">
        <div className="text-sm font-medium text-tenue">Productos</div>
        {lineas.map((l, i) => (
          <div key={l.clave} className={`grid items-start gap-2 ${conCosto ? 'grid-cols-[1fr_110px_130px_40px]' : 'grid-cols-[1fr_110px_40px]'}`}>
            <BuscadorRemoto<ProductoFila> clave="productos-stock" buscar={buscarConStock} valor={l.producto}
              onElegir={(p) => cambiar(l.clave, { producto: p })} texto={(p) => `${p.codigo} · ${p.descripcion}`}
              placeholder="Producto" />
            <Input aria-label={`Cantidad, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal" placeholder="Cantidad"
              value={l.cantidad} onChange={(e) => cambiar(l.clave, { cantidad: e.target.value })} />
            {conCosto && (
              <Input aria-label={`Costo unitario, línea ${i + 1}`} className="text-right tabular-nums" inputMode="decimal" placeholder="Costo prom."
                value={l.costo} onChange={(e) => cambiar(l.clave, { costo: e.target.value })} />
            )}
            <button type="button" className="btn-ghost px-2 text-lg" aria-label={`Quitar línea ${i + 1}`} disabled={lineas.length === 1}
              onClick={() => setLineas((ls) => ls.filter((x) => x.clave !== l.clave))}>×</button>
          </div>
        ))}
        <button type="button" className="btn-sec" onClick={() => setLineas((ls) => [...ls, nueva()])}>+ Agregar producto</button>
        <p className="text-sm text-tenue">
          {conCosto ? 'Costo unitario en soles, con IGV. Si lo dejas vacío, entra al costo promedio de esa fecha.'
            : esAjuste ? 'Las salidas se valorizan al costo promedio de esa fecha.'
            : 'La mercadería sale al costo promedio del almacén de origen y entra con ese mismo costo.'}
        </p>
      </div>

      <Campo etiqueta="Observación" htmlFor="d_obs">
        <Input id="d_obs" maxLength={300} value={observacion} onChange={(e) => setObservacion(e.target.value)} />
      </Campo>
      <PieFormulario onCancelar={onCancelar} guardando={enviando} texto={esAjuste ? 'Registrar ajuste' : 'Registrar transferencia'} />
    </form>
  )
}
