import { useRef, useState } from 'react'
import { Aviso } from '../../components/ui'
import { TAMANO_MAXIMO, reducirImagen } from '../../lib/imagenes'
import type { Empresa } from '../../lib/types'
import { useCambiarLogo, useLogo } from './hooks'

const TIPOS_LOGO = ['image/jpeg', 'image/png']

/** Logo de los PDF: JPEG o PNG de hasta 2 MB (el navegador lo reduce antes de subirlo). */
export function LogoEmpresa({ empresa }: { empresa: Empresa }) {
  const logo = useLogo(empresa)
  const { subir, quitar } = useCambiarLogo(empresa.id)
  const campo = useRef<HTMLInputElement>(null)
  const [error, setError] = useState<string | null>(null)

  const elegir = async (archivo: File | undefined) => {
    if (!archivo) return
    setError(null)
    if (!TIPOS_LOGO.includes(archivo.type)) return setError('El logo debe ser JPEG o PNG')
    try {
      const reducido = await reducirImagen(archivo)
      if (reducido.size > TAMANO_MAXIMO) return setError('El logo pesa más de 2 MB')
      await subir.mutateAsync({ archivo: reducido, nombre: archivo.name })
    } catch (e) {
      setError((e as Error).message)
    } finally {
      if (campo.current) campo.current.value = ''
    }
  }

  return (
    <div className="space-y-3">
      <div>
        <h2 className="font-semibold">Logo</h2>
        <p className="text-sm text-tenue">Aparece en el PDF de los comprobantes y cotizaciones.</p>
      </div>
      {error && <Aviso>{error}</Aviso>}
      <div className="flex flex-wrap items-center gap-4">
        <div className="grid h-24 w-48 place-items-center overflow-hidden rounded-md border border-borde bg-panel-2">
          {logo.data ? <img src={logo.data} alt="Logo de la empresa" className="max-h-full max-w-full object-contain" />
            : <span className="text-sm text-tenue">{empresa.tieneLogo ? 'Cargando…' : 'Sin logo'}</span>}
        </div>
        <div className="flex flex-wrap gap-2">
          <label className="btn-sec cursor-pointer">
            {subir.isPending ? 'Subiendo…' : empresa.tieneLogo ? 'Cambiar logo' : 'Subir logo'}
            <input ref={campo} type="file" accept="image/png,image/jpeg" className="sr-only" disabled={subir.isPending}
              onChange={(e) => elegir(e.target.files?.[0])} />
          </label>
          {empresa.tieneLogo && (
            <button type="button" className="btn-sec text-peligro" disabled={quitar.isPending}
              onClick={() => quitar.mutateAsync().catch((e: Error) => setError(e.message))}>Quitar</button>
          )}
        </div>
      </div>
    </div>
  )
}
