import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { onSesionCaducada, renovarSesion, setAccessToken, setEmpresaActivaApi } from '../lib/api'
import { cerrarSesion, iniciarSesion, sesionActual } from '../features/auth/api'
import type { EmpresaAcceso, Rol, Sesion, UsuarioSesion } from '../lib/types'

const CLAVE_EMPRESA = 'empresaActiva'

interface AuthState {
  estado: 'cargando' | 'anonimo' | 'autenticado'
  usuario: UsuarioSesion | null
  empresas: EmpresaAcceso[]
  empresa: EmpresaAcceso | null
  /** Superadministrador o ADMIN de la empresa activa. */
  esAdmin: boolean
  /**
   * Tiene alguno de esos roles en la empresa activa. El superadministrador y el ADMIN siempre cumplen.
   * Solo decide qué se muestra: los permisos los comprueba el backend.
   */
  puede: (...roles: Rol[]) => boolean
  login: (email: string, password: string) => Promise<void>
  logout: () => Promise<void>
  cambiarEmpresa: (id: number) => void
  /** Vuelve a pedir usuario y empresas (tras crear una empresa o cambiar la contraseña). */
  recargar: () => Promise<void>
}

const Ctx = createContext<AuthState | null>(null)

function leerEmpresaGuardada(): number | null {
  try {
    const v = localStorage.getItem(CLAVE_EMPRESA)
    return v ? Number(v) : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient()
  const [estado, setEstado] = useState<AuthState['estado']>('cargando')
  const [usuario, setUsuario] = useState<UsuarioSesion | null>(null)
  const [empresas, setEmpresas] = useState<EmpresaAcceso[]>([])
  const [empresaId, setEmpresaId] = useState<number | null>(null)

  const elegirEmpresa = useCallback((id: number | null) => {
    setEmpresaId(id)
    setEmpresaActivaApi(id)
    try {
      if (id == null) localStorage.removeItem(CLAVE_EMPRESA)
      else localStorage.setItem(CLAVE_EMPRESA, String(id))
    } catch { /* sin almacenamiento: solo se pierde la preferencia */ }
  }, [])

  const aplicar = useCallback((s: Sesion) => {
    if (s.accessToken) setAccessToken(s.accessToken)
    setUsuario(s.usuario)
    setEmpresas(s.empresas)
    const guardada = leerEmpresaGuardada()
    const actual = s.empresas.find((e) => e.id === guardada) ?? s.empresas[0] ?? null
    elegirEmpresa(actual?.id ?? null)
    setEstado('autenticado')
  }, [elegirEmpresa])

  const limpiar = useCallback(() => {
    setAccessToken(null)
    setEmpresaActivaApi(null)
    setUsuario(null)
    setEmpresas([])
    setEmpresaId(null)
    setEstado('anonimo')
    qc.clear()
  }, [qc])

  // Al abrir la aplicación se intenta recuperar la sesión con la cookie de refresh.
  useEffect(() => {
    onSesionCaducada(limpiar)
    renovarSesion().then((s) => (s ? aplicar(s) : setEstado('anonimo')))
  }, [aplicar, limpiar])

  const login = useCallback(async (email: string, password: string) => {
    const s = await iniciarSesion(email, password)
    aplicar(s)
  }, [aplicar])

  const logout = useCallback(async () => {
    try { await cerrarSesion() } finally { limpiar() }
  }, [limpiar])

  const recargar = useCallback(async () => {
    const s = await sesionActual()
    aplicar(s)
  }, [aplicar])

  const cambiarEmpresa = useCallback((id: number) => {
    elegirEmpresa(id)
    qc.clear() // los datos en caché eran de la otra empresa
  }, [elegirEmpresa, qc])

  const empresa = empresas.find((e) => e.id === empresaId) ?? null
  const valor = useMemo<AuthState>(() => {
    const esAdmin = !!usuario?.superadmin || empresa?.rol === 'ADMIN'
    return {
      estado, usuario, empresas, empresa, esAdmin,
      puede: (...roles: Rol[]) => esAdmin || (!!empresa && roles.includes(empresa.rol)),
      login, logout, cambiarEmpresa, recargar,
    }
  }, [estado, usuario, empresas, empresa, login, logout, cambiarEmpresa, recargar])

  return <Ctx.Provider value={valor}>{children}</Ctx.Provider>
}

export function useAuth() {
  const c = useContext(Ctx)
  if (!c) throw new Error('useAuth fuera de AuthProvider')
  return c
}
