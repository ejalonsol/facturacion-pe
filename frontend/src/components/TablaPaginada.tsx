import { useEffect, useState, type ReactNode } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { Pagina } from '../lib/types'
import { Aviso, Cargando } from './ui'

export interface Columna<T> {
  titulo: string
  celda: (fila: T) => ReactNode
  className?: string
}

/**
 * Tabla con búsqueda (con retardo) y paginación del lado del servidor.
 * `cargar` recibe el texto de búsqueda y la página, y devuelve una Pagina<T>.
 */
export function TablaPaginada<T extends { id: number }>({ clave, cargar, columnas, placeholder, onFila, vacio, filtros, sinBusqueda }: {
  /** Clave de caché; incluye los filtros que use `cargar` para que cambiarlos vuelva a pedir los datos. */
  clave: string | readonly unknown[]
  cargar: (q: string, page: number) => Promise<Pagina<T>>
  columnas: Columna<T>[]
  placeholder?: string
  onFila?: (fila: T) => void
  vacio?: ReactNode
  /** Controles junto al buscador (por ejemplo, un selector de categoría). */
  filtros?: ReactNode
  /** Sin caja de búsqueda (el listado no admite texto, como el tipo de cambio). */
  sinBusqueda?: boolean
}) {
  const [texto, setTexto] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)

  useEffect(() => {
    const t = setTimeout(() => { setQ(texto.trim()); setPage(0) }, 300)
    return () => clearTimeout(t)
  }, [texto])

  const { data, isLoading, error, isFetching } = useQuery({
    queryKey: [...(typeof clave === 'string' ? [clave] : clave), q, page],
    queryFn: () => cargar(q, page),
    placeholderData: keepPreviousData,
  })

  return (
    <div className="tarjeta overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-borde p-3">
        <div className="flex min-w-0 flex-1 flex-wrap items-center gap-3">
          {!sinBusqueda && (
            <input
              type="search"
              className="campo max-w-sm"
              placeholder={placeholder ?? 'Buscar…'}
              aria-label="Buscar"
              value={texto}
              onChange={(e) => setTexto(e.target.value)}
            />
          )}
          {filtros}
        </div>
        {data && <span className="px-1 text-sm text-tenue">{data.totalElements} registro{data.totalElements === 1 ? '' : 's'}</span>}
      </div>

      {error ? <div className="p-4"><Aviso>{(error as Error).message}</Aviso></div>
        : isLoading ? <Cargando />
        : !data || data.content.length === 0 ? (
          <div className="px-6 py-14 text-center text-tenue">
            {q ? 'Nada coincide con la búsqueda.' : vacio ?? 'Aún no hay registros.'}
          </div>
        ) : (
          <>
            <div className={`overflow-x-auto transition-opacity ${isFetching ? 'opacity-60' : ''}`}>
              <table className="tabla">
                <thead>
                  <tr>{columnas.map((c) => <th key={c.titulo} className={c.className}>{c.titulo}</th>)}</tr>
                </thead>
                <tbody>
                  {data.content.map((fila) => (
                    <tr
                      key={fila.id}
                      className={onFila ? 'cursor-pointer hover:bg-panel-2/70 focus-visible:bg-panel-2 focus-visible:outline-none' : undefined}
                      onClick={onFila ? () => onFila(fila) : undefined}
                      onKeyDown={onFila ? (e) => { if (e.key === 'Enter') onFila(fila) } : undefined}
                      tabIndex={onFila ? 0 : undefined}
                    >
                      {columnas.map((c) => <td key={c.titulo} className={c.className}>{c.celda(fila)}</td>)}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {data.totalPages > 1 && (
              <div className="flex flex-wrap items-center justify-end gap-2 border-t border-borde px-3 py-2 text-sm text-tenue">
                <button type="button" className="btn-ghost" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Anterior</button>
                <span className="tabular-nums">Página {page + 1} de {data.totalPages}</span>
                <button type="button" className="btn-ghost" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>Siguiente</button>
              </div>
            )}
          </>
        )}
    </div>
  )
}
