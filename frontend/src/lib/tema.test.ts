import { aplicarTema, elegirTema, temaActual } from './tema'

function sistema(oscuro: boolean) {
  vi.stubGlobal('matchMedia', vi.fn(() => ({ matches: oscuro, addEventListener: vi.fn(), removeEventListener: vi.fn() })))
}

describe('tema', () => {
  beforeEach(() => {
    localStorage.clear()
    document.documentElement.classList.remove('dark')
  })
  afterEach(() => vi.unstubAllGlobals())

  it('sin preferencia guardada sigue al sistema', () => {
    sistema(true)
    expect(temaActual()).toBe('oscuro')
    sistema(false)
    expect(temaActual()).toBe('claro')
  })

  it('al elegir Claro se guarda y quita la clase dark de <html>', () => {
    sistema(true)
    aplicarTema('oscuro')
    expect(document.documentElement).toHaveClass('dark')
    elegirTema('claro')
    expect(localStorage.getItem('tema')).toBe('claro')
    expect(document.documentElement).not.toHaveClass('dark')
    expect(temaActual()).toBe('claro')
  })

  it('al elegir Oscuro se guarda y pone la clase dark', () => {
    sistema(false)
    elegirTema('oscuro')
    expect(localStorage.getItem('tema')).toBe('oscuro')
    expect(document.documentElement).toHaveClass('dark')
  })
})
