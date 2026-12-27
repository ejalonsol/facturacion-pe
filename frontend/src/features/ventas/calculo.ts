/**
 * Los mismos cálculos que hace el servidor al emitir, para mostrarlos mientras se escribe.
 * El servidor recalcula todo: esto solo es la vista previa.
 *
 * Por línea: importe = round2(cantidad × precio con IGV). En una gravada, el valor es
 * round2(cantidad × precio ÷ (1 + tasa)) y el IGV es la diferencia, así el cliente paga el precio que ve.
 * Los totales son la suma de las líneas ya redondeadas.
 */
import type { TasaDetraccion } from '../../lib/types'
import { AFECTACION_GRAVADA, redondear2 } from '../compras/calculo'

export interface LineaPrevia {
  cantidad: number
  precioUnitario: number
  afectacion: string
}

export function importesVenta(l: LineaPrevia, tasaIgv: number) {
  const importe = redondear2(l.cantidad * l.precioUnitario)
  if (l.afectacion !== AFECTACION_GRAVADA) return { valorVenta: importe, igv: 0, importe }
  const valorVenta = redondear2(l.cantidad * (l.precioUnitario / (1 + tasaIgv)))
  return { valorVenta, igv: redondear2(importe - valorVenta), importe }
}

export interface TotalesPrevios {
  /** Valor de venta por afectación: '10' gravado, '20' exonerado, '30' inafecto, '40' exportación. */
  operaciones: Record<string, number>
  igv: number
  total: number
}

export function totalesVenta(lineas: LineaPrevia[], tasaIgv: number): TotalesPrevios {
  return lineas.reduce<TotalesPrevios>((t, l) => {
    const i = importesVenta(l, tasaIgv)
    return {
      operaciones: { ...t.operaciones, [l.afectacion]: redondear2((t.operaciones[l.afectacion] ?? 0) + i.valorVenta) },
      igv: redondear2(t.igv + i.igv),
      total: redondear2(t.total + i.importe),
    }
  }, { operaciones: {}, igv: 0, total: 0 })
}

/**
 * Detracción de una factura: si tiene un solo código del catálogo 54 y su total en soles supera el umbral,
 * monto = total en soles × porcentaje, sin céntimos. null si no aplica; 'varios' si hay más de un código.
 */
export function detraccionPrevia(codigos: (string | null)[], total: number, tipoCambio: number, tasas: TasaDetraccion[]) {
  const distintos = [...new Set(codigos.filter((c): c is string => c != null))]
  if (distintos.length === 0) return null
  if (distintos.length > 1) return 'varios' as const
  const tasa = tasas.find((t) => t.codigo === distintos[0])
  const enSoles = redondear2(total * tipoCambio)
  if (!tasa || enSoles <= tasa.umbral) return null
  const monto = Math.round(enSoles * tasa.porcentaje / 100)
  return { tasa, monto, neto: redondear2(total - monto / tipoCambio) }
}

/** Reparte un importe en n cuotas iguales; la última absorbe los céntimos. */
export function repartirCuotas(total: number, n: number): number[] {
  if (n < 1) return []
  const parte = Math.floor((total / n) * 100) / 100
  return Array.from({ length: n }, (_, i) => (i === n - 1 ? redondear2(total - parte * (n - 1)) : parte))
}

/** 'AAAA-MM-DD' más n días, sin zona horaria. */
export function sumarDias(iso: string, n: number) {
  const [a, m, d] = iso.split('-').map(Number)
  const f = new Date(Date.UTC(a, m - 1, d + n))
  return f.toISOString().slice(0, 10)
}

/** El navegador abre el PDF en una pestaña nueva (pide el token, así que no puede ir en un enlace directo). */
export async function abrirPdf(descargar: () => Promise<Blob>) {
  const ventana = window.open('', '_blank')
  let blob: Blob
  try {
    blob = await descargar()
  } catch (e) {
    ventana?.close()
    throw e
  }
  const url = URL.createObjectURL(blob)
  if (ventana) ventana.location.href = url
  else window.location.href = url
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
