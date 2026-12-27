package pe.facturacion.inventario.dominio;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Entrada o salida de stock. Se guarda como E o S. */
public enum Sentido {
    ENTRADA, SALIDA;

    @Converter(autoApply = true)
    public static class Conversor implements AttributeConverter<Sentido, String> {
        @Override public String convertToDatabaseColumn(Sentido s) { return s == null ? null : s.name().substring(0, 1); }
        @Override public Sentido convertToEntityAttribute(String c) {
            return c == null ? null : "E".equals(c) ? ENTRADA : SALIDA;
        }
    }
}
