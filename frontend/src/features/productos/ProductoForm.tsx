import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Aviso, Campo, Cargando, Casilla, Input, PieFormulario, Select, erroresDeApi } from '../../components/ui'
import { formatoSoles } from '../../lib/formato'
import type { Producto } from '../../lib/types'
import { useCategoriasActivas } from '../categorias/hooks'
import { Galeria } from './Galeria'
import { useCatalogosProducto, useGuardarProducto, useProducto } from './hooks'

const numeroOpcional = z.preprocess((v) => (v === '' || v == null ? null : Number(v)),
  z.number({ invalid_type_error: 'Indica un número' }).min(0, 'No puede ser negativo').nullable())

const esquema = z.object({
  codigo: z.string().trim().min(1, 'El código es obligatorio').max(30),
  descripcion: z.string().trim().min(1, 'La descripción es obligatoria').max(250),
  categoriaId: z.string(),
  unidad: z.string().min(1),
  afectacion: z.string().min(1),
  controlaStock: z.boolean(),
  stockMinimo: numeroOpcional,
  detraccion: z.string(),
  activo: z.boolean(),
})
type Datos = z.infer<typeof esquema>

/**
 * Alta y edición de un producto. Al crear, el formulario pasa a modo edición para poder agregar imágenes,
 * que se guardan contra un producto que ya existe.
 */
export function ProductoEditor({ productoId, editable, onListo }: {
  productoId: number | null
  editable: boolean
  onListo: () => void
}) {
  const [id, setId] = useState(productoId)
  const { data: producto, isLoading } = useProducto(id)
  if (id != null && (isLoading || !producto)) return <Cargando />
  return (
    <div className="space-y-6">
      <ProductoForm key={producto ? `${producto.id}-${producto.version}` : 'nuevo'} producto={producto ?? null}
        editable={editable} onCreado={(p) => setId(p.id)} onListo={onListo} />
      {producto
        ? <div className="border-t border-borde pt-5"><Galeria productoId={producto.id} imagenes={producto.imagenes} editable={editable} /></div>
        : <p className="text-sm text-tenue">Podrás agregar hasta 3 imágenes después de crear el producto.</p>}
    </div>
  )
}

function ProductoForm({ producto, editable, onCreado, onListo }: {
  producto: Producto | null
  editable: boolean
  onCreado: (p: Producto) => void
  onListo: () => void
}) {
  const [error, setError] = useState<string | null>(null)
  const [guardado, setGuardado] = useState(false)
  const guardar = useGuardarProducto(producto)
  const { data: catalogos } = useCatalogosProducto()
  const { data: categorias = [] } = useCategoriasActivas()
  const { register, handleSubmit, watch, setError: marcar, formState: { errors, isSubmitting, isDirty } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: {
      codigo: producto?.codigo ?? '',
      descripcion: producto?.descripcion ?? '',
      categoriaId: producto?.categoria ? String(producto.categoria.id) : '',
      unidad: producto?.unidad ?? 'NIU',
      afectacion: producto?.afectacion ?? '10',
      controlaStock: producto?.controlaStock ?? true,
      stockMinimo: producto?.stockMinimo ?? null,
      detraccion: producto?.detraccion ?? '',
      activo: producto?.activo ?? true,
    },
  })
  const esServicio = watch('unidad') === 'ZZ'
  const controla = watch('controlaStock') && !esServicio
  // La categoría actual puede estar desactivada: se sigue mostrando para no perderla al guardar.
  const opcionesCategoria = producto?.categoria && !categorias.some((c) => c.id === producto.categoria!.id)
    ? [...categorias, { id: producto.categoria.id, nombre: `${producto.categoria.nombre} (inactiva)` }]
    : categorias

  const enviar = handleSubmit(async (d) => {
    setError(null)
    setGuardado(false)
    try {
      const p = await guardar.mutateAsync({
        ...d,
        categoriaId: d.categoriaId ? Number(d.categoriaId) : null,
        controlaStock: d.controlaStock && !esServicio,
        stockMinimo: d.controlaStock && !esServicio ? d.stockMinimo : null,
        detraccion: d.detraccion || null,
      })
      if (producto) setGuardado(true)
      else onCreado(p)
    } catch (e) {
      setError(erroresDeApi(e, (c, m) => marcar(c as keyof Datos, { message: m })))
    }
  })

  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      {guardado && !isDirty && <Aviso tipo="ok">Cambios guardados.</Aviso>}
      <fieldset disabled={!editable} className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-[180px_1fr]">
          <Campo etiqueta="Código" error={errors.codigo?.message} htmlFor="p_cod">
            <Input id="p_cod" className="uppercase" autoFocus={!producto} {...register('codigo')} />
          </Campo>
          <Campo etiqueta="Descripción" error={errors.descripcion?.message} htmlFor="p_desc">
            <Input id="p_desc" {...register('descripcion')} />
          </Campo>
        </div>
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo etiqueta="Categoría" htmlFor="p_cat">
            <Select id="p_cat" {...register('categoriaId')}>
              <option value="">Sin categoría</option>
              {opcionesCategoria.map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Unidad" htmlFor="p_uni">
            <Select id="p_uni" {...register('unidad')}>
              {catalogos?.unidades.map((o) => <option key={o.codigo} value={o.codigo}>{o.descripcion}</option>)}
            </Select>
          </Campo>
          <div>
            <span className="mb-1.5 block text-sm font-medium">Precio de venta</span>
            <p className="flex min-h-[44px] items-center text-sm">
              {producto?.precioVenta != null
                ? <span className="font-medium tabular-nums">{formatoSoles(producto.precioVenta)} <span className="font-normal text-tenue">con IGV</span></span>
                : <span className="text-tenue">Se fija con la primera compra</span>}
            </p>
          </div>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo etiqueta="Afectación del IGV" htmlFor="p_afe">
            <Select id="p_afe" {...register('afectacion')}>
              {catalogos?.afectaciones.map((o) => <option key={o.codigo} value={o.codigo}>{o.descripcion}</option>)}
            </Select>
          </Campo>
          <Campo etiqueta="Detracción" ayuda="Solo si el bien o servicio está sujeto al SPOT" htmlFor="p_det">
            <Select id="p_det" {...register('detraccion')}>
              <option value="">No sujeto</option>
              {catalogos?.detracciones.map((o) => <option key={o.codigo} value={o.codigo}>{o.codigo} · {o.descripcion}</option>)}
            </Select>
          </Campo>
        </div>
        <div className="grid items-end gap-4 sm:grid-cols-2">
          <div>
            <Casilla texto="Controla stock" disabled={esServicio} {...register('controlaStock')} />
            {esServicio && <p className="text-sm text-tenue">Un servicio no lleva stock.</p>}
          </div>
          {controla && (
            <Campo etiqueta="Stock mínimo" error={errors.stockMinimo?.message} ayuda="Opcional: avisa cuando baje de aquí" htmlFor="p_min">
              <Input id="p_min" type="number" min="0" step="any" inputMode="decimal" className="tabular-nums" {...register('stockMinimo')} />
            </Campo>
          )}
        </div>
        {producto && <Casilla texto="Producto activo" {...register('activo')} />}
      </fieldset>
      {editable
        ? <PieFormulario onCancelar={onListo} guardando={isSubmitting} deshabilitado={!!producto && !isDirty}
            texto={producto ? 'Guardar cambios' : 'Crear producto'} />
        : <div className="flex justify-end border-t border-borde pt-4"><button type="button" className="btn-sec" onClick={onListo}>Cerrar</button></div>}
    </form>
  )
}
