package pe.facturacion.terceros.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.DocumentoIdentidad;

@Entity
@Table(name = "proveedor")
public class Proveedor extends Tercero {

    protected Proveedor() {}

    public static Proveedor registrar(DocumentoIdentidad documento, DatosTercero datos) {
        return new Proveedor(documento, datos);
    }

    private Proveedor(DocumentoIdentidad documento, DatosTercero datos) {
        super(documento, datos);
    }
}
