/**
 * Los mismos cálculos que hace el servidor al registrar una compra, para mostrarlos mientras se escribe.
 * El servidor recalcula todo: esto solo es la vista previa.
 */

/**
 * Redondeo a céntimos, mitad hacia arriba (como RoundingMode.HALF_UP para importes positivos).
 * Antes de redondear se quita el error de la coma flotante: 3 × 1,255 da 3,7649999… y debe dar 3,77,
 * como en el servidor, que calcula en decimal exacto.
 */
export const redondear2 = (n: number) => Math.round(Number((n * 100).toPrecision(15))) / 100

export const AFECTACION_GRAVADA = '10'

export interface LineaCalculo {
  cantidad: number
  /** Con IGV, en la moneda del comprobante. */
  precioUnitario: number
  afectacion: string
}

/** En una factura, el IGV de un producto gravado da crédito fiscal y no es costo. En una boleta, sí lo es. */
export function importesLinea(l: LineaCalculo, daCreditoFiscal: boolean, tasaIgv: number) {
  const importe = redondear2(l.cantidad * l.precioUnitario)
  const base = daCreditoFiscal && l.afectacion === AFECTACION_GRAVADA ? redondear2(importe / (1 + tasaIgv)) : importe
  return { importe, base, igv: redondear2(importe - base) }
}

/** Precio de venta propuesto, con IGV y en soles: precio de compra con IGV × (1 + margen ÷ 100). */
export function precioPropuesto(precioUnitario: number, tipoCambio: number, margen: number) {
  return redondear2(precioUnitario * tipoCambio * (1 + margen / 100))
}

export function totales(lineas: LineaCalculo[], daCreditoFiscal: boolean, tasaIgv: number) {
  return lineas.reduce(
    (t, l) => {
      const i = importesLinea(l, daCreditoFiscal, tasaIgv)
      return { base: redondear2(t.base + i.base), igv: redondear2(t.igv + i.igv), total: redondear2(t.total + i.importe) }
    },
    { base: 0, igv: 0, total: 0 },
  )
}

/** Solo la factura (01) da crédito fiscal. */
export const daCreditoFiscal = (tipoComprobante: string) => tipoComprobante === '01'
