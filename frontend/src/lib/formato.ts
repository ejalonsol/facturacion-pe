/** Formatos de fecha y dinero para Perú. Las fechas de la API llegan como 'AAAA-MM-DD'. */

const soles = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN', minimumFractionDigits: 2 })

export const formatoSoles = (n: number) => soles.format(n)

/** '2026-12-26' → '26/12/2026', sin pasar por Date para no correr el día por la zona horaria. */
export function fechaLocal(iso: string) {
  const [a, m, d] = iso.slice(0, 10).split('-')
  return `${d}/${m}/${a}`
}

/** Fecha de hoy en la zona del navegador, en formato 'AAAA-MM-DD'. */
export function hoyIso(ahora = new Date()) {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${ahora.getFullYear()}-${p(ahora.getMonth() + 1)}-${p(ahora.getDate())}`
}

const numero = (decimales: number) =>
  new Intl.NumberFormat('es-PE', { minimumFractionDigits: decimales, maximumFractionDigits: decimales })
const n2 = numero(2)
const dolares = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'USD', minimumFractionDigits: 2 })

/** Importe en la moneda del comprobante ('PEN' o 'USD'). */
export const formatoMoneda = (n: number, moneda: string) => (moneda === 'USD' ? dolares : soles).format(n)

/** Cantidades: hasta 4 decimales, sin ceros de relleno. */
export const formatoCantidad = (n: number) =>
  new Intl.NumberFormat('es-PE', { maximumFractionDigits: 4 }).format(n)

/** Costos unitarios: entre 2 y 6 decimales. */
export const formatoCosto = (n: number) =>
  new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 6 }).format(n)

export const formatoNumero = (n: number) => n2.format(n)

/** '2026-11' → 'noviembre de 2026'. */
export function nombreMes(aaaaMm: string) {
  const [a, m] = aaaaMm.split('-').map(Number)
  return new Intl.DateTimeFormat('es-PE', { month: 'long', year: 'numeric', timeZone: 'UTC' })
    .format(new Date(Date.UTC(a, m - 1, 1)))
}

/** Primer día del mes de una fecha 'AAAA-MM-DD'. */
export const inicioDeMes = (iso: string) => `${iso.slice(0, 7)}-01`
