import { useEffect, useState } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { useTema } from '../lib/tema'
import type { Grupo } from '../navegacion'
import { Icono } from './Icono'

const CLAVE_ABIERTOS = 'sidebar.abiertos'

function leerAbiertos(): string[] {
  try {
    const v = JSON.parse(localStorage.getItem(CLAVE_ABIERTOS) ?? '[]')
    return Array.isArray(v) ? v : []
  } catch {
    return []
  }
}

const grupoDe = (grupos: Grupo[], ruta: string) =>
  grupos.find((g) => g.opciones.some((o) => o.pagina && (o.ruta === '/' ? ruta === '/' : ruta.startsWith(o.ruta))))?.id

/**
 * Barra lateral con todas las opciones, agrupadas. `contraido` (solo escritorio): solo iconos; al pulsar
 * un grupo se expande la barra. En móvil se muestra como panel sobre el contenido (`movil`).
 */
export function Sidebar({ grupos, contraido, onContraer, movil, onCerrar }: {
  grupos: Grupo[]
  contraido: boolean
  onContraer: (v: boolean) => void
  movil: boolean
  onCerrar: () => void
}) {
  const { usuario, logout } = useAuth()
  const { pathname } = useLocation()
  const [abiertos, setAbiertosEstado] = useState<string[]>(leerAbiertos)
  const actual = grupoDe(grupos, pathname)
  const compacto = contraido && !movil

  // Cada cambio se guarda al momento, para recordarlo en la siguiente visita.
  const setAbiertos = (cambio: (a: string[]) => string[]) => setAbiertosEstado((a) => {
    const nuevo = cambio(a)
    if (nuevo !== a) {
      try { localStorage.setItem(CLAVE_ABIERTOS, JSON.stringify(nuevo)) } catch { /* solo se pierde la preferencia */ }
    }
    return nuevo
  })

  // Al entrar en una opción, su grupo se abre.
  useEffect(() => {
    if (actual) setAbiertos((a) => (a.includes(actual) ? a : [...a, actual]))
  }, [actual])

  const alternar = (id: string) => {
    if (compacto) {
      onContraer(false)
      setAbiertos((a) => (a.includes(id) ? a : [...a, id]))
      return
    }
    setAbiertos((a) => (a.includes(id) ? a.filter((x) => x !== id) : [...a, id]))
  }

  return (
    <div className="flex h-full flex-col">
      <div className={`flex items-center gap-3 py-4 ${compacto ? 'justify-center px-2' : 'px-5'}`}>
        <span className="grid h-8 w-8 shrink-0 place-items-center rounded-md bg-marca text-sm font-bold text-sobre-marca">F</span>
        {!compacto && <span className="text-base font-semibold tracking-tight">Facturación</span>}
        {movil && (
          <button type="button" className="btn-ghost ml-auto px-2" onClick={onCerrar} aria-label="Cerrar menú">
            <Icono nombre="cerrar" />
          </button>
        )}
      </div>

      <nav aria-label="Principal" className="flex-1 overflow-y-auto px-2 pb-3">
        <ul className="space-y-0.5">
          {grupos.map((g) => {
            const unico = g.opciones.length === 1 && g.opciones[0].pagina ? g.opciones[0] : null
            const abierto = abiertos.includes(g.id) && !compacto
            const activo = actual === g.id
            const base = `group relative flex min-h-[40px] w-full items-center gap-3 rounded-md py-2 text-sm font-medium transition-colors ${
              compacto ? 'justify-center px-2' : 'px-3'}`
            const color = activo ? 'text-texto' : 'text-tenue hover:bg-panel-2/60 hover:text-texto'
            const icono = <Icono nombre={g.icono} className={`h-[18px] w-[18px] shrink-0 ${activo ? 'text-marca' : ''}`} />
            if (unico) {
              return (
                <li key={g.id}>
                  <NavLink to={unico.ruta} end title={compacto ? g.texto : undefined} onClick={movil ? onCerrar : undefined}
                    className={({ isActive }) => `${base} ${isActive ? 'bg-panel-2 text-texto' : color}`}>
                    {icono}
                    {compacto ? <span className="sr-only">{g.texto}</span> : <span className="truncate">{g.texto}</span>}
                  </NavLink>
                </li>
              )
            }
            return (
              <li key={g.id}>
                <button type="button" className={`${base} ${color}`} aria-expanded={abierto}
                  aria-controls={`grupo-${g.id}`} title={compacto ? g.texto : undefined} onClick={() => alternar(g.id)}>
                  {icono}
                  {compacto ? <span className="sr-only">{g.texto}</span> : (
                    <>
                      <span className="truncate">{g.texto}</span>
                      <Icono nombre="chevron" className={`ml-auto h-4 w-4 transition-transform ${abierto ? 'rotate-90' : ''}`} />
                    </>
                  )}
                </button>
                {abierto && (
                  <ul id={`grupo-${g.id}`} className="mb-1 ml-[21px] mt-0.5 space-y-0.5 border-l border-borde pl-2">
                    {g.opciones.map((o) => (
                      <li key={o.ruta}>
                        {o.pagina ? (
                          <NavLink to={o.ruta} onClick={movil ? onCerrar : undefined}
                            className={({ isActive }) => `relative flex min-h-[36px] items-center rounded-md px-3 py-1.5 text-sm transition-colors ${
                              isActive ? 'bg-panel-2 font-medium text-texto' : 'text-tenue hover:bg-panel-2/60 hover:text-texto'}`}>
                            {({ isActive }) => (
                              <>
                                {isActive && <span className="absolute -left-[9px] inset-y-1.5 w-0.5 rounded-full bg-marca" aria-hidden="true" />}
                                {o.texto}
                              </>
                            )}
                          </NavLink>
                        ) : (
                          <span className="flex min-h-[36px] items-center gap-2 px-3 py-1.5 text-sm text-tenue/80" aria-disabled="true">
                            <span className="truncate">{o.texto}</span>
                            <span className="ml-auto shrink-0 whitespace-nowrap rounded border border-borde px-1.5 text-[11px]"
                              title={`Llega en la fase ${o.fase}`}>
                              Próximamente
                            </span>
                          </span>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            )
          })}
        </ul>
      </nav>

      <div className="space-y-1 border-t border-borde p-2">
        <SelectorTema compacto={compacto} />
        <NavLink to="/perfil" title={compacto ? 'Mi perfil' : undefined} onClick={movil ? onCerrar : undefined}
          className={({ isActive }) => `flex min-h-[44px] items-center gap-3 rounded-md px-2 py-1.5 hover:bg-panel-2 ${
            compacto ? 'justify-center' : ''} ${isActive ? 'bg-panel-2' : ''}`}>
          <Iniciales nombre={usuario?.nombre ?? '?'} />
          {compacto ? <span className="sr-only">Mi perfil</span> : (
            <span className="min-w-0">
              <span className="block truncate text-sm font-medium">{usuario?.nombre}</span>
              <span className="block truncate text-xs text-tenue">Mi perfil</span>
            </span>
          )}
        </NavLink>
        <button type="button" className={`btn-ghost w-full ${compacto ? 'px-2' : 'justify-start px-2'}`}
          title={compacto ? 'Cerrar sesión' : undefined} onClick={() => logout()}>
          <Icono nombre="salir" className="h-[18px] w-[18px]" />
          {compacto ? <span className="sr-only">Cerrar sesión</span> : 'Cerrar sesión'}
        </button>
        {!movil && (
          <button type="button" className={`btn-ghost w-full ${compacto ? 'px-2' : 'justify-start px-2'}`}
            aria-label={contraido ? 'Expandir menú' : 'Contraer menú'} title={contraido ? 'Expandir menú' : undefined}
            onClick={() => onContraer(!contraido)}>
            <Icono nombre={contraido ? 'expandir' : 'contraer'} className="h-[18px] w-[18px]" />
            {!compacto && 'Contraer menú'}
          </button>
        )}
      </div>
    </div>
  )
}

/** Claro u oscuro. Sin elección, sigue al sistema operativo. */
function SelectorTema({ compacto }: { compacto: boolean }) {
  const [tema, elegir] = useTema()
  if (compacto) {
    const otro = tema === 'oscuro' ? 'claro' : 'oscuro'
    return (
      <button type="button" className="btn-ghost w-full px-2" onClick={() => elegir(otro)}
        aria-label={`Cambiar a tema ${otro}`} title={`Tema ${otro}`}>
        <Icono nombre={tema === 'oscuro' ? 'sol' : 'luna'} className="h-[18px] w-[18px]" />
      </button>
    )
  }
  return (
    <div role="radiogroup" aria-label="Tema" className="grid grid-cols-2 gap-1 rounded-md bg-panel-2 p-1">
      {(['claro', 'oscuro'] as const).map((t) => (
        <button key={t} type="button" role="radio" aria-checked={tema === t} onClick={() => elegir(t)}
          className={`flex min-h-[34px] items-center justify-center gap-1.5 rounded text-sm font-medium transition-colors ${
            tema === t ? 'bg-panel text-texto shadow-panel' : 'text-tenue hover:text-texto'}`}>
          <Icono nombre={t === 'claro' ? 'sol' : 'luna'} className="h-4 w-4" />
          {t === 'claro' ? 'Claro' : 'Oscuro'}
        </button>
      ))}
    </div>
  )
}

export function Iniciales({ nombre }: { nombre: string }) {
  const ini = nombre.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]?.toUpperCase()).join('')
  return (
    <span className="grid h-9 w-9 shrink-0 place-items-center rounded-full border border-borde bg-panel-2 text-sm font-semibold text-texto">
      {ini}
    </span>
  )
}
