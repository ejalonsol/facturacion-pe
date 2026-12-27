import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { Layout } from './components/Layout'
import { Cargando } from './components/ui'
import { LoginPage } from './features/auth/LoginPage'
import { PerfilPage } from './features/auth/PerfilPage'
import { navegacionVisible, rutasDisponibles } from './navegacion'

export function App() {
  const { estado, esAdmin, empresa } = useAuth()

  if (estado === 'cargando') return <Cargando texto="Abriendo…" />
  if (estado === 'anonimo') {
    return (
      <Routes>
        <Route path="*" element={<LoginPage />} />
      </Routes>
    )
  }

  // El router solo tiene las pantallas que el rol puede ver; otra ruta lleva al inicio.
  const grupos = navegacionVisible(esAdmin, empresa?.rol ?? null)
  return (
    <Routes>
      <Route element={<Layout grupos={grupos} />}>
        {rutasDisponibles(grupos).map((o) => (
          <Route key={o.ruta} path={o.ruta} element={o.pagina} />
        ))}
        <Route path="perfil" element={<PerfilPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
