import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { ApiError } from '../../lib/api'
import { rucValido } from '../../lib/documentos'
import type { Empresa } from '../../lib/types'
import { Aviso, Campo, Input } from '../../components/ui'
import { useGuardarEmpresa } from './hooks'

const opcional = z.string().trim().optional().or(z.literal(''))

const esquema = z.object({
  ruc: z.string().trim().regex(/^\d{11}$/, 'El RUC tiene 11 dígitos').refine(rucValido, 'El RUC no es válido'),
  razonSocial: z.string().trim().min(1, 'La razón social es obligatoria').max(200),
  nombreComercial: opcional,
  direccion: opcional,
  ubigeo: z.string().trim().regex(/^(\d{6})?$/, 'El ubigeo tiene 6 dígitos').optional(),
  email: z.string().trim().email('Email no válido').optional().or(z.literal('')),
  telefono: opcional,
  cuentaDetracciones: z.string().trim().regex(/^([0-9-]{1,20})?$/, 'Solo dígitos y guiones, hasta 20').optional(),
  margenVenta: z.coerce.number({ invalid_type_error: 'Indica un porcentaje' }).min(0, 'No puede ser negativo')
    .max(1000, 'Hasta 1000 %').refine((n) => Math.round(n * 100) === n * 100, 'Máximo 2 decimales'),
  diasEmisionAtrasada: z.coerce.number({ invalid_type_error: 'Indica los días' }).int('Días enteros')
    .min(0, 'No puede ser negativo').max(30, 'Hasta 30 días'),
  activo: z.boolean(),
})
type Datos = z.infer<typeof esquema>

/** Alta y edición de empresa. `puedeCambiarRucYEstado`: solo el superadministrador. */
export function EmpresaForm({ empresa, puedeCambiarRucYEstado, onGuardada, onCancelar }: {
  empresa?: Empresa | null
  puedeCambiarRucYEstado: boolean
  onGuardada: (e: Empresa) => void
  onCancelar?: () => void
}) {
  const [error, setError] = useState<string | null>(null)
  const [ok, setOk] = useState(false)
  const guardar = useGuardarEmpresa(empresa)
  const { register, handleSubmit, setError: setErrorCampo, formState: { errors, isSubmitting, isDirty } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: {
      ruc: empresa?.ruc ?? '',
      razonSocial: empresa?.razonSocial ?? '',
      nombreComercial: empresa?.nombreComercial ?? '',
      direccion: empresa?.direccion ?? '',
      ubigeo: empresa?.ubigeo ?? '',
      email: empresa?.email ?? '',
      telefono: empresa?.telefono ?? '',
      cuentaDetracciones: empresa?.cuentaDetracciones ?? '',
      margenVenta: empresa?.margenVenta ?? 40,
      diasEmisionAtrasada: empresa?.diasEmisionAtrasada ?? 3,
      activo: empresa?.activo ?? true,
    },
  })

  const enviar = handleSubmit(async (d) => {
    setError(null)
    setOk(false)
    try {
      const guardada = await guardar.mutateAsync(d)
      setOk(true)
      onGuardada(guardada)
    } catch (e) {
      if (e instanceof ApiError && e.errores) {
        for (const [campo, msg] of Object.entries(e.errores)) setErrorCampo(campo as keyof Datos, { message: msg })
      }
      setError((e as Error).message)
    }
  })

  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      {ok && !onCancelar && <Aviso tipo="ok">Datos guardados.</Aviso>}
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="RUC" error={errors.ruc?.message} htmlFor="e_ruc"
          ayuda={empresa && !puedeCambiarRucYEstado ? 'Solo el superadministrador puede cambiarlo' : undefined}>
          <Input id="e_ruc" inputMode="numeric" maxLength={11} className="tabular-nums"
            disabled={!!empresa && !puedeCambiarRucYEstado} {...register('ruc')} />
        </Campo>
        <Campo etiqueta="Razón social" error={errors.razonSocial?.message} htmlFor="e_rs">
          <Input id="e_rs" {...register('razonSocial')} />
        </Campo>
        <Campo etiqueta="Nombre comercial" error={errors.nombreComercial?.message} htmlFor="e_nc">
          <Input id="e_nc" {...register('nombreComercial')} />
        </Campo>
        <Campo etiqueta="Ubigeo" error={errors.ubigeo?.message} ayuda="Código INEI de 6 dígitos" htmlFor="e_ub">
          <Input id="e_ub" inputMode="numeric" maxLength={6} className="tabular-nums" {...register('ubigeo')} />
        </Campo>
        <div className="sm:col-span-2">
          <Campo etiqueta="Dirección fiscal" error={errors.direccion?.message} htmlFor="e_dir">
            <Input id="e_dir" {...register('direccion')} />
          </Campo>
        </div>
        <Campo etiqueta="Email" error={errors.email?.message} htmlFor="e_em">
          <Input id="e_em" type="email" {...register('email')} />
        </Campo>
        <Campo etiqueta="Teléfono" error={errors.telefono?.message} htmlFor="e_tel">
          <Input id="e_tel" type="tel" {...register('telefono')} />
        </Campo>
        <Campo etiqueta="Cuenta de detracciones" error={errors.cuentaDetracciones?.message} htmlFor="e_det"
          ayuda="Banco de la Nación. Aparece en los comprobantes sujetos a detracción">
          <Input id="e_det" inputMode="numeric" className="tabular-nums" {...register('cuentaDetracciones')} />
        </Campo>
        <Campo etiqueta="Margen de venta (%)" error={errors.margenVenta?.message} htmlFor="e_margen"
          ayuda="Al comprar, precio de venta = precio de compra con IGV + este %. Ej.: 118 + 40 % = 165,20">
          <Input id="e_margen" type="number" min="0" max="1000" step="0.01" inputMode="decimal" className="tabular-nums"
            {...register('margenVenta')} />
        </Campo>
        <Campo etiqueta="Días de emisión atrasada" error={errors.diasEmisionAtrasada?.message} htmlFor="e_dias"
          ayuda="Cuántos días atrás se admite como fecha de una venta (0: solo la de hoy). SUNAT fija su plazo en la fase 7">
          <Input id="e_dias" type="number" min="0" max="30" step="1" inputMode="numeric" className="tabular-nums"
            {...register('diasEmisionAtrasada')} />
        </Campo>
      </div>
      {puedeCambiarRucYEstado && empresa && (
        <label className="flex min-h-[44px] items-center gap-3 text-sm">
          <input type="checkbox" className="casilla" {...register('activo')} />
          Empresa activa
        </label>
      )}
      <div className="flex flex-wrap justify-end gap-2 border-t border-borde pt-4">
        {onCancelar && <button type="button" className="btn-sec" onClick={onCancelar}>Cancelar</button>}
        <button type="submit" className="btn-pri" disabled={isSubmitting || (!!empresa && !isDirty)}>
          {isSubmitting ? 'Guardando…' : empresa ? 'Guardar cambios' : 'Crear empresa'}
        </button>
      </div>
    </form>
  )
}
