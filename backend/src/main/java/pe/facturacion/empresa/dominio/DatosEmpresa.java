package pe.facturacion.empresa.dominio;

import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

/** Datos editables de una empresa, ya normalizados: los vacíos quedan en null. */
public record DatosEmpresa(String razonSocial, String nombreComercial, String direccion,
                           String ubigeo, String email, String telefono) {

    public DatosEmpresa {
        razonSocial = Textos.obligatorio(razonSocial, "La razón social es obligatoria");
        nombreComercial = Textos.limpio(nombreComercial);
        direccion = Textos.limpio(direccion);
        ubigeo = Textos.limpio(ubigeo);
        email = Textos.limpio(email);
        telefono = Textos.limpio(telefono);
        if (ubigeo != null && !ubigeo.matches("\\d{6}")) {
            throw new ReglaNegocioException("El ubigeo tiene 6 dígitos");
        }
    }
}
