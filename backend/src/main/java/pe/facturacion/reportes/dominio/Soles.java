package pe.facturacion.reportes.dominio;

import pe.facturacion.common.dominio.Moneda;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Los registros de SUNAT van en soles: un importe en dólares se multiplica por el tipo de cambio del comprobante. */
final class Soles {

    private Soles() {}

    static BigDecimal de(BigDecimal importe, Moneda moneda, BigDecimal tipoCambio) {
        if (importe == null) return BigDecimal.ZERO.setScale(2);
        BigDecimal s = moneda == Moneda.SOLES ? importe : importe.multiply(tipoCambio);
        return s.setScale(2, RoundingMode.HALF_UP);
    }
}
