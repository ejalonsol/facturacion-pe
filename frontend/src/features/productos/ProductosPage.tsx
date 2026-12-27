import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { Icono } from '../../components/Icono'
import { PaginaMaestro } from '../../components/PaginaMaestro'
import { EstadoActivo, Modal, Select } from '../../components/ui'
import { formatoSoles } from '../../lib/formato'
import type { ProductoFila } from '../../lib/types'
import { useCategoriasActivas } from '../categorias/hooks'
import { listarProductos } from './api'
import { ImagenPrincipal } from './Galeria'
import { CLAVE_PRODUCTOS } from './hooks'
import { ImportarProductos } from './ImportarProductos'
import { ProductoEditor } from './ProductoForm'

export function ProductosPage() {
  const { puede } = useAuth()
  const editable = puede('ALMACEN')
  const [categoriaId, setCategoriaId] = useState<number | null>(null)
  const [importando, setImportando] = useState(false)
  const { data: categorias = [] } = useCategoriasActivas()

  return (
    <>
      <PaginaMaestro<ProductoFila>
        titulo="Productos"
        descripcion="Bienes y servicios que vendes. El precio de venta (con IGV) lo fija cada compra: el precio de compra más el margen de la empresa."
        nombre="producto"
        puedeEditar={editable}
        modalAncho="w-[min(820px,96vw)]"
        acciones={
          <button type="button" className="btn-sec" onClick={() => setImportando(true)}>
            <Icono nombre="subir" className="h-4 w-4" /> Importar CSV
          </button>
        }
        tabla={{
          clave: [CLAVE_PRODUCTOS, categoriaId],
          cargar: (q, page) => listarProductos(q, page, categoriaId),
          placeholder: 'Buscar por código o descripción',
          vacio: 'Aún no hay productos. Créalos uno a uno o impórtalos desde un CSV.',
          filtros: (
            <Select aria-label="Filtrar por categoría" className="max-w-[220px]" value={categoriaId ?? ''}
              onChange={(e) => setCategoriaId(e.target.value ? Number(e.target.value) : null)}>
              <option value="">Todas las categorías</option>
              {categorias.map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
            </Select>
          ),
          columnas: [
            {
              titulo: 'Producto',
              celda: (p) => (
                <div className="flex items-center gap-3">
                  <ImagenPrincipal productoId={p.id} imagenId={p.imagenPrincipalId} />
                  <div className="min-w-0">
                    <p className="font-medium">{p.descripcion}</p>
                    <p className="text-sm tabular-nums text-tenue">{p.codigo}</p>
                  </div>
                </div>
              ),
            },
            { titulo: 'Categoría', celda: (p) => <span className="text-tenue">{p.categoria?.nombre ?? '—'}</span> },
            { titulo: 'Unidad', celda: (p) => <span className="text-tenue">{p.unidad.descripcion}</span> },
            { titulo: 'Precio', className: 'text-right', celda: (p) => p.precioVenta != null
              ? <span className="tabular-nums">{formatoSoles(p.precioVenta)}</span>
              : <span className="text-sm text-tenue">Sin compras</span> },
            { titulo: 'Estado', celda: (p) => <EstadoActivo activo={p.activo} /> },
          ],
        }}
        formulario={(p, cerrar) => <ProductoEditor productoId={p?.id ?? null} editable={editable} onListo={cerrar} />}
      />
      <Modal abierto={importando} titulo="Importar productos" onCerrar={() => setImportando(false)}>
        {importando && <ImportarProductos onListo={() => setImportando(false)} />}
      </Modal>
    </>
  )
}
