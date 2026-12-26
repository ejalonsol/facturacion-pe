package pe.facturacion.common.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Objects;

/** Value object: un RUC siempre válido (11 dígitos, prefijo y dígito verificador). */
@Embeddable
public class Ruc {

    @Column(name = "ruc", nullable = false, length = 11, columnDefinition = "char(11)")
    private String numero;

    protected Ruc() {}

    private Ruc(String numero) {
        this.numero = numero;
    }

    public static Ruc de(String valor) {
        String v = valor == null ? null : valor.trim();
        if (!DocumentoValidator.rucValido(v)) throw new ReglaNegocioException("El RUC no es válido");
        return new Ruc(v);
    }

    public String numero() { return numero; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ruc r && Objects.equals(numero, r.numero);
    }

    @Override
    public int hashCode() { return Objects.hashCode(numero); }

    @Override
    public String toString() { return numero; }
}
