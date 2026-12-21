import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api, onSesionCaducada, renovarSesion, setAccessToken, setEmpresaActivaApi } from '../lib/api'
import type { EmpresaAcceso, Sesion, UsuarioSesion } from '../lib/types'

const CLAVE_EMPRESA = 'empresaActiva'

interface AuthState {
  estado: 'cargando' | 'anonimo' | 'autenticado'
  usuario: UsuarioSesion | null
  empresas: EmpresaAcceso[]
  empresa: EmpresaAcceso | null
  /** Superadministrador o ADMIN de la empresa activa. */
  esAdmin: boolean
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
    const s = await api<Sesion>('/auth/login', { method: 'POST', body: { email, password } })
    aplicar(s)
  }, [aplicar])

  const logout = useCallback(async () => {
    try { await api('/auth/logout', { method: 'POST' }) } finally { limpiar() }
  }, [limpiar])

  const recargar = useCallback(async () => {
    const s = await api<Sesion>('/auth/me')
    aplicar(s)
  }, [aplicar])

  const cambiarEmpresa = useCallback((id: number) => {
    elegirEmpresa(id)
    qc.clear() // los datos en caché eran de la otra empresa
  }, [elegirEmpresa, qc])

  const empresa = empresas.find((e) => e.id === empresaId) ?? null
  const valor = useMemo<AuthState>(() => ({
    estado, usuario, empresas, empresa,
    esAdmin: !!usuario?.superadmin || empresa?.rol === 'ADMIN',
    login, logout, cambiarEmpresa, recargar,
  }), [estado, usuario, empresas, empresa, login, logout, cambiarEmpresa, recargar])

  return <Ctx.Provider value={valor}>{children}</Ctx.Provider>
}

export function useAuth() {
  const c = useContext(Ctx)
  if (!c) throw new Error('useAuth fuera de AuthProvider')
  return c
}
