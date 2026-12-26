import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { nombreRol } from '../../lib/types'
import { Aviso, Campo, Encabezado, Input } from '../../components/ui'
import { useCambiarClave } from './hooks'

const esquema = z.object({
  actual: z.string().min(1, 'Ingresa tu contraseña actual'),
  nueva: z.string().min(8, 'Mínimo 8 caracteres').max(72, 'Máximo 72 caracteres'),
  repetir: z.string(),
}).refine((d) => d.nueva === d.repetir, { path: ['repetir'], message: 'Las contraseñas no coinciden' })
type Datos = z.infer<typeof esquema>

export function PerfilPage() {
  const { usuario, empresas, recargar } = useAuth()
  const cambiar = useCambiarClave()
  const [msg, setMsg] = useState<{ tipo: 'ok' | 'error'; texto: string } | null>(null)
  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<Datos>({ resolver: zodResolver(esquema) })

  const enviar = handleSubmit(async (d) => {
    setMsg(null)
    try {
      await cambiar.mutateAsync({ actual: d.actual, nueva: d.nueva })
      reset()
      await recargar()
      setMsg({ tipo: 'ok', texto: 'Contraseña actualizada.' })
    } catch (e) {
      setMsg({ tipo: 'error', texto: (e as Error).message })
    }
  })

  return (
    <div>
      <Encabezado titulo="Mi perfil" descripcion={`${usuario?.nombre} · ${usuario?.email}`} />

      {usuario?.debeCambiarClave && (
        <div className="mb-6 max-w-3xl"><Aviso tipo="aviso">Antes de continuar, cambia la contraseña que te asignaron.</Aviso></div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <form onSubmit={enviar} noValidate className="tarjeta space-y-4 p-6">
          <h2 className="text-lg font-semibold">Cambiar contraseña</h2>
          {msg && <Aviso tipo={msg.tipo}>{msg.texto}</Aviso>}
          <Campo etiqueta="Contraseña actual" error={errors.actual?.message} htmlFor="actual">
            <Input id="actual" type="password" autoComplete="current-password" {...register('actual')} />
          </Campo>
          <Campo etiqueta="Nueva contraseña" error={errors.nueva?.message} ayuda="Mínimo 8 caracteres" htmlFor="nueva">
            <Input id="nueva" type="password" autoComplete="new-password" {...register('nueva')} />
          </Campo>
          <Campo etiqueta="Repite la nueva contraseña" error={errors.repetir?.message} htmlFor="repetir">
            <Input id="repetir" type="password" autoComplete="new-password" {...register('repetir')} />
          </Campo>
          <div className="flex justify-end pt-2">
            <button type="submit" className="btn-pri" disabled={isSubmitting}>Guardar contraseña</button>
          </div>
        </form>

        <section className="tarjeta p-6">
          <h2 className="mb-1 text-lg font-semibold">Mis empresas</h2>
          {usuario?.superadmin && <p className="mb-3 text-sm text-tenue">Como superadministrador tienes acceso a todas las empresas activas.</p>}
          {empresas.length === 0 ? <p className="text-sm text-tenue">Sin empresas asignadas.</p> : (
            <ul className="mt-3 divide-y divide-borde rounded-md border border-borde">
              {empresas.map((e) => (
                <li key={e.id} className="flex flex-wrap items-center justify-between gap-2 px-4 py-3">
                  <div className="min-w-0">
                    <p className="font-medium">{e.razonSocial}</p>
                    <p className="text-sm tabular-nums text-tenue">RUC {e.ruc}</p>
                  </div>
                  <span className="text-sm text-tenue">{nombreRol(e.rol)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  )
}
