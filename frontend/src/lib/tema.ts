import { useCallback, useSyncExternalStore } from 'react'

/**
 * Tema claro u oscuro. Sin elección guardada sigue al sistema operativo; al elegir, se guarda en el
 * navegador. index.html aplica el tema guardado antes de cargar React para que no parpadee.
 */
export type Tema = 'claro' | 'oscuro'

const CLAVE = 'tema'
const consulta = () => window.matchMedia('(prefers-color-scheme: dark)')
const avisos = new Set<() => void>()

export function temaGuardado(): Tema | null {
  try {
    const t = localStorage.getItem(CLAVE)
    return t === 'claro' || t === 'oscuro' ? t : null
  } catch {
    return null
  }
}

export function temaDelSistema(): Tema {
  return consulta().matches ? 'oscuro' : 'claro'
}

export function temaActual(): Tema {
  return temaGuardado() ?? temaDelSistema()
}

export function aplicarTema(t: Tema) {
  document.documentElement.classList.toggle('dark', t === 'oscuro')
}

export function elegirTema(t: Tema) {
  try { localStorage.setItem(CLAVE, t) } catch { /* sin almacenamiento: dura hasta recargar */ }
  aplicarTema(t)
  avisos.forEach((f) => f())
}

function suscribir(aviso: () => void) {
  avisos.add(aviso)
  // Si el usuario no eligió, seguimos los cambios del sistema (p. ej. modo noche automático).
  const alCambiarSistema = () => { if (!temaGuardado()) { aplicarTema(temaDelSistema()); aviso() } }
  const mq = consulta()
  mq.addEventListener?.('change', alCambiarSistema)
  return () => {
    avisos.delete(aviso)
    mq.removeEventListener?.('change', alCambiarSistema)
  }
}

export function useTema(): [Tema, (t: Tema) => void] {
  const tema = useSyncExternalStore(suscribir, temaActual)
  return [tema, useCallback((t: Tema) => elegirTema(t), [])]
}
