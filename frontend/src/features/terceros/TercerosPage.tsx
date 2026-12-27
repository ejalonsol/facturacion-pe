import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { PaginaMaestro } from '../../components/PaginaMaestro'
import { Aviso, Campo, Casilla, EstadoActivo, Input, PieFormulario, Select, erroresDeApi } from '../../components/ui'
import { rucValido } from '../../lib/documentos'
import type { Tercero } from '../../lib/types'
import { listarTerceros, type TipoTercero } from './api'
import { useGuardarTercero, useTiposDocumento } from './hooks'

const TEXTOS = {
  clientes: {
    titulo: 'Clientes',
    descripcion: 'A quién vendes. Una factura exige un cliente con RUC.',
    nombre: 'cliente',
    roles: ['VENDEDOR', 'CONTADOR'] as const,
  },
  proveedores: {
    titulo: 'Proveedores',
    descripcion: 'A quién compras.',
    nombre: 'proveedor',
    roles: ['ALMACEN', 'CONTADOR'] as const,
  },
}

const SIGLAS: Record<string, string> = { '1': 'DNI', '4': 'CE', '6': 'RUC', '7': 'Pasaporte' }

export function TercerosPage({ tipo }: { tipo: TipoTercero }) {
  const { puede } = useAuth()
  const t = TEXTOS[tipo]
  return (
    <PaginaMaestro<Tercero>
      key={tipo}
      titulo={t.titulo}
      descripcion={t.descripcion}
      nombre={t.nombre}
      puedeEditar={puede(...t.roles)}
      tabla={{
        clave: tipo,
        cargar: (q, page) => listarTerceros(tipo, q, page),
        placeholder: 'Buscar por nombre o número de documento',
        vacio: `Aún no hay ${t.titulo.toLowerCase()}.`,
        columnas: [
          {
            titulo: 'Documento',
            celda: (r) => <span className="tabular-nums text-tenue">{SIGLAS[r.tipoDocumento]} {r.numeroDocumento}</span>,
          },
          { titulo: 'Nombre o razón social', celda: (r) => <span className="font-medium">{r.nombre}</span> },
          { titulo: 'Contacto', celda: (r) => <span className="text-tenue">{[r.email, r.telefono].filter(Boolean).join(' · ') || '—'}</span> },
          { titulo: 'Estado', celda: (r) => <EstadoActivo activo={r.activo} /> },
        ],
      }}
      formulario={(r, cerrar) => <TerceroForm tipo={tipo} tercero={r} onListo={cerrar} />}
    />
  )
}

const opcional = z.string().trim().max(300).optional()

const esquema = z.object({
  tipoDocumento: z.string().min(1, 'Elige el tipo de documento'),
  numeroDocumento: z.string().trim().min(1, 'El número es obligatorio').max(15),
  nombre: z.string().trim().min(1, 'El nombre es obligatorio').max(200),
  direccion: opcional,
  email: z.string().trim().email('Email no válido').optional().or(z.literal('')),
  telefono: z.string().trim().max(30).optional(),
  activo: z.boolean(),
}).superRefine((d, ctx) => {
  const n = d.numeroDocumento.toUpperCase()
  const error =
    d.tipoDocumento === '1' && !/^\d{8}$/.test(n) ? 'El DNI tiene 8 dígitos'
      : d.tipoDocumento === '6' && !rucValido(n) ? 'El RUC no es válido'
      : (d.tipoDocumento === '4' || d.tipoDocumento === '7') && !/^[A-Z0-9]{1,12}$/.test(n) ? 'Hasta 12 letras o dígitos'
      : null
  if (error) ctx.addIssue({ code: 'custom', path: ['numeroDocumento'], message: error })
})
type Datos = z.infer<typeof esquema>

function TerceroForm({ tipo, tercero, onListo }: { tipo: TipoTercero; tercero: Tercero | null; onListo: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const guardar = useGuardarTercero(tipo, tercero)
  const { data: tipos = [] } = useTiposDocumento()
  const { register, handleSubmit, watch, setError: marcar, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: {
      tipoDocumento: tercero?.tipoDocumento ?? '6',
      numeroDocumento: tercero?.numeroDocumento ?? '',
      nombre: tercero?.nombre ?? '',
      direccion: tercero?.direccion ?? '',
      email: tercero?.email ?? '',
      telefono: tercero?.telefono ?? '',
      activo: tercero?.activo ?? true,
    },
  })
  const esRuc = watch('tipoDocumento') === '6'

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
      <div className="grid gap-4 sm:grid-cols-[200px_1fr]">
        <Campo etiqueta="Tipo de documento" error={errors.tipoDocumento?.message} htmlFor="t_tipo">
          <Select id="t_tipo" {...register('tipoDocumento')}>
            {tipos.map((o) => <option key={o.codigo} value={o.codigo}>{o.descripcion}</option>)}
          </Select>
        </Campo>
        <Campo etiqueta="Número" error={errors.numeroDocumento?.message} htmlFor="t_num">
          <Input id="t_num" className="tabular-nums" inputMode={esRuc ? 'numeric' : undefined} autoFocus
            {...register('numeroDocumento')} />
        </Campo>
      </div>
      <Campo etiqueta={esRuc ? 'Razón social' : 'Nombre completo'} error={errors.nombre?.message} htmlFor="t_nombre">
        <Input id="t_nombre" {...register('nombre')} />
      </Campo>
      <Campo etiqueta="Dirección" error={errors.direccion?.message} htmlFor="t_dir">
        <Input id="t_dir" {...register('direccion')} />
      </Campo>
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Email" error={errors.email?.message} ayuda="Para enviarle sus comprobantes" htmlFor="t_email">
          <Input id="t_email" type="email" {...register('email')} />
        </Campo>
        <Campo etiqueta="Teléfono" error={errors.telefono?.message} htmlFor="t_tel">
          <Input id="t_tel" type="tel" {...register('telefono')} />
        </Campo>
      </div>
      {tercero && <Casilla texto="Activo" {...register('activo')} />}
      <PieFormulario onCancelar={onListo} guardando={isSubmitting}
        texto={tercero ? 'Guardar cambios' : `Crear ${TEXTOS[tipo].nombre}`} />
    </form>
  )
}
