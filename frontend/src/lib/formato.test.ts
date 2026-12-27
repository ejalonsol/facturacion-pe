import { fechaLocal, formatoSoles, hoyIso } from './formato'

describe('formato', () => {
  it('muestra fechas como día/mes/año sin correr el día', () => {
    expect(fechaLocal('2026-01-05')).toBe('05/01/2026')
  })
  it('hoy en formato ISO local', () => {
    expect(hoyIso(new Date(2026, 11, 3, 23, 59))).toBe('2026-12-03')
  })
  it('soles con dos decimales', () => {
    expect(formatoSoles(1234.5)).toMatch(/1,234\.50/)
  })
})
