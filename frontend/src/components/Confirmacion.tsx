import { useCallback, useRef, useState, type ReactNode } from 'react'
import { Modal } from './ui'

export interface OpcionesConfirmacion {
  titulo: string
  mensaje: ReactNode
  /** Texto del botón que confirma, por ejemplo «Eliminar». */
  confirmar: string
  cancelar?: string
  /** La acción borra o no se deshace: el botón va en rojo. */
  peligro?: boolean
}

/**
 * Reemplazo de `window.confirm` con el diálogo de la aplicación.
 * `confirmar(opciones)` devuelve una promesa: true si se aceptó; false si se canceló o se cerró (Escape incluido).
 * El componente que la usa debe renderizar `dialogo`.
 */
export function useConfirmacion() {
  const [opciones, setOpciones] = useState<OpcionesConfirmacion | null>(null)
  const resolver = useRef<(si: boolean) => void>()

  const responder = useCallback((si: boolean) => {
    resolver.current?.(si)
    resolver.current = undefined
    setOpciones(null)
  }, [])

  const confirmar = useCallback((o: OpcionesConfirmacion) => {
    resolver.current?.(false)
    setOpciones(o)
    return new Promise<boolean>((r) => { resolver.current = r })
  }, [])

  const dialogo = (
    <Modal abierto={opciones != null} titulo={opciones?.titulo ?? ''} onCerrar={() => responder(false)} ancho="w-[min(440px,94vw)]">
      {opciones && (
        <div className="space-y-5">
          <div className="text-sm text-texto">{opciones.mensaje}</div>
          <div className="flex flex-wrap justify-end gap-2">
            <button type="button" className="btn-sec" autoFocus onClick={() => responder(false)}>{opciones.cancelar ?? 'Cancelar'}</button>
            <button type="button" className={opciones.peligro ? 'btn-pri bg-peligro hover:bg-peligro/90' : 'btn-pri'}
              onClick={() => responder(true)}>{opciones.confirmar}</button>
          </div>
        </div>
      )}
    </Modal>
  )

  return { confirmar, dialogo }
}
