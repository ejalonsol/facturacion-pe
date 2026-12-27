import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { useConfirmacion } from '../../components/Confirmacion'
import { PaginaMaestro } from '../../components/PaginaMaestro'
import { Aviso, Campo, Casilla, EstadoActivo, Input, PieFormulario, erroresDeApi } from '../../components/ui'
import type { Categoria } from '../../lib/types'
import { listarCategorias } from './api'
import { CLAVE_CATEGORIAS, useEliminarCategoria, useGuardarCategoria } from './hooks'

export function CategoriasPage() {
  const { puede } = useAuth()
  return (
    <PaginaMaestro<Categoria>
      titulo="Categorías"
      descripcion="Agrupan los productos para buscarlos y filtrarlos."
      nombre="categoría"
      nueva
      puedeEditar={puede('ALMACEN')}
      tabla={{
        clave: CLAVE_CATEGORIAS,
        cargar: (q, page) => listarCategorias(q, page),
        placeholder: 'Buscar por nombre',
        vacio: 'Aún no hay categorías.',
        columnas: [
          { titulo: 'Nombre', celda: (c) => <span className="font-medium">{c.nombre}</span> },
          { titulo: 'Descripción', celda: (c) => <span className="text-tenue">{c.descripcion ?? '—'}</span> },
          { titulo: 'Estado', celda: (c) => <EstadoActivo activo={c.activo} femenino /> },
        ],
      }}
      formulario={(c, cerrar) => <CategoriaForm categoria={c} onListo={cerrar} />}
    />
  )
}

const esquema = z.object({
  nombre: z.string().trim().min(1, 'El nombre es obligatorio').max(100),
  descripcion: z.string().trim().max(300).optional(),
  activo: z.boolean(),
})
type Datos = z.infer<typeof esquema>

function CategoriaForm({ categoria, onListo }: { categoria: Categoria | null; onListo: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const guardar = useGuardarCategoria(categoria)
  const eliminar = useEliminarCategoria()
  const { confirmar, dialogo } = useConfirmacion()
  const { register, handleSubmit, setError: marcar, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: { nombre: categoria?.nombre ?? '', descripcion: categoria?.descripcion ?? '', activo: categoria?.activo ?? true },
  })

  const enviar = handleSubmit(async (d) => {
    setError(null)
    try {
      await guardar.mutateAsync(d)
      onListo()
    } catch (e) {
      setError(erroresDeApi(e, (c, m) => marcar(c as keyof Datos, { message: m })))
    }
  })

  const borrar = async () => {
    if (!categoria) return
    const si = await confirmar({
      titulo: 'Eliminar categoría',
      mensaje: <>¿Eliminar la categoría <strong>{categoria.nombre}</strong>? No se puede deshacer. Si tiene productos, no se elimina: desactívala.</>,
      confirmar: 'Eliminar', peligro: true,
    })
    if (!si) return
    setError(null)
    try {
      await eliminar.mutateAsync(categoria.id)
      onListo()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      <Campo etiqueta="Nombre" error={errors.nombre?.message} htmlFor="c_nombre">
        <Input id="c_nombre" autoFocus {...register('nombre')} />
      </Campo>
      <Campo etiqueta="Descripción" error={errors.descripcion?.message} htmlFor="c_desc">
        <Input id="c_desc" {...register('descripcion')} />
      </Campo>
      {categoria && <Casilla texto="Categoría activa" {...register('activo')} />}
      {categoria && (
        <p className="text-sm text-tenue">
          Una categoría con productos no se puede eliminar: desactívala para que no aparezca en los selectores.{' '}
          <button type="button" className="font-medium text-peligro underline-offset-2 hover:underline" onClick={borrar}>
            Eliminar categoría
          </button>
        </p>
      )}
      <PieFormulario onCancelar={onListo} guardando={isSubmitting} texto={categoria ? 'Guardar cambios' : 'Crear categoría'} />
      {dialogo}
    </form>
  )
}
