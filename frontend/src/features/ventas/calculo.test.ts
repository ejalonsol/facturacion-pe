import { describe, expect, it } from 'vitest'
import { detraccionPrevia, importesVenta, repartirCuotas, sumarDias, totalesVenta } from './calculo'

const tasas = [
  { codigo: '022', descripcion: 'Otros servicios empresariales', porcentaje: 12, umbral: 700 },
  { codigo: '027', descripcion: 'Transporte de carga', porcentaje: 4, umbral: 400 },
]

describe('cálculo de ventas (igual que el servidor)', () => {
  it('el cliente paga el precio con IGV que ve', () => {
    expect(importesVenta({ cantidad: 2, precioUnitario: 8.26, afectacion: '10' }, 0.18)).toEqual({ valorVenta: 14, igv: 2.52, importe: 16.52 })
    expect(importesVenta({ cantidad: 3, precioUnitario: 1.255, afectacion: '20' }, 0.18)).toEqual({ valorVenta: 3.77, igv: 0, importe: 3.77 })
  })

  it('tres líneas de 0,10 suman como las líneas redondeadas', () => {
    const l = { cantidad: 1, precioUnitario: 0.1, afectacion: '10' }
    expect(totalesVenta([l, l, l], 0.18)).toEqual({ operaciones: { '10': 0.24 }, igv: 0.06, total: 0.3 })
  })

  it('separa las operaciones por afectación', () => {
    const t = totalesVenta([
      { cantidad: 1, precioUnitario: 11.8, afectacion: '10' }, { cantidad: 1, precioUnitario: 10, afectacion: '20' },
    ], 0.18)
    expect(t).toEqual({ operaciones: { '10': 10, '20': 10 }, igv: 1.8, total: 21.8 })
  })

  it('detracción sobre el umbral, sin céntimos y en soles', () => {
    expect(detraccionPrevia(['022'], 1180, 1, tasas)).toMatchObject({ monto: 142, neto: 1038 })
    expect(detraccionPrevia(['022'], 700, 1, tasas)).toBeNull()
    expect(detraccionPrevia(['027', null], 500, 1, tasas)).toMatchObject({ monto: 20 })
    expect(detraccionPrevia(['022'], 1000, 3.75, tasas)).toMatchObject({ monto: 450, neto: 880 })
    expect(detraccionPrevia(['022', '027'], 5000, 1, tasas)).toBe('varios')
    expect(detraccionPrevia([null], 5000, 1, tasas)).toBeNull()
  })

  it('reparte cuotas y suma días sin zona horaria', () => {
    expect(repartirCuotas(100, 3)).toEqual([33.33, 33.33, 33.34])
    expect(repartirCuotas(100, 0)).toEqual([])
    expect(sumarDias('2026-12-15', 30)).toBe('2027-01-14')
    expect(sumarDias('2026-03-01', -1)).toBe('2026-02-28')
  })
})
