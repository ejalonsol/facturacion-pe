import { Navigate, Route, Routes } from 'react-router-dom'
import type { ReactNode } from 'react'
import { useAuth } from './auth/AuthContext'
import { Layout } from './components/Layout'
import { Cargando } from './components/ui'
import { LoginPage } from './features/auth/LoginPage'
import { PerfilPage } from './features/auth/PerfilPage'
import { InicioPage } from './features/inicio/InicioPage'
import { EmpresasPage } from './features/empresas/EmpresasPage'
import { UsuariosPage } from './features/usuarios/UsuariosPage'
import { ProximamentePage } from './features/ProximamentePage'

const PRONTO: { ruta: string; titulo: string; descripcion: string }[] = [
  { ruta: 'ventas', titulo: 'Ventas', descripcion: 'Facturas, boletas, notas de crédito y débito, cotizaciones, PDF y envío por email (fase 3).' },
  { ruta: 'compras', titulo: 'Compras', descripcion: 'Registro de comprobantes de proveedores con entrada a almacén (fase 4).' },
  { ruta: 'inventario', titulo: 'Inventario', descripcion: 'Stock por almacén, ajustes, transferencias, kardex valorizado y valorización a costo promedio (fase 4).' },
  { ruta: 'maestros', titulo: 'Clientes y productos', descripcion: 'Clientes, proveedores, productos, categorías, almacenes y series (fase 2).' },
  { ruta: 'tesoreria', titulo: 'Cobros y pagos', descripcion: 'Cuentas por cobrar y por pagar, cobros y pagos parciales (fase 5).' },
  { ruta: 'informes', titulo: 'Informes', descripcion: 'Dashboard, Registro de Ventas y de Compras, exportación a Excel (fase 5).' },
]

function SoloAdmin({ children }: { children: ReactNode }) {
  const { esAdmin } = useAuth()
  return esAdmin ? <>{children}</> : <Navigate to="/" replace />
}

export function App() {
  const { estado } = useAuth()

  if (estado === 'cargando') return <Cargando texto="Abriendo…" />
  if (estado === 'anonimo') {
    return (
      <Routes>
        <Route path="*" element={<LoginPage />} />
      </Routes>
    )
  }

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<InicioPage />} />
        <Route path="perfil" element={<PerfilPage />} />
        <Route path="empresas" element={<SoloAdmin><EmpresasPage /></SoloAdmin>} />
        <Route path="usuarios" element={<SoloAdmin><UsuariosPage /></SoloAdmin>} />
        {PRONTO.map((p) => (
          <Route key={p.ruta} path={p.ruta} element={<ProximamentePage titulo={p.titulo} descripcion={p.descripcion} />} />
        ))}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
