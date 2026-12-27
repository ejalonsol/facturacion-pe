import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Campo, Input } from '../../components/ui'

const esquema = z.object({
  email: z.string().trim().min(1, 'Ingresa tu email').email('Email no válido'),
  password: z.string().min(1, 'Ingresa tu contraseña'),
})
type Datos = z.infer<typeof esquema>

const PUNTOS = [
  'Facturas, boletas y notas de crédito y débito',
  'Kardex valorizado a costo promedio ponderado',
  'Cuentas por cobrar y por pagar',
  'Varias empresas y roles por usuario',
]

export function LoginPage() {
  const { login } = useAuth()
  const [error, setError] = useState<string | null>(null)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<Datos>({ resolver: zodResolver(esquema) })

  const enviar = handleSubmit(async (d) => {
    setError(null)
    try {
      await login(d.email, d.password)
    } catch (e) {
      setError((e as Error).message)
    }
  })

  return (
    <div className="grid min-h-screen lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
      <section className="relative hidden overflow-hidden border-r border-borde bg-panel lg:flex lg:flex-col lg:justify-between lg:p-12">
        {/* Retícula tenue de fondo */}
        <div
          className="pointer-events-none absolute inset-0 opacity-[0.35]"
          style={{
            backgroundImage: 'linear-gradient(rgb(var(--borde)) 1px, transparent 1px), linear-gradient(90deg, rgb(var(--borde)) 1px, transparent 1px)',
            backgroundSize: '48px 48px',
            maskImage: 'radial-gradient(ellipse at 30% 40%, black 20%, transparent 75%)',
          }}
          aria-hidden="true"
        />
        <div className="relative flex items-center gap-3">
          <span className="grid h-9 w-9 place-items-center rounded-md bg-marca font-bold text-sobre-marca">F</span>
          <span className="text-lg font-semibold tracking-tight">Facturación</span>
        </div>
        <div className="relative max-w-lg">
          <h1 className="text-5xl font-semibold leading-[1.05] tracking-tight">Ventas, compras e inventario en un solo sistema.</h1>
          <ul className="mt-8 space-y-3 text-tenue">
            {PUNTOS.map((p) => (
              <li key={p} className="flex items-center gap-3">
                <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-marca" aria-hidden="true" />{p}
              </li>
            ))}
          </ul>
        </div>
        <p className="relative text-sm text-tenue">Hecho para empresas en Perú · IGV, RUC y series SUNAT</p>
      </section>

      <section className="flex items-center justify-center p-6">
        <form onSubmit={enviar} noValidate className="w-full max-w-sm">
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <span className="grid h-9 w-9 place-items-center rounded-md bg-marca font-bold text-sobre-marca">F</span>
            <span className="text-lg font-semibold">Facturación</span>
          </div>
          <h2 className="text-2xl font-semibold tracking-tight">Iniciar sesión</h2>
          <p className="mt-1 text-sm text-tenue">Usa la cuenta que te dio el administrador.</p>
          <div className="mt-6 space-y-4">
            {error && <Aviso>{error}</Aviso>}
            <Campo etiqueta="Email" error={errors.email?.message} htmlFor="email">
              <Input id="email" type="email" autoComplete="username" autoFocus placeholder="nombre@empresa.pe" {...register('email')} />
            </Campo>
            <Campo etiqueta="Contraseña" error={errors.password?.message} htmlFor="password">
              <Input id="password" type="password" autoComplete="current-password" {...register('password')} />
            </Campo>
            <button type="submit" className="btn-pri w-full" disabled={isSubmitting}>
              {isSubmitting ? 'Entrando…' : 'Entrar'}
            </button>
          </div>
        </form>
      </section>
    </div>
  )
}
