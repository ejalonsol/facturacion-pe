package pe.facturacion.common.dominio;

import jakarta.persistence.Converter;

/** Tipo de documento de identidad (catálogo 06 de SUNAT). */
public enum TipoDocumento implements CodigoSunat {
    DNI("1", "DNI", "\\d{8}", "El DNI tiene 8 dígitos"),
    CARNET_EXTRANJERIA("4", "Carnet de extranjería", "[A-Za-z0-9]{1,12}", "El carnet de extranjería tiene hasta 12 letras o dígitos"),
    RUC("6", "RUC", "\\d{11}", "El RUC no es válido"),
    PASAPORTE("7", "Pasaporte", "[A-Za-z0-9]{1,12}", "El pasaporte tiene hasta 12 letras o dígitos");

    private final String codigo;
    private final String descripcion;
    private final String patron;
    private final String error;

    TipoDocumento(String codigo, String descripcion, String patron, String error) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.patron = patron;
        this.error = error;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    boolean valido(String numero) {
        if (numero == null || !numero.matches(patron)) return false;
        return this != RUC || DocumentoValidator.rucValido(numero);
    }

    String error() { return error; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<TipoDocumento> {
        public Conversor() { super(TipoDocumento.class); }
    }
}
