import { describe, expect, it } from 'vitest'
import { importesLinea, precioPropuesto, redondear2, totales } from './calculo'

describe('cálculo de la compra', () => {
  it('separa el IGV de una factura gravada', () => {
    expect(importesLinea({ cantidad: 10, precioUnitario: 5.9, afectacion: '10' }, true, 0.18))
      .toEqual({ importe: 59, base: 50, igv: 9 })
  })

  it('en boleta o sin gravar, todo es base', () => {
    expect(importesLinea({ cantidad: 2, precioUnitario: 1.18, afectacion: '10' }, false, 0.18).igv).toBe(0)
    expect(importesLinea({ cantidad: 1, precioUnitario: 10, afectacion: '20' }, true, 0.18).igv).toBe(0)
  })

  it('propone el precio con el margen de la empresa', () => {
    expect(precioPropuesto(118, 1, 40)).toBe(165.2)
    expect(precioPropuesto(5.9, 1, 40)).toBe(8.26)
    expect(precioPropuesto(1.18, 3.8, 40)).toBe(6.28)
  })

  it('suma las líneas ya redondeadas', () => {
    const l = { cantidad: 1, precioUnitario: 0.1, afectacion: '10' }
    expect(totales([l, l, l], true, 0.18)).toEqual({ base: 0.24, igv: 0.06, total: 0.3 })
    expect(redondear2(1.005)).toBe(1.01)
  })
})
