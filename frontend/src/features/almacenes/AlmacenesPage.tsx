import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { PaginaMaestro } from '../../components/PaginaMaestro'
import { Aviso, Campo, Casilla, EstadoActivo, Input, PieFormulario, erroresDeApi } from '../../components/ui'
import type { Almacen } from '../../lib/types'
import { listarAlmacenes } from './api'
import { CLAVE_ALMACENES, useGuardarAlmacen } from './hooks'

export function AlmacenesPage() {
  const { puede } = useAuth()
  return (
    <PaginaMaestro<Almacen>
      titulo="Almacenes"
      descripcion="Dónde se guarda la mercadería. Su stock se ve en Inventario › Stock por almacén."
      nombre="almacén"
      puedeEditar={puede('ALMACEN')}
      tabla={{
        clave: CLAVE_ALMACENES,
        cargar: (q, page) => listarAlmacenes(q, page),
        placeholder: 'Buscar por código o nombre',
        vacio: 'Crea al menos un almacén antes de registrar compras.',
        columnas: [
          { titulo: 'Código', celda: (a) => <span className="font-medium tabular-nums">{a.codigo}</span> },
          { titulo: 'Nombre', celda: (a) => a.nombre },
          { titulo: 'Dirección', celda: (a) => <span className="text-tenue">{a.direccion ?? '—'}</span> },
          { titulo: 'Estado', celda: (a) => <EstadoActivo activo={a.activo} /> },
        ],
      }}
      formulario={(a, cerrar) => <AlmacenForm almacen={a} onListo={cerrar} />}
    />
  )
}

const esquema = z.object({
  codigo: z.string().trim().regex(/^[A-Za-z0-9-]{1,10}$/, 'Hasta 10 letras, dígitos o guiones'),
  nombre: z.string().trim().min(1, 'El nombre es obligatorio').max(100),
  direccion: z.string().trim().max(300).optional(),
  activo: z.boolean(),
})
type Datos = z.infer<typeof esquema>

function AlmacenForm({ almacen, onListo }: { almacen: Almacen | null; onListo: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const guardar = useGuardarAlmacen(almacen)
  const { register, handleSubmit, setError: marcar, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: {
      codigo: almacen?.codigo ?? '', nombre: almacen?.nombre ?? '', direccion: almacen?.direccion ?? '',
      activo: almacen?.activo ?? true,
    },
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
  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      <div className="grid gap-4 sm:grid-cols-[160px_1fr]">
        <Campo etiqueta="Código" error={errors.codigo?.message} htmlFor="a_cod">
          <Input id="a_cod" className="uppercase" autoFocus {...register('codigo')} />
        </Campo>
        <Campo etiqueta="Nombre" error={errors.nombre?.message} htmlFor="a_nom">
          <Input id="a_nom" {...register('nombre')} />
        </Campo>
      </div>
      <Campo etiqueta="Dirección" error={errors.direccion?.message} htmlFor="a_dir">
        <Input id="a_dir" {...register('direccion')} />
      </Campo>
      {almacen && <Casilla texto="Almacén activo" {...register('activo')} />}
      <PieFormulario onCancelar={onListo} guardando={isSubmitting} texto={almacen ? 'Guardar cambios' : 'Crear almacén'} />
    </form>
  )
}
