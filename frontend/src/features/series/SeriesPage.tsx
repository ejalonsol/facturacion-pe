import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useAuth } from '../../auth/AuthContext'
import { Aviso, Campo, Cargando, Encabezado, EstadoActivo, Input, Modal, PieFormulario, Select, erroresDeApi } from '../../components/ui'
import { useCambiarEstadoSerie, useCrearSerie, useSeries, useTiposComprobante } from './hooks'

/** Series de comprobantes. Las configura el administrador de la empresa; el resto solo las consulta. */
export function SeriesPage() {
  const { esAdmin } = useAuth()
  const { data: series, isLoading, error } = useSeries()
  const estado = useCambiarEstadoSerie()
  const [nueva, setNueva] = useState(false)
  const [errorEstado, setErrorEstado] = useState<string | null>(null)

  return (
    <>
      <Encabezado
        titulo="Series"
        descripcion="Cada comprobante se numera dentro de su serie: F001-00000121. Las facturas usan series que empiezan por F y las boletas por B."
        accion={esAdmin ? <button type="button" className="btn-pri" onClick={() => setNueva(true)}>+ Nueva serie</button> : undefined}
      />
      {errorEstado && <div className="mb-4"><Aviso>{errorEstado}</Aviso></div>}
      {error ? <Aviso>{(error as Error).message}</Aviso>
        : isLoading || !series ? <Cargando />
        : series.length === 0 ? <div className="tarjeta p-8 text-center text-tenue">Crea una serie para cada tipo de comprobante que emitas.</div>
        : (
          <div className="tarjeta overflow-x-auto">
            <table className="tabla">
              <thead>
                <tr><th>Serie</th><th>Comprobante</th><th className="text-right">Último número</th><th>Estado</th>{esAdmin && <th><span className="sr-only">Acciones</span></th>}</tr>
              </thead>
              <tbody>
                {series.map((s) => (
                  <tr key={s.id}>
                    <td className="font-medium tabular-nums">{s.serie}</td>
                    <td className="text-tenue">{s.tipoDescripcion}</td>
                    <td className="text-right tabular-nums">{s.correlativo}</td>
                    <td><EstadoActivo activo={s.activo} femenino /></td>
                    {esAdmin && (
                      <td className="text-right">
                        <button type="button" className="btn-sec" disabled={estado.isPending}
                          onClick={() => {
                            setErrorEstado(null)
                            estado.mutate({ serie: s, activo: !s.activo }, { onError: (e) => setErrorEstado(e.message) })
                          }}>
                          {s.activo ? 'Desactivar' : 'Activar'}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      <Modal abierto={nueva} titulo="Nueva serie" onCerrar={() => setNueva(false)}>
        {nueva && <SerieForm onListo={() => setNueva(false)} />}
      </Modal>
    </>
  )
}

const esquema = z.object({
  tipoComprobante: z.string().min(1),
  serie: z.string().trim().regex(/^[A-Za-z0-9]{4}$/, '4 caracteres, por ejemplo F001'),
  ultimoCorrelativo: z.coerce.number({ invalid_type_error: 'Indica un número' }).int('Sin decimales').min(0).max(99_999_999),
}).superRefine((d, ctx) => {
  const letra = d.serie.toUpperCase()[0]
  const ok = d.tipoComprobante === '01' ? letra === 'F' : d.tipoComprobante === '03' ? letra === 'B' : letra === 'F' || letra === 'B'
  if (!ok) ctx.addIssue({ code: 'custom', path: ['serie'], message: d.tipoComprobante === '03' ? 'Empieza por B' : d.tipoComprobante === '01' ? 'Empieza por F' : 'Empieza por F o B' })
})
type Datos = z.infer<typeof esquema>

function SerieForm({ onListo }: { onListo: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const crear = useCrearSerie()
  const { data: tipos = [] } = useTiposComprobante()
  const { register, handleSubmit, setError: marcar, formState: { errors, isSubmitting } } = useForm<Datos>({
    resolver: zodResolver(esquema),
    defaultValues: { tipoComprobante: '01', serie: '', ultimoCorrelativo: 0 },
  })
  const enviar = handleSubmit(async (d) => {
    setError(null)
    try {
      await crear.mutateAsync({ ...d, serie: d.serie.toUpperCase() })
      onListo()
    } catch (e) {
      setError(erroresDeApi(e, (c, m) => marcar(c as keyof Datos, { message: m })))
    }
  })
  return (
    <form onSubmit={enviar} noValidate className="space-y-4">
      {error && <Aviso>{error}</Aviso>}
      <Campo etiqueta="Tipo de comprobante" htmlFor="s_tipo">
        <Select id="s_tipo" {...register('tipoComprobante')}>
          {tipos.map((t) => <option key={t.codigo} value={t.codigo}>{t.descripcion}</option>)}
        </Select>
      </Campo>
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Serie" error={errors.serie?.message} htmlFor="s_serie">
          <Input id="s_serie" className="uppercase tabular-nums" maxLength={4} autoFocus {...register('serie')} />
        </Campo>
        <Campo etiqueta="Último número usado" error={errors.ultimoCorrelativo?.message} htmlFor="s_corr"
          ayuda="0 si la serie es nueva. Si ya emitías con ella, el último número.">
          <Input id="s_corr" type="number" min={0} inputMode="numeric" className="tabular-nums" {...register('ultimoCorrelativo')} />
        </Campo>
      </div>
      <PieFormulario onCancelar={onListo} guardando={isSubmitting} texto="Crear serie" />
    </form>
  )
}
