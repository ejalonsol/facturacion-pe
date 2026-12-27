package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Reglas de redondeo de los comprobantes: HALF_UP, importes a 2 decimales y unitarios a 10. */
final class Redondeo {

    static final RoundingMode MODO = RoundingMode.HALF_UP;
    static final int DECIMALES_UNITARIO = 10;

    private Redondeo() {}

    static BigDecimal importe(BigDecimal v) {
        return v.setScale(2, MODO);
    }

    static BigDecimal unitario(BigDecimal v) {
        return v.setScale(DECIMALES_UNITARIO, MODO);
    }
}
