import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { PaginaMaestro } from '../../components/PaginaMaestro'
import { Aviso, Campo, Input, PieFormulario, erroresDeApi } from '../../components/ui'
import { fechaLocal, hoyIso } from '../../lib/formato'
import type { TipoCambio } from '../../lib/types'
import { listarTiposCambio } from './api'
import { CLAVE_TIPOS_CAMBIO, useGuardarTipoCambio } from './hooks'

export function TipoCambioPage() {
  const { puede } = useAuth()
  return (
    <PaginaMaestro<TipoCambio>
      titulo="Tipo de cambio"
      descripcion="Dólar a soles por día, para los comprobantes en USD. Se ingresa a mano con el valor publicado por SUNAT."
      nombre="tipo de cambio"
      puedeEditar={puede('CONTADOR')}
      tabla={{
        clave: CLAVE_TIPOS_CAMBIO,
        cargar: listarTiposCambio,
        sinBusqueda: true,
        vacio: 'Registra el tipo de cambio del día antes de emitir en dólares.',
        columnas: [
          { titulo: 'Fecha', celda: (t) => <span className="font-medium tabular-nums">{fechaLocal(t.fecha)}</span> },
          { titulo: 'Compra', className: 'text-right', celda: (t) => <span className="tabular-nums">{t.compra.toFixed(3)}</span> },
          { titulo: 'Venta', className: 'text-right', celda: (t) => <span className="tabular-nums">{t.venta.toFixed(3)}</span> },
        ],
      }}
      formulario={(t, cerrar) => <TipoCambioForm registro={t} onListo={cerrar} />}
    />
  )
}

const tasa = z.coerce.number({ invalid_type_error: 'Indica un número' }).positive('Mayor que cero')
  .refine((n) => Math.round(n * 1000) === n * 1000, 'Máximo 3 decimales')

const esquema = z.object({
  fecha: z.string().min(1, 'Indica la fecha').refine((f) => f <= hoyIso(), 'No puede ser una fecha futura'),
  compra: tasa,
  venta: tasa,
}).refine((d) => d.venta >= d.compra, { path: ['venta'], message: 'La venta no puede ser menor que la compra' })
type Datos = z.infer<typeof esquema>

function TipoCambioForm({ registro, onListo }: { registro: TipoCambio | null; onListo: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const guardar = useGuardarTipoCambio(registro)
  const { register, handleSubmit, setError: marcar, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: { fecha: registro?.fecha ?? hoyIso(), compra: registro?.compra, venta: registro?.venta },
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
      <div className="grid gap-4 sm:grid-cols-3">
        <Campo etiqueta="Fecha" error={errors.fecha?.message} htmlFor="tc_fecha">
          <Input id="tc_fecha" type="date" max={hoyIso()} disabled={!!registro} {...register('fecha')} />
        </Campo>
        <Campo etiqueta="Compra" error={errors.compra?.message} htmlFor="tc_compra">
          <Input id="tc_compra" type="number" step="0.001" min="0" inputMode="decimal" className="tabular-nums" autoFocus {...register('compra')} />
        </Campo>
        <Campo etiqueta="Venta" error={errors.venta?.message} htmlFor="tc_venta">
          <Input id="tc_venta" type="number" step="0.001" min="0" inputMode="decimal" className="tabular-nums" {...register('venta')} />
        </Campo>
      </div>
      <PieFormulario onCancelar={onListo} guardando={isSubmitting} texto={registro ? 'Guardar cambios' : 'Registrar'} />
    </form>
  )
}
