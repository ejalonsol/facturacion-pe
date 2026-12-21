import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { api } from '../../lib/api'
import { ROLES, type Empresa, type Pagina, type Rol, type Usuario } from '../../lib/types'
import { Aviso, Campo, Input, Select } from '../../components/ui'

const esquema = (nuevo: boolean) => z.object({
  nombre: z.string().trim().min(1, 'El nombre es obligatorio').max(150),
  email: z.string().trim().min(1, 'El email es obligatorio').email('Email no válido'),
  password: nuevo
    ? z.string().min(8, 'Mínimo 8 caracteres').max(72)
    : z.string().max(72).refine((v) => v === '' || v.length >= 8, 'Mínimo 8 caracteres'),
  activo: z.boolean(),
  superadmin: z.boolean(),
})
type Datos = z.infer<ReturnType<typeof esquema>>

/** Rol por empresa; '' = sin acceso. */
type Roles = Record<number, Rol | ''>

export function UsuarioForm({ usuario, onGuardado, onCancelar }: {
  usuario: Usuario | null
  onGuardado: () => void
  onCancelar: () => void
}) {
  const yo = useAuth()
  const soySuper = !!yo.usuario?.superadmin
  const nuevo = usuario === null
  const esYo = usuario?.id === yo.usuario?.id
  const [error, setError] = useState<string | null>(null)
  const [roles, setRoles] = useState<Roles>(() =>
    Object.fromEntries((usuario?.accesos ?? []).map((a) => [a.empresaId, a.rol])))

  // El superadministrador asigna roles en cualquier empresa; un ADMIN solo en la activa.
  const { data: todas } = useQuery({
    queryKey: ['empresas', 'todas'],
    queryFn: () => api<Pagina<Empresa>>('/empresas', { query: { size: 100 } }),
    enabled: soySuper,
  })
  const empresasAsignables = soySuper
    ? (todas?.content ?? []).map((e) => ({ id: e.id, nombre: e.razonSocial, ruc: e.ruc, activa: e.activo }))
    : yo.empresa ? [{ id: yo.empresa.id, nombre: yo.empresa.razonSocial, ruc: yo.empresa.ruc, activa: true }] : []

  const { register, handleSubmit, watch, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema(nuevo)),
    defaultValues: {
      nombre: usuario?.nombre ?? '',
      email: usuario?.email ?? '',
      password: '',
      activo: usuario?.activo ?? true,
      superadmin: usuario?.superadmin ?? false,
    },
  })
  const esSuper = watch('superadmin')

  const enviar = handleSubmit(async (d) => {
    setError(null)
    const accesos = Object.entries(roles)
      .filter(([, rol]) => rol !== '')
      .map(([empresaId, rol]) => ({ empresaId: Number(empresaId), rol }))
    if (!d.superadmin && accesos.length === 0) {
      setError('Asigna al menos una empresa con su rol.')
      return
    }
    const body = { ...d, password: d.password || null, superadmin: soySuper ? d.superadmin : undefined, accesos }
    try {
      if (nuevo) await api('/usuarios', { method: 'POST', body })
      else await api(`/usuarios/${usuario.id}`, { method: 'PUT', body })
      onGuardado()
    } catch (e) {
      setError((e as Error).message)
    }
  })

  return (
    <form onSubmit={enviar} noValidate className="space-y-5">
      {error && <Aviso>{error}</Aviso>}
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Nombre" error={errors.nombre?.message} htmlFor="u_nombre">
          <Input id="u_nombre" autoComplete="off" {...register('nombre')} />
        </Campo>
        <Campo etiqueta="Email" error={errors.email?.message} htmlFor="u_email">
          <Input id="u_email" type="email" autoComplete="off" {...register('email')} />
        </Campo>
        <div className="sm:col-span-2">
          <Campo
            etiqueta={nuevo ? 'Contraseña inicial' : 'Nueva contraseña'}
            error={errors.password?.message}
            ayuda={nuevo ? 'Se le pedirá cambiarla al entrar por primera vez.' : 'Déjala vacía para no cambiarla.'}
            htmlFor="u_pass"
          >
            <Input id="u_pass" type="password" autoComplete="new-password" {...register('password')} />
          </Campo>
        </div>
      </div>

      <div className="flex flex-wrap gap-x-6 text-sm">
        <label className="flex min-h-[44px] items-center gap-3">
          <input type="checkbox" className="casilla" disabled={esYo} {...register('activo')} />
          Usuario activo
        </label>
        {soySuper && (
          <label className="flex min-h-[44px] items-center gap-3">
            <input type="checkbox" className="casilla" disabled={esYo} {...register('superadmin')} />
            Superadministrador
          </label>
        )}
      </div>

      <fieldset>
        <legend className="mb-2 text-sm font-semibold">Acceso por empresa</legend>
        {esSuper && <p className="mb-2 text-sm text-tenue">Un superadministrador entra a todas las empresas como administrador.</p>}
        {empresasAsignables.length === 0 ? (
          <p className="text-sm text-tenue">No hay empresas. Crea una primero.</p>
        ) : (
          <ul className="divide-y divide-borde rounded-md border border-borde">
            {empresasAsignables.map((e) => (
              <li key={e.id} className="flex flex-wrap items-center justify-between gap-3 px-3 py-2">
                <div className="min-w-0">
                  <p className="text-sm font-medium">{e.nombre}{!e.activa && <span className="text-tenue"> (inactiva)</span>}</p>
                  <p className="text-xs tabular-nums text-tenue">RUC {e.ruc}</p>
                </div>
                <Select
                  className="w-48"
                  aria-label={`Rol en ${e.nombre}`}
                  value={roles[e.id] ?? ''}
                  onChange={(ev) => setRoles((r) => ({ ...r, [e.id]: ev.target.value as Rol | '' }))}
                >
                  <option value="">Sin acceso</option>
                  {ROLES.map((r) => <option key={r.valor} value={r.valor}>{r.nombre}</option>)}
                </Select>
              </li>
            ))}
          </ul>
        )}
        <dl className="mt-3 grid gap-1 text-xs text-tenue sm:grid-cols-2">
          {ROLES.map((r) => (
            <div key={r.valor}><dt className="inline font-medium text-texto">{r.nombre}: </dt><dd className="inline">{r.descripcion}</dd></div>
          ))}
        </dl>
      </fieldset>

      <div className="flex flex-wrap justify-end gap-2 border-t border-borde pt-4">
        <button type="button" className="btn-sec" onClick={onCancelar}>Cancelar</button>
        <button type="submit" className="btn-pri" disabled={isSubmitting}>
          {isSubmitting ? 'Guardando…' : nuevo ? 'Crear usuario' : 'Guardar cambios'}
        </button>
      </div>
    </form>
  )
}
