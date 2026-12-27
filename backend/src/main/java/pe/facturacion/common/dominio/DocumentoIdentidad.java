package pe.facturacion.common.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Locale;
import java.util.Objects;

/** Value object: tipo y número de documento de identidad, siempre coherentes entre sí. */
@Embeddable
public class DocumentoIdentidad {

    @Column(name = "tipo_documento", nullable = false, length = 1, columnDefinition = "char(1)")
    private TipoDocumento tipo;

    @Column(name = "numero_documento", nullable = false, length = 15)
    private String numero;

    protected DocumentoIdentidad() {}

    private DocumentoIdentidad(TipoDocumento tipo, String numero) {
        this.tipo = tipo;
        this.numero = numero;
    }

    public static DocumentoIdentidad de(TipoDocumento tipo, String numero) {
        if (tipo == null) throw new ReglaNegocioException("Indica el tipo de documento");
        String n = numero == null ? null : numero.trim().toUpperCase(Locale.ROOT);
        if (!tipo.valido(n)) throw new ReglaNegocioException(tipo.error());
        return new DocumentoIdentidad(tipo, n);
    }

    public TipoDocumento tipo() { return tipo; }
    public String numero() { return numero; }
    public boolean esRuc() { return tipo == TipoDocumento.RUC; }

    @Override
    public boolean equals(Object o) {
        return o instanceof DocumentoIdentidad d && tipo == d.tipo && Objects.equals(numero, d.numero);
    }

    @Override
    public int hashCode() { return Objects.hash(tipo, numero); }

    @Override
    public String toString() { return tipo.descripcion() + " " + numero; }
}
