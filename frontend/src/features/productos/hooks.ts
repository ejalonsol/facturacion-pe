import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Producto } from '../../lib/types'
import { CLAVE_CATEGORIAS } from '../categorias/hooks'
import {
  actualizarProducto, catalogosProducto, crearProducto, descargarImagen, eliminarImagen, importarProductos,
  obtenerProducto, ordenarImagenes, subirImagen, type ProductoEntrada,
} from './api'

export const CLAVE_PRODUCTOS = 'productos'
const claveProducto = (id: number) => [CLAVE_PRODUCTOS, 'detalle', id] as const

export const useCatalogosProducto = () =>
  useQuery({ queryKey: ['catalogos-producto'], queryFn: catalogosProducto, staleTime: Infinity })

export const useProducto = (id: number | null) =>
  useQuery({ queryKey: claveProducto(id ?? 0), queryFn: () => obtenerProducto(id!), enabled: id != null })

/** Tras cualquier cambio: la ficha queda con la respuesta del servidor y los listados se vuelven a pedir. */
function useAlGuardar() {
  const qc = useQueryClient()
  return (p?: Producto) => {
    if (p) qc.setQueryData(claveProducto(p.id), p)
    return qc.invalidateQueries({ queryKey: [CLAVE_PRODUCTOS] })
  }
}

export function useGuardarProducto(producto: Producto | null) {
  const alGuardar = useAlGuardar()
  return useMutation({
    mutationFn: (d: ProductoEntrada) =>
      producto ? actualizarProducto(producto.id, { ...d, version: producto.version }) : crearProducto(d),
    onSuccess: alGuardar,
  })
}

export function useImagenesProducto(productoId: number) {
  const alGuardar = useAlGuardar()
  const recargar = () => alGuardar()
  return {
    subir: useMutation({
      mutationFn: ({ archivo, nombre }: { archivo: Blob; nombre: string }) => subirImagen(productoId, archivo, nombre),
      onSettled: recargar,
    }),
    ordenar: useMutation({ mutationFn: (ids: number[]) => ordenarImagenes(productoId, ids), onSuccess: alGuardar }),
    eliminar: useMutation({ mutationFn: (imagenId: number) => eliminarImagen(productoId, imagenId), onSuccess: recargar }),
  }
}

/**
 * URL local (blob:) de una imagen de producto. La imagen se descarga una vez por id (el contenido de un id
 * no cambia) y la URL se libera al desmontar.
 */
export function useUrlImagen(productoId: number, imagenId: number | null) {
  const { data } = useQuery({
    queryKey: ['imagen-producto', imagenId],
    queryFn: () => descargarImagen(productoId, imagenId!),
    enabled: imagenId != null,
    staleTime: Infinity,
    gcTime: 10 * 60_000,
  })
  const [url, setUrl] = useState<string | null>(null)
  useEffect(() => {
    if (!data) return setUrl(null)
    const u = URL.createObjectURL(data)
    setUrl(u)
    return () => URL.revokeObjectURL(u)
  }, [data])
  return url
}

export function useImportarProductos() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ csv, actualizar }: { csv: File; actualizar: boolean }) => importarProductos(csv, actualizar),
    onSuccess: (r) => {
      if (r.importados > 0) {
        qc.invalidateQueries({ queryKey: [CLAVE_PRODUCTOS] })
        qc.invalidateQueries({ queryKey: [CLAVE_CATEGORIAS] })
      }
    },
  })
}
