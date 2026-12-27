import { forwardRef, useEffect, useRef, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react'

export function Campo({ etiqueta, error, ayuda, children, htmlFor }: {
  etiqueta: string
  error?: string
  ayuda?: string
  htmlFor?: string
  children: ReactNode
}) {
  return (
    <div>
      <label htmlFor={htmlFor} className="mb-1.5 block text-sm font-medium text-tenue">{etiqueta}</label>
      {children}
      {error ? <p className="mt-1.5 text-sm text-peligro">{error}</p>
        : ayuda ? <p className="mt-1.5 text-sm text-tenue">{ayuda}</p> : null}
    </div>
  )
}

export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement>>(
  function Input({ className = '', ...props }, ref) {
    return <input ref={ref} className={`campo ${className}`} {...props} />
  },
)

export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement>>(
  function Select({ className = '', children, ...props }, ref) {
    return <select ref={ref} className={`campo ${className}`} {...props}>{children}</select>
  },
)

export function Aviso({ tipo = 'error', children }: { tipo?: 'error' | 'ok' | 'info' | 'aviso'; children: ReactNode }) {
  const estilos = {
    error: 'border-peligro/40 bg-peligro-suave text-peligro',
    ok: 'border-marca/40 bg-marca-suave text-marca-fuerte',
    info: 'border-info/30 bg-info-suave text-info',
    aviso: 'border-aviso/40 bg-aviso-suave text-aviso',
  }[tipo]
  return (
    <div role={tipo === 'error' ? 'alert' : 'status'} className={`rounded-md border px-4 py-3 text-sm ${estilos}`}>
      <div className="text-texto/90 [&_a]:text-inherit">{children}</div>
    </div>
  )
}

export function Etiqueta({ children, color = 'gris' }: {
  children: ReactNode
  color?: 'gris' | 'verde' | 'ambar' | 'rojo' | 'azul'
}) {
  const c = {
    gris: 'border-borde bg-panel-2 text-tenue',
    verde: 'border-marca/30 bg-marca-suave text-marca-fuerte',
    ambar: 'border-aviso/30 bg-aviso-suave text-aviso',
    rojo: 'border-peligro/30 bg-peligro-suave text-peligro',
    azul: 'border-info/30 bg-info-suave text-info',
  }[color]
  return (
    <span className={`inline-flex items-center whitespace-nowrap rounded-full border px-2 py-0.5 text-[13px] font-medium ${c}`}>
      {children}
    </span>
  )
}

/** Diálogo modal nativo: Esc cierra, el foco queda dentro. */
export function Modal({ abierto, titulo, onCerrar, children, ancho = 'w-[min(680px,94vw)]' }: {
  abierto: boolean
  titulo: string
  onCerrar: () => void
  children: ReactNode
  /** Clases de ancho del diálogo. */
  ancho?: string
}) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const d = ref.current
    if (!d) return
    if (abierto && !d.open) d.showModal()
    if (!abierto && d.open) d.close()
  }, [abierto])
  return (
    <dialog
      ref={ref}
      onClose={onCerrar}
      className={`${ancho} rounded-xl border border-borde bg-panel p-0 text-texto shadow-2xl backdrop:bg-velo/60 backdrop:backdrop-blur-sm`}
    >
      {abierto && (
        <>
          <div className="flex items-center justify-between gap-4 border-b border-borde px-6 py-4">
            <h2 className="text-lg font-semibold">{titulo}</h2>
            <button type="button" className="btn-ghost -mr-2 px-3 text-xl leading-none" onClick={onCerrar} aria-label="Cerrar">×</button>
          </div>
          <div className="px-6 py-5">{children}</div>
        </>
      )}
    </dialog>
  )
}

export function Cargando({ texto = 'Cargando…' }: { texto?: string }) {
  return (
    <div className="flex items-center justify-center gap-3 py-12 text-tenue" role="status">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-borde border-t-marca motion-reduce:animate-none" />
      {texto}
    </div>
  )
}

export function Encabezado({ titulo, descripcion, accion }: { titulo: string; descripcion?: string; accion?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-borde pb-5">
      <div>
        <h1 className="text-3xl font-semibold tracking-tight">{titulo}</h1>
        {descripcion && <p className="mt-1 text-tenue">{descripcion}</p>}
      </div>
      {accion}
    </div>
  )
}

/** Muestra el error de una petición: en cada campo si el backend lo indica, y un aviso general. */
export function erroresDeApi(e: unknown, marcarCampo: (campo: string, mensaje: string) => void): string {
  const err = e as { message?: string; errores?: Record<string, string> | null }
  for (const [campo, mensaje] of Object.entries(err.errores ?? {})) marcarCampo(campo, mensaje)
  return err.message ?? 'Ocurrió un error'
}

/** Pie de formulario con Cancelar y Guardar. */
export function PieFormulario({ onCancelar, guardando, deshabilitado, texto }: {
  onCancelar?: () => void
  guardando: boolean
  deshabilitado?: boolean
  texto: string
}) {
  return (
    <div className="flex flex-wrap justify-end gap-2 border-t border-borde pt-4">
      {onCancelar && <button type="button" className="btn-sec" onClick={onCancelar}>Cancelar</button>}
      <button type="submit" className="btn-pri" disabled={guardando || deshabilitado}>
        {guardando ? 'Guardando…' : texto}
      </button>
    </div>
  )
}

/** Casilla «Activo» de los formularios de edición. */
export const Casilla = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement> & { texto: string }>(
  function Casilla({ texto, ...props }, ref) {
    return (
      <label className="flex min-h-[44px] items-center gap-3 text-sm">
        <input ref={ref} type="checkbox" className="casilla" {...props} />
        {texto}
      </label>
    )
  },
)

export function EstadoActivo({ activo, femenino = false }: { activo: boolean; femenino?: boolean }) {
  return activo
    ? <Etiqueta color="verde">{femenino ? 'Activa' : 'Activo'}</Etiqueta>
    : <Etiqueta>{femenino ? 'Inactiva' : 'Inactivo'}</Etiqueta>
}

/** Par título–valor dentro de un <dl>. */
export function Dato({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-tenue">{titulo}</dt>
      <dd className="mt-0.5">{children}</dd>
    </div>
  )
}
