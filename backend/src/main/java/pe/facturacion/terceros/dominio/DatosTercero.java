package pe.facturacion.terceros.dominio;

import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Locale;

/** Datos de contacto de un cliente o proveedor, normalizados. */
public record DatosTercero(String nombre, String direccion, String email, String telefono) {

    public DatosTercero {
        nombre = Textos.obligatorio(nombre, "El nombre o razón social es obligatorio");
        if (nombre.length() > 200) throw new ReglaNegocioException("El nombre tiene como máximo 200 caracteres");
        direccion = Textos.limpio(direccion);
        email = Textos.limpio(email);
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
            if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new ReglaNegocioException("El email no es válido");
        }
        telefono = Textos.limpio(telefono);
    }
}
