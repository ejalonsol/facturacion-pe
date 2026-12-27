/** Lado máximo con que se suben las imágenes de producto; el servidor no genera miniaturas. */
export const LADO_MAXIMO = 1600
export const TAMANO_MAXIMO = 2 * 1024 * 1024
export const TIPOS_IMAGEN = ['image/jpeg', 'image/png', 'image/webp']

/**
 * Reduce la imagen en el navegador a LADO_MAXIMO px antes de subirla. Si ya es pequeña la deja igual.
 * Un PNG se queda en PNG (puede tener transparencia); el resto se guarda como JPEG o WebP de calidad 0,85.
 */
export async function reducirImagen(archivo: File): Promise<Blob> {
  if (typeof createImageBitmap !== 'function') return archivo
  const bitmap = await createImageBitmap(archivo)
  try {
    const escala = Math.min(1, LADO_MAXIMO / Math.max(bitmap.width, bitmap.height))
    if (escala === 1 && archivo.size <= TAMANO_MAXIMO) return archivo
    const lienzo = document.createElement('canvas')
    lienzo.width = Math.round(bitmap.width * escala)
    lienzo.height = Math.round(bitmap.height * escala)
    lienzo.getContext('2d')!.drawImage(bitmap, 0, 0, lienzo.width, lienzo.height)
    const tipo = archivo.type === 'image/png' || archivo.type === 'image/webp' ? archivo.type : 'image/jpeg'
    const blob = await new Promise<Blob | null>((ok) => lienzo.toBlob(ok, tipo, 0.85))
    return blob && blob.size < archivo.size ? blob : archivo
  } finally {
    bitmap.close()
  }
}
