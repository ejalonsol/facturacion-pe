package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.error.ReglaNegocioException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Acepta solo JPEG, PNG o WebP de hasta 2 MB. El tipo se decide por la firma de los bytes,
 * no por la extensión ni por lo que diga el navegador: un PDF renombrado a .jpg se rechaza.
 */
public final class ValidadorImagen {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    private ValidadorImagen() {}

    public static ImagenValidada validar(String nombreArchivo, byte[] contenido) {
        if (contenido == null || contenido.length == 0) throw new ReglaNegocioException("La imagen está vacía");
        if (contenido.length > MAX_BYTES) throw new ReglaNegocioException("La imagen supera los 2 MB");
        String tipo = tipoPorFirma(contenido);
        if (tipo == null) throw new ReglaNegocioException("Solo se aceptan imágenes JPEG, PNG o WebP");
        return new ImagenValidada(nombreLimpio(nombreArchivo), tipo, contenido, sha256(contenido));
    }

    static String tipoPorFirma(byte[] b) {
        if (empieza(b, 0, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        if (empieza(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return "image/png";
        if (empieza(b, 0, 'R', 'I', 'F', 'F') && empieza(b, 8, 'W', 'E', 'B', 'P')) return "image/webp";
        return null;
    }

    private static boolean empieza(byte[] b, int desde, int... firma) {
        if (b.length < desde + firma.length) return false;
        for (int i = 0; i < firma.length; i++) if ((b[desde + i] & 0xFF) != firma[i]) return false;
        return true;
    }

    /** Sin rutas ni caracteres de control, y como máximo 200 caracteres. */
    private static String nombreLimpio(String nombre) {
        String n = nombre == null ? "" : nombre.replaceAll(".*[/\\\\]", "").replaceAll("\\p{Cntrl}", "").trim();
        if (n.isEmpty()) n = "imagen";
        return n.length() > 200 ? n.substring(n.length() - 200) : n;
    }

    private static String sha256(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
