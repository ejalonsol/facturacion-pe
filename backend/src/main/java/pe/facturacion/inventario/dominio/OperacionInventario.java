package pe.facturacion.inventario.dominio;

import jakarta.persistence.Converter;
import pe.facturacion.common.dominio.CodigoSunat;

import java.util.EnumSet;
import java.util.Set;

/** Tipo de operación del kardex (tabla 12 de SUNAT, las que usa el sistema) y en qué sentido se usa. */
public enum OperacionInventario implements CodigoSunat {
    VENTA("01", "Venta", EnumSet.of(Sentido.SALIDA), false),
    COMPRA("02", "Compra", EnumSet.of(Sentido.ENTRADA), false),
    DEVOLUCION_RECIBIDA("05", "Devolución recibida", EnumSet.of(Sentido.ENTRADA), false),
    TRANSFERENCIA("11", "Transferencia entre almacenes", EnumSet.allOf(Sentido.class), false),
    RETIRO("12", "Retiro", EnumSet.of(Sentido.SALIDA), true),
    MERMAS("13", "Mermas", EnumSet.of(Sentido.SALIDA), true),
    DESMEDROS("14", "Desmedros", EnumSet.of(Sentido.SALIDA), true),
    SALDO_INICIAL("16", "Saldo inicial", EnumSet.of(Sentido.ENTRADA), true),
    AJUSTE_DIFERENCIA("28", "Ajuste por diferencia de inventario", EnumSet.allOf(Sentido.class), true),
    OTROS("99", "Otros", EnumSet.allOf(Sentido.class), true);

    private final String codigo;
    private final String descripcion;
    private final Set<Sentido> sentidos;
    private final boolean deAjuste;

    OperacionInventario(String codigo, String descripcion, Set<Sentido> sentidos, boolean deAjuste) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.sentidos = sentidos;
        this.deAjuste = deAjuste;
    }

    @Override public String codigo() { return codigo; }
    @Override public String descripcion() { return descripcion; }

    public boolean admite(Sentido s) { return sentidos.contains(s); }

    /** Se puede usar en un ajuste manual (no la generan compras, ventas ni transferencias). */
    public boolean esDeAjuste() { return deAjuste; }

    @Converter(autoApply = true)
    public static class Conversor extends CodigoSunat.Convertidor<OperacionInventario> {
        public Conversor() { super(OperacionInventario.class); }
    }
}
