import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { TablaPaginada, type Columna } from '../../components/TablaPaginada'
import { Encabezado, Etiqueta, Select } from '../../components/ui'
import { formatoCantidad, formatoCosto, formatoSoles } from '../../lib/formato'
import type { StockFila } from '../../lib/types'
import { listarStock } from './api'
import { CLAVE_INVENTARIO, useAlmacenes } from './hooks'

export function StockPage() {
  const { puede } = useAuth()
  const veCostos = puede('ALMACEN', 'CONTADOR')
  const { activos } = useAlmacenes()
  const [almacenId, setAlmacenId] = useState<number | null>(null)
  const [bajoMinimo, setBajoMinimo] = useState(false)
  const [conSaldo, setConSaldo] = useState(true)
  const filtro = { almacenId, bajoMinimo, conSaldo }

  const columnas: Columna<StockFila>[] = [
    { titulo: 'Producto', celda: (s) => <><span className="font-medium">{s.producto.codigo}</span> <span className="text-tenue">{s.producto.descripcion}</span></> },
    { titulo: 'Almacén', celda: (s) => s.almacen.codigo },
    {
      titulo: 'Cantidad', className: 'text-right', celda: (s) => (
        <span className="tabular-nums">{formatoCantidad(s.cantidad)} <span className="text-tenue">{s.unidad}</span>
          {s.bajoMinimo && <span className="ml-2"><Etiqueta color="ambar">bajo mínimo</Etiqueta></span>}</span>
      ),
    },
    { titulo: 'Mínimo', className: 'text-right', celda: (s) => <span className="tabular-nums text-tenue">{s.stockMinimo != null ? formatoCantidad(s.stockMinimo) : '—'}</span> },
  ]
  if (veCostos) {
    columnas.push(
      { titulo: 'Costo promedio', className: 'text-right', celda: (s) => <span className="tabular-nums">{formatoCosto(s.costoPromedio ?? 0)}</span> },
      { titulo: 'Valor', className: 'text-right', celda: (s) => <span className="tabular-nums">{formatoSoles(s.valor ?? 0)}</span> },
    )
  }

  return (
    <>
      <Encabezado titulo="Stock por almacén"
        descripcion={veCostos ? 'Cantidades al día y su valor a costo promedio ponderado.' : 'Cantidades disponibles al día.'} />
      <TablaPaginada<StockFila>
        clave={[CLAVE_INVENTARIO, 'stock', filtro]}
        cargar={(q, page) => listarStock(q, page, filtro)}
        placeholder="Código o descripción"
        vacio="Aún no hay stock: registra una compra o un saldo inicial."
        columnas={columnas}
        filtros={
          <>
            <Select aria-label="Almacén" className="w-auto" value={almacenId ?? ''}
              onChange={(e) => setAlmacenId(e.target.value === '' ? null : Number(e.target.value))}>
              <option value="">Todos los almacenes</option>
              {activos.map((a) => <option key={a.id} value={a.id}>{a.codigo} · {a.nombre}</option>)}
            </Select>
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" className="casilla" checked={bajoMinimo} onChange={(e) => setBajoMinimo(e.target.checked)} />
              Bajo el mínimo
            </label>
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" className="casilla" checked={conSaldo} onChange={(e) => setConSaldo(e.target.checked)} />
              Solo con saldo
            </label>
          </>
        }
      />
    </>
  )
}
