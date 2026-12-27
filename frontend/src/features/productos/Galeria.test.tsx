import { render, screen } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ImagenProducto } from '../../lib/types'
import { Galeria } from './Galeria'

const img = (id: number, orden: number): ImagenProducto =>
  ({ id, orden, nombreArchivo: `foto${id}.jpg`, tipoMime: 'image/jpeg', tamanoBytes: 100, sha256: 'x' })

function montar(imagenes: ImagenProducto[], editable = true) {
  vi.stubGlobal('fetch', vi.fn(async () => new Response(new Blob(['x']), { status: 200 })))
  URL.createObjectURL ??= () => 'blob:x'
  URL.revokeObjectURL ??= () => {}
  render(
    <QueryClientProvider client={new QueryClient()}>
      <Galeria productoId={7} imagenes={imagenes} editable={editable} />
    </QueryClientProvider>,
  )
}

afterEach(() => vi.unstubAllGlobals())

describe('Galeria', () => {
  it('con menos de 3 imágenes permite agregar y marca la principal', () => {
    montar([img(2, 2), img(1, 1)])
    expect(screen.getByText('2 de 3 · opcionales · JPEG, PNG o WebP')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Agregar imagen/ })).toBeInTheDocument()
    // Ordenadas por orden: la 1 primero, con la etiqueta Principal y sin botón para hacerla principal.
    const quitar = screen.getAllByRole('button', { name: /Quitar/ })
    expect(quitar[0]).toHaveAccessibleName('Quitar «foto1.jpg»')
    expect(screen.getAllByText('Principal')).toHaveLength(2) // etiqueta de la 1 y botón de la 2
    expect(screen.getByRole('button', { name: 'Mover «foto1.jpg» a la izquierda' })).toBeDisabled()
  })

  it('con 3 imágenes no ofrece agregar más', () => {
    montar([img(1, 1), img(2, 2), img(3, 3)])
    expect(screen.queryByRole('button', { name: /Agregar imagen/ })).not.toBeInTheDocument()
    expect(screen.getByText(/3 de 3/)).toBeInTheDocument()
  })

  it('sin permiso solo muestra las imágenes', () => {
    montar([img(1, 1)], false)
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })
})
