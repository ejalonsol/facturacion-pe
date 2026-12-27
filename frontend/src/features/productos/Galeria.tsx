import { useRef, useState } from 'react'
import { useConfirmacion } from '../../components/Confirmacion'
import { Icono } from '../../components/Icono'
import { Aviso } from '../../components/ui'
import { reducirImagen, TAMANO_MAXIMO, TIPOS_IMAGEN } from '../../lib/imagenes'
import type { ImagenProducto } from '../../lib/types'
import { useImagenesProducto, useUrlImagen } from './hooks'

export const MAX_IMAGENES = 3

/**
 * Hasta 3 imágenes por producto, opcionales. La primera es la principal (la que se ve en el listado).
 * Se pueden subir, mover, elegir como principal y quitar; cada cambio se guarda al momento.
 */
export function Galeria({ productoId, imagenes, editable }: {
  productoId: number
  imagenes: ImagenProducto[]
  editable: boolean
}) {
  const [error, setError] = useState<string | null>(null)
  const entrada = useRef<HTMLInputElement>(null)
  const { subir, ordenar, eliminar } = useImagenesProducto(productoId)
  const { confirmar, dialogo } = useConfirmacion()
  const ocupado = subir.isPending || ordenar.isPending || eliminar.isPending
  const ordenadas = [...imagenes].sort((a, b) => a.orden - b.orden)
  const ids = ordenadas.map((i) => i.id)
  const libres = MAX_IMAGENES - ordenadas.length

  const elegir = async (archivos: FileList | null) => {
    setError(null)
    const lista = Array.from(archivos ?? []).slice(0, libres)
    for (const archivo of lista) {
      if (!TIPOS_IMAGEN.includes(archivo.type)) {
        setError(`«${archivo.name}» no es JPEG, PNG ni WebP.`)
        continue
      }
      try {
        const reducida = await reducirImagen(archivo)
        if (reducida.size > TAMANO_MAXIMO) {
          setError(`«${archivo.name}» pesa más de 2 MB incluso reducida.`)
          continue
        }
        await subir.mutateAsync({ archivo: reducida, nombre: archivo.name })
      } catch (e) {
        setError((e as Error).message)
        break
      }
    }
    if (entrada.current) entrada.current.value = ''
  }

  const mover = (desde: number, hasta: number) => {
    const nuevo = [...ids]
    const [id] = nuevo.splice(desde, 1)
    nuevo.splice(hasta, 0, id)
    setError(null)
    ordenar.mutate(nuevo, { onError: (e) => setError(e.message) })
  }

  const quitar = async (img: ImagenProducto) => {
    const si = await confirmar({
      titulo: 'Quitar imagen',
      mensaje: <>¿Quitar la imagen <strong className="break-all">{img.nombreArchivo}</strong> del producto?</>,
      confirmar: 'Quitar', peligro: true,
    })
    if (!si) return
    setError(null)
    eliminar.mutate(img.id, { onError: (e) => setError(e.message) })
  }

  return (
    <section aria-labelledby="galeria-titulo" className="space-y-3">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 id="galeria-titulo" className="text-sm font-semibold">Imágenes</h3>
        <p className="text-sm text-tenue">{ordenadas.length} de {MAX_IMAGENES} · opcionales · JPEG, PNG o WebP</p>
      </div>
      {error && <Aviso>{error}</Aviso>}
      <ul className="grid grid-cols-3 gap-3" aria-busy={ocupado}>
        {ordenadas.map((img, i) => (
          <li key={img.id} className="overflow-hidden rounded-md border border-borde bg-panel-2">
            <Miniatura productoId={productoId} imagen={img} principal={i === 0} />
            {editable && (
              <div className="flex items-center justify-between gap-1 border-t border-borde p-1">
                <button type="button" className="btn-ghost min-h-[36px] px-2" disabled={ocupado || i === 0}
                  aria-label={`Mover «${img.nombreArchivo}» a la izquierda`} onClick={() => mover(i, i - 1)}>
                  <Icono nombre="izquierda" className="h-4 w-4" />
                </button>
                {i > 0 && (
                  <button type="button" className="btn-ghost min-h-[36px] px-2 text-xs" disabled={ocupado}
                    onClick={() => mover(i, 0)}>Principal</button>
                )}
                <button type="button" className="btn-ghost min-h-[36px] px-2" disabled={ocupado || i === ordenadas.length - 1}
                  aria-label={`Mover «${img.nombreArchivo}» a la derecha`} onClick={() => mover(i, i + 1)}>
                  <Icono nombre="chevron" className="h-4 w-4" />
                </button>
                <button type="button" className="btn-ghost min-h-[36px] px-2 text-peligro hover:text-peligro" disabled={ocupado}
                  aria-label={`Quitar «${img.nombreArchivo}»`} onClick={() => quitar(img)}>
                  <Icono nombre="basura" className="h-4 w-4" />
                </button>
              </div>
            )}
          </li>
        ))}
        {editable && libres > 0 && (
          <li>
            <button type="button" disabled={ocupado} onClick={() => entrada.current?.click()}
              className="flex aspect-square w-full flex-col items-center justify-center gap-2 rounded-md border border-dashed border-borde text-sm text-tenue transition-colors hover:border-marca hover:text-texto disabled:opacity-60">
              <Icono nombre="subir" className="h-6 w-6" />
              {subir.isPending ? 'Subiendo…' : 'Agregar imagen'}
            </button>
          </li>
        )}
      </ul>
      {editable && (
        <input ref={entrada} type="file" accept={TIPOS_IMAGEN.join(',')} multiple={libres > 1} className="sr-only"
          aria-label="Elegir imágenes" tabIndex={-1} onChange={(e) => elegir(e.target.files)} />
      )}
      {!editable && ordenadas.length === 0 && <p className="text-sm text-tenue">Sin imágenes.</p>}
      {dialogo}
    </section>
  )
}

function Miniatura({ productoId, imagen, principal }: { productoId: number; imagen: ImagenProducto; principal: boolean }) {
  const url = useUrlImagen(productoId, imagen.id)
  return (
    <div className="relative aspect-square">
      {url
        ? <img src={url} alt={imagen.nombreArchivo} className="h-full w-full object-cover" />
        : <div className="flex h-full items-center justify-center text-tenue"><Icono nombre="imagen" className="h-6 w-6" /></div>}
      {principal && (
        <span className="absolute left-1.5 top-1.5 rounded bg-marca px-1.5 py-0.5 text-[11px] font-semibold text-sobre-marca">
          Principal
        </span>
      )}
    </div>
  )
}

/** Miniatura de la imagen principal para el listado. */
export function ImagenPrincipal({ productoId, imagenId }: { productoId: number; imagenId: number | null }) {
  const url = useUrlImagen(productoId, imagenId)
  return (
    <div className="flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded border border-borde bg-panel-2 text-tenue">
      {url ? <img src={url} alt="" className="h-full w-full object-cover" /> : <Icono nombre="imagen" className="h-4 w-4" />}
    </div>
  )
}
