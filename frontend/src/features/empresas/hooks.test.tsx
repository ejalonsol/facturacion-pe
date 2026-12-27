import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Empresa } from '../../lib/types'
import { useGuardarEmpresa } from './hooks'

const empresa: Empresa = {
  id: 7, ruc: '20131312955', razonSocial: 'Andina SAC', nombreComercial: null, direccion: null,
  ubigeo: null, email: null, telefono: null, cuentaDetracciones: null, margenVenta: 40, diasEmisionAtrasada: 3, tieneLogo: false, activo: true, creadoEn: '2026-01-01T00:00:00', version: 3,
}

function envoltorio() {
  const qc = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  return ({ children }: { children: ReactNode }) => <QueryClientProvider client={qc}>{children}</QueryClientProvider>
}

function respuesta(status: number, cuerpo: unknown) {
  return Promise.resolve(new Response(JSON.stringify(cuerpo), { status }))
}

describe('useGuardarEmpresa', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('edita enviando la versión que se leyó', async () => {
    const llamada = vi.fn(() => respuesta(200, { ...empresa, version: 4 }))
    vi.stubGlobal('fetch', llamada)
    const { result } = renderHook(() => useGuardarEmpresa(empresa), { wrapper: envoltorio() })

    const guardada = await result.current.mutateAsync({ ruc: empresa.ruc, razonSocial: 'Andina Nueva SAC', activo: true })

    expect(guardada.version).toBe(4)
    const [url, init] = llamada.mock.calls[0] as unknown as [string, RequestInit]
    expect(url).toBe('/api/empresas/7')
    expect(init.method).toBe('PUT')
    expect(JSON.parse(init.body as string)).toMatchObject({ razonSocial: 'Andina Nueva SAC', version: 3 })
  })

  it('muestra el conflicto cuando otra persona editó antes', async () => {
    vi.stubGlobal('fetch', vi.fn(() => respuesta(409, { status: 409, mensaje: 'Otra persona modificó este registro' })))
    const { result } = renderHook(() => useGuardarEmpresa(empresa), { wrapper: envoltorio() })

    result.current.mutate({ ruc: empresa.ruc, razonSocial: 'X', activo: true })

    await waitFor(() => expect(result.current.isError).toBe(true))
    expect(result.current.error?.message).toContain('Otra persona')
  })

  it('crea sin versión cuando no hay empresa', async () => {
    const llamada = vi.fn(() => respuesta(201, empresa))
    vi.stubGlobal('fetch', llamada)
    const { result } = renderHook(() => useGuardarEmpresa(null), { wrapper: envoltorio() })

    await result.current.mutateAsync({ ruc: empresa.ruc, razonSocial: 'Andina SAC', activo: true })

    const [url, init] = llamada.mock.calls[0] as unknown as [string, RequestInit]
    expect(url).toBe('/api/empresas')
    expect(init.method).toBe('POST')
    expect(JSON.parse(init.body as string).version).toBeUndefined()
  })
})
