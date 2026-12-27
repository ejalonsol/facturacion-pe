package pe.facturacion.common.dominio;

import jakarta.persistence.AttributeConverter;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Arrays;

/** Valor de un catálogo de SUNAT: se guarda en la base y viaja por la API con su código oficial. */
public interface CodigoSunat {

    String codigo();

    String descripcion();

    static <E extends Enum<E> & CodigoSunat> E deCodigo(Class<E> tipo, String codigo) {
        return Arrays.stream(tipo.getEnumConstants())
                .filter(e -> e.codigo().equals(codigo))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("Código no válido: " + codigo));
    }

    /** Convertidor JPA que guarda el código SUNAT en lugar del nombre del enum. */
    abstract class Convertidor<E extends Enum<E> & CodigoSunat> implements AttributeConverter<E, String> {

        private final Class<E> tipo;

        protected Convertidor(Class<E> tipo) {
            this.tipo = tipo;
        }

        @Override
        public String convertToDatabaseColumn(E valor) {
            return valor == null ? null : valor.codigo();
        }

        @Override
        public E convertToEntityAttribute(String codigo) {
            return codigo == null ? null : deCodigo(tipo, codigo);
        }
    }
}
