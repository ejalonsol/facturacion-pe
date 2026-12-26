package pe.facturacion.common.dominio;

import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Locale;

/** Normalización de textos que llegan de los formularios. */
public final class Textos {

    private Textos() {}

    /** Quita espacios en los extremos; una cadena vacía se guarda como null. */
    public static String limpio(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Como {@link #limpio} pero obligatorio: falla con el mensaje indicado si viene vacío. */
    public static String obligatorio(String s, String mensaje) {
        String v = limpio(s);
        if (v == null) throw new ReglaNegocioException(mensaje);
        return v;
    }

    /** Patrón LIKE en minúsculas para buscar, o null si no hay texto. */
    public static String patronBusqueda(String q) {
        String v = limpio(q);
        return v == null ? null : "%" + v.toLowerCase(Locale.ROOT) + "%";
    }
}
