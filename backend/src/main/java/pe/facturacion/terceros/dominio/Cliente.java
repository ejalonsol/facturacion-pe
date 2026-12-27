package pe.facturacion.terceros.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.DocumentoIdentidad;

@Entity
@Table(name = "cliente")
public class Cliente extends Tercero {

    protected Cliente() {}

    public static Cliente registrar(DocumentoIdentidad documento, DatosTercero datos) {
        return new Cliente(documento, datos);
    }

    private Cliente(DocumentoIdentidad documento, DatosTercero datos) {
        super(documento, datos);
    }
}
