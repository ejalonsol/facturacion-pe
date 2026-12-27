import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'

/**
 * Campo de búsqueda con lista de resultados del servidor (combobox accesible): se escribe, se elige con
 * el ratón o con ↑ ↓ Enter, y Escape cierra. Al elegir, el texto muestra lo elegido.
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

  // Un clic fuera cierra la lista y deja el texto de lo elegido.
  useEffect(() => {
    if (!abierto) return
    const fuera = (e: MouseEvent) => {
      if (!caja.current?.contains(e.target as Node)) {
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
      {abierto && (
        <ul id={lista} role="listbox"
          className="absolute z-30 mt-1 max-h-72 w-full overflow-y-auto rounded-md border border-borde bg-panel py-1 shadow-panel">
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
        </ul>
      )}
    </div>
  )
}
