package pe.facturacion.common.dominio;

import java.math.BigDecimal;

/** Impuesto General a las Ventas. La tasa por empresa llegará con las ventas si hace falta. */
public final class Igv {

    /** 18 %: 16 % de IGV más 2 % de Impuesto de Promoción Municipal. */
    public static final BigDecimal TASA = new BigDecimal("0.18");

    private Igv() {}
}
