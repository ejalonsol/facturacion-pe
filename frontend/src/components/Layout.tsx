import { useEffect, useRef, useState } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { nombreRol } from '../lib/types'
import type { Grupo } from '../navegacion'
import { Icono } from './Icono'
import { Sidebar } from './Sidebar'

const CLAVE_CONTRAIDO = 'sidebar.contraido'
const CLAVE_OCULTO = 'sidebar.oculto'

const leer = (clave: string) => {
  try { return localStorage.getItem(clave) === '1' } catch { return false }
}
const guardar = (clave: string, v: boolean) => {
  try { localStorage.setItem(clave, v ? '1' : '0') } catch { /* solo se pierde la preferencia */ }
}

export function Layout({ grupos }: { grupos: Grupo[] }) {
  const { usuario, empresas, empresa, cambiarEmpresa } = useAuth()
  const loc = useLocation()
  const [contraido, setContraido] = useState(() => leer(CLAVE_CONTRAIDO))
  // En escritorio, la hamburguesa de la barra superior oculta o muestra el sidebar entero.
  const [oculto, setOculto] = useState(() => leer(CLAVE_OCULTO))
  const [menuMovil, setMenuMovil] = useState(false)
  const botonMenu = useRef<HTMLButtonElement>(null)

  const contraer = (v: boolean) => {
    setContraido(v)
    guardar(CLAVE_CONTRAIDO, v)
  }

  const alternarOculto = () => {
    setOculto(!oculto)
    guardar(CLAVE_OCULTO, !oculto)
  }

  const cerrarMenu = () => {
    setMenuMovil(false)
    botonMenu.current?.focus()
  }

  // En móvil, Escape cierra el menú.
  useEffect(() => {
    if (!menuMovil) return
    const alPulsar = (e: KeyboardEvent) => { if (e.key === 'Escape') cerrarMenu() }
    document.addEventListener('keydown', alPulsar)
    return () => document.removeEventListener('keydown', alPulsar)
  }, [menuMovil])

  // Quien entra con una contraseña puesta por otra persona debe cambiarla antes de seguir.
  if (usuario?.debeCambiarClave && loc.pathname !== '/perfil') return <Navigate to="/perfil" replace />

  return (
    <div className={`min-h-screen lg:grid print:block ${oculto ? 'lg:grid-cols-[minmax(0,1fr)]'
      : contraido ? 'lg:grid-cols-[68px_minmax(0,1fr)]' : 'lg:grid-cols-[264px_minmax(0,1fr)]'}`}>
      <aside id="sidebar" className={`hidden border-r border-borde bg-panel lg:sticky lg:top-0 lg:h-screen print:!hidden ${oculto ? '' : 'lg:block'}`}>
        <Sidebar grupos={grupos} contraido={contraido} onContraer={contraer} movil={false} onCerrar={cerrarMenu} />
      </aside>

      {menuMovil && (
        <div className="fixed inset-0 z-30 lg:hidden">
          <div className="absolute inset-0 bg-velo/50" aria-hidden="true" onClick={cerrarMenu} />
          <aside role="dialog" aria-modal="true" aria-label="Menú"
            className="absolute inset-y-0 left-0 w-[min(300px,86vw)] border-r border-borde bg-panel shadow-2xl">
            <Sidebar grupos={grupos} contraido={false} onContraer={contraer} movil onCerrar={cerrarMenu} />
          </aside>
        </div>
      )}

      <div className="min-w-0">
        {/* Barra superior: menú (abre el panel en móvil; oculta o muestra el sidebar en escritorio), empresa activa y rol */}
        <header className="sticky top-0 z-20 border-b border-borde bg-fondo/85 backdrop-blur print:hidden">
          <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 md:px-8">
            <div className="flex min-w-0 items-center gap-3">
              <button ref={botonMenu} type="button" className="btn-ghost px-2 lg:hidden" aria-label="Abrir menú"
                aria-expanded={menuMovil} onClick={() => setMenuMovil(true)}>
                <Icono nombre="menu" />
              </button>
              <button type="button" className="btn-ghost hidden px-2 lg:inline-flex" aria-controls="sidebar"
                aria-label={oculto ? 'Mostrar menú' : 'Ocultar menú'} title={oculto ? 'Mostrar menú' : 'Ocultar menú'}
                aria-expanded={!oculto} onClick={alternarOculto}>
                <Icono nombre="menu" />
              </button>
              {empresas.length > 0 ? (
                <label className="flex min-w-0 items-center gap-3">
                  <span className="hidden text-sm text-tenue sm:inline">Empresa</span>
                  <select
                    className="campo min-h-[40px] w-auto min-w-0 max-w-[340px] py-1.5"
                    value={empresa?.id ?? ''}
                    onChange={(e) => cambiarEmpresa(Number(e.target.value))}
                    aria-label="Empresa activa"
                  >
                    {empresas.map((e) => <option key={e.id} value={e.id}>{e.nombreComercial || e.razonSocial}</option>)}
                  </select>
                  {empresa && <span className="hidden text-sm tabular-nums text-tenue xl:inline">RUC {empresa.ruc}</span>}
                </label>
              ) : <span className="text-sm text-tenue">Sin empresas asignadas</span>}
            </div>
            <span className="rounded-full border border-borde px-2.5 py-1 text-xs text-tenue">
              {usuario?.superadmin ? 'Superadministrador' : empresa ? nombreRol(empresa.rol) : 'Sin rol'}
            </span>
          </div>
        </header>

        <main className="mx-auto max-w-[1240px] px-4 py-8 md:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
