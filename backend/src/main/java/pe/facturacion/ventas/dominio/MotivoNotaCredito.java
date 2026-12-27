package pe.facturacion.ventas.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

/**
 * Motivo de una nota de crédito (catálogo 09 de SUNAT, los de uso frecuente).
 * <ul>
 *   <li>Total: la nota copia el comprobante entero y no admite otra nota de crédito antes.</li>
 *   <li>Por ítem: devuelve cantidades de líneas del comprobante, a su mismo precio.</li>
 *   <li>Por importe: rebaja montos (descuentos, disminución del valor) por líneas o por conceptos.</li>
 * </ul>
 * La anulación de la operación y las devoluciones reingresan la mercadería al almacén.
 */
public enum MotivoNotaCredito implements CodigoSunat {
    ANULACION("01", "Anulación de la operación", Alcance.TOTAL, true),
    ERROR_RUC("02", "Anulación por error en el RUC", Alcance.TOTAL, false),
    DESCUENTO_GLOBAL("04", "Descuento global", Alcance.IMPORTE, false),
    DESCUENTO_ITEM("05", "Descuento por ítem", Alcance.IMPORTE, false),
    DEVOLUCION_TOTAL("06", "Devolución total", Alcance.TOTAL, true),
    DEVOLUCION_ITEM("07", "Devolución por ítem", Alcance.ITEM, true),
    DISMINUCION_VALOR("09", "Disminución en el valor", Alcance.IMPORTE, false),
    OTROS("10", "Otros conceptos", Alcance.IMPORTE, false);

    public enum Alcance { TOTAL, ITEM, IMPORTE }

    private final String codigo;
    private final String descripcion;
    private final Alcance alcance;
    private final boolean devuelveStock;

    MotivoNotaCredito(String codigo, String descripcion, Alcance alcance, boolean devuelveStock) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.alcance = alcance;
        this.devuelveStock = devuelveStock;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }
    public Alcance alcance() { return alcance; }
    public boolean devuelveStock() { return devuelveStock; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<MotivoNotaCredito> {
        public Conversor() { super(MotivoNotaCredito.class); }
    }
}
