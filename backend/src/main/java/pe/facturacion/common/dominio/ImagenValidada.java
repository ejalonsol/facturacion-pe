package pe.facturacion.common.dominio;

/** Imagen que ya pasó {@link ValidadorImagen}: tipo detectado por su contenido y huella SHA-256. */
public record ImagenValidada(String nombreArchivo, String tipoMime, byte[] contenido, String sha256) {}
