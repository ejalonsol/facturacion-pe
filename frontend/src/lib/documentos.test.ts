import { dniValido, rucValido } from './documentos'

describe('rucValido', () => {
  it.each(['20131312955', '20100070970'])('acepta %s', (ruc) => {
    expect(rucValido(ruc)).toBe(true)
  })

  it.each(['20131312956', '2013131295', '30131312955', 'abcdefghijk', ''])('rechaza "%s"', (ruc) => {
    expect(rucValido(ruc)).toBe(false)
  })
})

describe('dniValido', () => {
  it('exige 8 dígitos', () => {
    expect(dniValido('12345678')).toBe(true)
    expect(dniValido('1234567')).toBe(false)
  })
})
