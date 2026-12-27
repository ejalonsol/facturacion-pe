import { useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { useQuery } from '@tanstack/react-query'

/**
 * Campo de búsqueda con lista de resultados del servidor (combobox accesible): se escribe, se elige con
 * el ratón o con ↑ ↓ Enter, y Escape cierra. Al elegir, el texto muestra lo elegido.
 * La lista se dibuja fuera del flujo (portal, posición fija) para que una tabla con scroll no la recorte.
 */
export function BuscadorRemoto<T>({ id, clave, buscar, texto, detalle, valor, onElegir, placeholder, invalido, autoFocus }: {
  id?: string
  clave: string
  buscar: (q: string) => Promise<T[]>
  texto: (t: T) => string
  detalle?: (t: T) => ReactNode
  valor: T | null
  onElegir: (t: T | null) => void
  placeholder?: string
  invalido?: boolean
  autoFocus?: boolean
}) {
  const lista = useId()
  const [escrito, setEscrito] = useState(valor ? texto(valor) : '')
  const [q, setQ] = useState('')
  const [abierto, setAbierto] = useState(false)
  const [activo, setActivo] = useState(0)
  const caja = useRef<HTMLDivElement>(null)
  const campo = useRef<HTMLInputElement>(null)
  const listaRef = useRef<HTMLUListElement>(null)
  const [pos, setPos] = useState<{ left: number; top: number; width: number } | null>(null)
  // Quien usa el buscador suele pasar una función nueva en cada render; basta la última.
  const textoDe = useRef(texto)
  textoDe.current = texto

  useEffect(() => { setEscrito(valor ? textoDe.current(valor) : '') }, [valor])

  useEffect(() => {
    const t = setTimeout(() => setQ(escrito.trim()), 250)
    return () => clearTimeout(t)
  }, [escrito])

  const { data = [], isFetching } = useQuery({
    queryKey: ['buscador', clave, q],
    queryFn: () => buscar(q),
    enabled: abierto,
    staleTime: 30_000,
  })

  useEffect(() => { setActivo(0) }, [data])

  // Mientras está abierta, la lista sigue al campo si la página o una tabla se desplazan.
  useLayoutEffect(() => {
    if (!abierto) return
    const ubicar = () => {
      const r = campo.current?.getBoundingClientRect()
      if (r) setPos({ left: r.left, top: r.bottom + 4, width: r.width })
    }
    ubicar()
    window.addEventListener('scroll', ubicar, true)
    window.addEventListener('resize', ubicar)
    return () => {
      window.removeEventListener('scroll', ubicar, true)
      window.removeEventListener('resize', ubicar)
    }
  }, [abierto])

  // Un clic fuera cierra la lista y deja el texto de lo elegido.
  useEffect(() => {
    if (!abierto) return
    const fuera = (e: MouseEvent) => {
      const t = e.target as Node
      if (!caja.current?.contains(t) && !listaRef.current?.contains(t)) {
        setAbierto(false)
        setEscrito(valor ? textoDe.current(valor) : '')
      }
    }
    document.addEventListener('mousedown', fuera)
    return () => document.removeEventListener('mousedown', fuera)
  }, [abierto, valor])

  const elegir = (t: T) => {
    onElegir(t)
    setEscrito(texto(t))
    setAbierto(false)
  }

  return (
    <div ref={caja} className="relative">
      <input
        ref={campo}
        id={id}
        type="text"
        role="combobox"
        aria-expanded={abierto}
        aria-controls={lista}
        aria-autocomplete="list"
        aria-invalid={invalido || undefined}
        aria-activedescendant={abierto && data[activo] ? `${lista}-${activo}` : undefined}
        autoComplete="off"
        autoFocus={autoFocus}
        className="campo"
        placeholder={placeholder}
        value={escrito}
        onFocus={() => setAbierto(true)}
        onChange={(e) => {
          setEscrito(e.target.value)
          setAbierto(true)
          if (valor) onElegir(null)
        }}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown') { e.preventDefault(); setAbierto(true); setActivo((a) => Math.min(a + 1, data.length - 1)) }
          else if (e.key === 'ArrowUp') { e.preventDefault(); setActivo((a) => Math.max(a - 1, 0)) }
          else if (e.key === 'Enter' && abierto && data[activo]) { e.preventDefault(); elegir(data[activo]) }
          else if (e.key === 'Escape' && abierto) { e.preventDefault(); e.stopPropagation(); setAbierto(false) }
        }}
      />
      {abierto && pos && createPortal(
        <ul id={lista} ref={listaRef} role="listbox" style={{ left: pos.left, top: pos.top, width: pos.width }}
          className="fixed z-50 max-h-72 overflow-y-auto rounded-md border border-borde bg-panel py-1 text-texto shadow-panel">
          {data.length === 0 ? (
            <li className="px-3 py-2 text-sm text-tenue">{isFetching ? 'Buscando…' : 'Sin resultados'}</li>
          ) : data.map((t, i) => (
            <li
              key={i}
              id={`${lista}-${i}`}
              role="option"
              aria-selected={i === activo}
              className={`cursor-pointer px-3 py-2 text-sm ${i === activo ? 'bg-panel-2' : ''}`}
              onMouseEnter={() => setActivo(i)}
              onMouseDown={(e) => { e.preventDefault(); elegir(t) }}
            >
              <div className="font-medium">{texto(t)}</div>
              {detalle && <div className="text-tenue">{detalle(t)}</div>}
            </li>
          ))}
        </ul>,
        // Dentro del <dialog> abierto, si lo hay: fuera de él la lista quedaría detrás del modal.
        caja.current?.closest('dialog') ?? document.body,
      )}
    </div>
  )
}
