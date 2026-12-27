import { api } from '../../lib/api'
import type { CatalogosProducto, ImagenProducto, Pagina, Producto, ProductoFila, ResultadoImportacion } from '../../lib/types'

export interface ProductoEntrada {
  codigo: string
  descripcion: string
  categoriaId: number | null
  unidad: string
  afectacion: string
  controlaStock: boolean
  stockMinimo: number | null
  detraccion: string | null
  activo: boolean
  version?: number
}

const conArchivo = (archivo: Blob, nombre: string) => {
  const f = new FormData()
  f.append('archivo', archivo, nombre)
  return f
}

export const listarProductos = (q: string, page: number, categoriaId: number | null, size = 20) =>
  api<Pagina<ProductoFila>>('/productos', { query: { q, page, size, categoriaId: categoriaId ?? undefined } })

export const obtenerProducto = (id: number) => api<Producto>(`/productos/${id}`)
export const catalogosProducto = () => api<CatalogosProducto>('/productos/catalogos')
export const crearProducto = (d: ProductoEntrada) => api<Producto>('/productos', { method: 'POST', body: d })
export const actualizarProducto = (id: number, d: ProductoEntrada) =>
  api<Producto>(`/productos/${id}`, { method: 'PUT', body: d })

export const subirImagen = (productoId: number, archivo: Blob, nombre: string) =>
  api<ImagenProducto>(`/productos/${productoId}/imagenes`, { method: 'POST', archivo: conArchivo(archivo, nombre) })

/** La imagen pide el token, así que no puede ir en un <img src> directo: se descarga y se muestra como blob. */
export const descargarImagen = (productoId: number, imagenId: number) =>
  api<Blob>(`/productos/${productoId}/imagenes/${imagenId}`, { respuesta: 'blob' })

export const ordenarImagenes = (productoId: number, ids: number[]) =>
  api<Producto>(`/productos/${productoId}/imagenes/orden`, { method: 'PUT', body: { ids } })

export const eliminarImagen = (productoId: number, imagenId: number) =>
  api<void>(`/productos/${productoId}/imagenes/${imagenId}`, { method: 'DELETE' })

export const validarImportacion = (csv: File) =>
  api<ResultadoImportacion>('/productos/importacion/validar', { method: 'POST', archivo: conArchivo(csv, csv.name) })

export const importarProductos = (csv: File, actualizarExistentes: boolean) =>
  api<ResultadoImportacion>('/productos/importacion', {
    method: 'POST', archivo: conArchivo(csv, csv.name), query: { actualizarExistentes },
  })
