import { NavLink, Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { nombreRol } from '../lib/types'
import { Icono } from './Icono'

interface Item { a: string; texto: string; icono: string; pronto?: boolean }

const MODULOS: Item[] = [
  { a: '/', texto: 'Inicio', icono: 'inicio' },
  { a: '/ventas', texto: 'Ventas', icono: 'ventas', pronto: true },
  { a: '/compras', texto: 'Compras', icono: 'compras', pronto: true },
  { a: '/inventario', texto: 'Inventario', icono: 'inventario', pronto: true },
  { a: '/maestros', texto: 'Clientes y productos', icono: 'maestros', pronto: true },
  { a: '/tesoreria', texto: 'Cobros y pagos', icono: 'tesoreria', pronto: true },
  { a: '/informes', texto: 'Informes', icono: 'informes', pronto: true },
]

const ADMINISTRACION: Item[] = [
  { a: '/empresas', texto: 'Empresas', icono: 'empresas' },
  { a: '/usuarios', texto: 'Usuarios', icono: 'usuarios' },
]

function Enlace({ item }: { item: Item }) {
  return (
    <NavLink
      to={item.a}
      end={item.a === '/'}
      className={({ isActive }) =>
        `group relative flex min-h-[40px] shrink-0 items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors ${
          isActive ? 'bg-panel-2 text-texto' : 'text-tenue hover:bg-panel-2/60 hover:text-texto'
        }`}
    >
      {({ isActive }) => (
        <>
          {isActive && <span className="absolute inset-y-2 left-0 hidden w-0.5 rounded-full bg-marca md:block" aria-hidden="true" />}
          <Icono nombre={item.icono} className={`h-[18px] w-[18px] ${isActive ? 'text-marca' : ''}`} />
          <span className="whitespace-nowrap">{item.texto}</span>
          {item.pronto && <span className="ml-auto hidden rounded border border-borde px-1.5 text-[11px] text-tenue md:inline">Pronto</span>}
        </>
      )}
    </NavLink>
  )
}

function Iniciales({ nombre }: { nombre: string }) {
  const ini = nombre.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]?.toUpperCase()).join('')
  return (
    <span className="grid h-9 w-9 shrink-0 place-items-center rounded-full border border-borde bg-panel-2 text-sm font-semibold text-texto">
      {ini}
    </span>
  )
}

export function Layout() {
  const { usuario, empresas, empresa, esAdmin, cambiarEmpresa, logout } = useAuth()
  const loc = useLocation()

  // Quien entra con una contraseña puesta por otra persona debe cambiarla antes de seguir.
  if (usuario?.debeCambiarClave && loc.pathname !== '/perfil') return <Navigate to="/perfil" replace />

  return (
    <div className="min-h-screen md:grid md:grid-cols-[256px_minmax(0,1fr)]">
      {/* Barra lateral (en móvil, franja superior con navegación horizontal) */}
      <aside className="border-b border-borde bg-panel md:sticky md:top-0 md:flex md:h-screen md:flex-col md:border-b-0 md:border-r">
        <div className="flex items-center gap-3 px-5 py-4 md:py-5">
          <span className="grid h-8 w-8 place-items-center rounded-md bg-marca text-sm font-bold text-[#04140d]">F</span>
          <span className="text-base font-semibold tracking-tight">Facturación</span>
        </div>

        <nav aria-label="Principal" className="px-3 pb-3 md:flex-1 md:overflow-y-auto">
          <div className="flex gap-1 overflow-x-auto md:flex-col md:overflow-visible">
            {MODULOS.map((i) => <Enlace key={i.a} item={i} />)}
            {esAdmin && (
              <>
                <p className="mt-6 hidden px-3 pb-2 text-xs font-medium text-tenue md:block">Administración</p>
                <span className="mx-1 w-px shrink-0 bg-borde md:hidden" aria-hidden="true" />
                {ADMINISTRACION.map((i) => <Enlace key={i.a} item={i} />)}
              </>
            )}
          </div>
        </nav>

        <div className="hidden border-t border-borde p-3 md:block">
          <NavLink to="/perfil" className="flex items-center gap-3 rounded-md px-2 py-2 hover:bg-panel-2">
            <Iniciales nombre={usuario?.nombre ?? '?'} />
            <span className="min-w-0">
              <span className="block truncate text-sm font-medium">{usuario?.nombre}</span>
              <span className="block truncate text-xs text-tenue">{usuario?.email}</span>
            </span>
          </NavLink>
          <button type="button" className="btn-ghost mt-1 w-full justify-start px-2" onClick={() => logout()}>
            <Icono nombre="salir" className="h-[18px] w-[18px]" /> Cerrar sesión
          </button>
        </div>
      </aside>

      <div className="min-w-0">
        {/* Barra superior: empresa activa y rol */}
        <header className="sticky top-0 z-10 border-b border-borde bg-fondo/85 backdrop-blur">
          <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 md:px-8">
            {empresas.length > 0 ? (
              <label className="flex min-w-0 items-center gap-3">
                <span className="text-sm text-tenue">Empresa</span>
                <select
                  className="campo min-h-[40px] w-auto min-w-0 max-w-[340px] py-1.5"
                  value={empresa?.id ?? ''}
                  onChange={(e) => cambiarEmpresa(Number(e.target.value))}
                  aria-label="Empresa activa"
                >
                  {empresas.map((e) => <option key={e.id} value={e.id}>{e.nombreComercial || e.razonSocial}</option>)}
                </select>
                {empresa && <span className="hidden text-sm tabular-nums text-tenue lg:inline">RUC {empresa.ruc}</span>}
              </label>
            ) : <span className="text-sm text-tenue">Sin empresas asignadas</span>}

            <div className="flex items-center gap-3">
              <span className="rounded-full border border-borde px-2.5 py-1 text-xs text-tenue">
                {usuario?.superadmin ? 'Superadministrador' : empresa ? nombreRol(empresa.rol) : 'Sin rol'}
              </span>
              <NavLink to="/perfil" className="md:hidden" aria-label="Mi perfil"><Iniciales nombre={usuario?.nombre ?? '?'} /></NavLink>
              <button type="button" className="btn-ghost px-3 md:hidden" onClick={() => logout()} aria-label="Cerrar sesión">
                <Icono nombre="salir" />
              </button>
            </div>
          </div>
        </header>

        <main className="mx-auto max-w-[1240px] px-4 py-8 md:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
