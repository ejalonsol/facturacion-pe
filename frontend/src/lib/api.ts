import type { Sesion } from './types'

/**
 * Cliente HTTP de la API.
 * - El access token vive solo en memoria; el refresh token va en una cookie httpOnly que gestiona el backend.
 * - Cada petición lleva la empresa activa en la cabecera X-Empresa-Id.
 * - Ante un 401 se intenta renovar la sesión una vez y se repite la petición.
 */

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public errores: Record<string, string> | null = null,
  ) {
    super(message)
  }
}

let accessToken: string | null = null
let empresaId: number | null = null
let alCaducar: () => void = () => {}
let renovando: Promise<Sesion | null> | null = null

export const setAccessToken = (t: string | null) => { accessToken = t }
export const setEmpresaActivaApi = (id: number | null) => { empresaId = id }
export const onSesionCaducada = (fn: () => void) => { alCaducar = fn }

/** Renueva la sesión con la cookie. Una sola petición en vuelo aunque la pidan varias a la vez. */
export function renovarSesion(): Promise<Sesion | null> {
  renovando ??= fetch('/api/auth/refresh', { method: 'POST', credentials: 'same-origin' })
    .then(async (r) => {
      if (!r.ok) return null
      const s = (await r.json()) as Sesion
      accessToken = s.accessToken
      return s
    })
    .catch(() => null)
    .finally(() => { renovando = null })
  return renovando
}

type Query = Record<string, string | number | boolean | undefined | null>

interface Opciones {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  body?: unknown
  query?: Query
  /** Envío multipart (imágenes, CSV). El navegador pone el Content-Type con su separador. */
  archivo?: FormData
  /** 'blob' para descargar un archivo binario, como una imagen. */
  respuesta?: 'json' | 'blob'
}

export async function api<T>(ruta: string, opciones: Opciones = {}, reintento = true): Promise<T> {
  const url = new URL('/api' + ruta, window.location.origin)
  for (const [k, v] of Object.entries(opciones.query ?? {})) {
    if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, String(v))
  }
  const headers: Record<string, string> = { Accept: opciones.respuesta === 'blob' ? '*/*' : 'application/json' }
  if (opciones.body !== undefined) headers['Content-Type'] = 'application/json'
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`
  if (empresaId != null) headers['X-Empresa-Id'] = String(empresaId)

  let r: Response
  try {
    r = await fetch(url.pathname + url.search, {
      method: opciones.method ?? 'GET',
      headers,
      body: opciones.archivo ?? (opciones.body !== undefined ? JSON.stringify(opciones.body) : undefined),
      credentials: 'same-origin',
    })
  } catch {
    throw new ApiError(0, 'No se pudo conectar con el servidor. ¿Está arrancado el backend?')
  }

  if (r.status === 401 && reintento && !ruta.startsWith('/auth/')) {
    const s = await renovarSesion()
    if (s) return api<T>(ruta, opciones, false)
    alCaducar()
  }
  if (r.status === 204) return undefined as T
  if (r.ok && opciones.respuesta === 'blob') return (await r.blob()) as T

  const texto = await r.text()
  let datos = null
  try { datos = texto ? JSON.parse(texto) : null } catch { /* respuesta no JSON (p. ej. un proxy) */ }
  if (!r.ok) {
    throw new ApiError(r.status, datos?.mensaje ?? `Error ${r.status}`, datos?.errores ?? null)
  }
  return datos as T
}
