import { useState, type ComponentProps, type ReactNode } from 'react'
import { TablaPaginada } from './TablaPaginada'
import { Encabezado, Modal } from './ui'

/**
 * Pantalla de un maestro: encabezado, tabla paginada con búsqueda y un modal para crear o editar.
 * Si el rol no puede editar, la tabla es solo de consulta y no aparece el botón de alta.
 */
export function PaginaMaestro<T extends { id: number }>({
  titulo, descripcion, nombre, nueva = false, puedeEditar, tabla, formulario, acciones, modalAncho,
}: {
  titulo: string
  descripcion: string
  /** Nombre en singular y minúsculas, para el título del modal: «Nuevo cliente», «Editar cliente». */
  nombre: string
  /** El nombre es femenino: «Nueva categoría». */
  nueva?: boolean
  puedeEditar: boolean
  tabla: Omit<ComponentProps<typeof TablaPaginada<T>>, 'onFila'>
  formulario: (registro: T | null, cerrar: () => void) => ReactNode
  /** Botones adicionales del encabezado (por ejemplo, importar). */
  acciones?: ReactNode
  modalAncho?: string
}) {
  const [editando, setEditando] = useState<T | null | 'nuevo'>(null)
  const cerrar = () => setEditando(null)
  const alta = `${nueva ? 'Nueva' : 'Nuevo'} ${nombre}`

  return (
    <>
      <Encabezado
        titulo={titulo}
        descripcion={descripcion}
        accion={puedeEditar ? (
          <div className="flex flex-wrap gap-2">
            {acciones}
            <button type="button" className="btn-pri" onClick={() => setEditando('nuevo')}>+ {alta}</button>
          </div>
        ) : undefined}
      />
      <TablaPaginada<T> {...tabla} onFila={puedeEditar ? (r) => setEditando(r) : undefined} />
      <Modal abierto={editando !== null} titulo={editando === 'nuevo' ? alta : `Editar ${nombre}`} onCerrar={cerrar}
        ancho={modalAncho}>
        {editando !== null && (
          <div key={editando === 'nuevo' ? 'nuevo' : editando.id}>
            {formulario(editando === 'nuevo' ? null : editando, cerrar)}
          </div>
        )}
      </Modal>
    </>
  )
}
