package pe.facturacion.ventas.dominio;

import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.Igv;

import java.math.BigDecimal;

/**
 * Cómo se calcula el IGV de una línea según su afectación (Strategy). La calculadora no pregunta por el
 * tipo: pide la regla y la aplica. Un tipo nuevo del catálogo 07 obliga a decidir su regla aquí, porque
 * el {@code switch} sobre el enum es exhaustivo.
 */
public interface ReglaAfectacionIgv {

    /** @param precio precio unitario tal como lo cobra la empresa (con IGV si está gravado) */
    ImportesLinea calcular(BigDecimal cantidad, BigDecimal precio);

    static ReglaAfectacionIgv para(AfectacionIgv afectacion) {
        return switch (afectacion) {
            case GRAVADO -> ReglaGravada.TASA_GENERAL;
            case EXONERADO, INAFECTO, EXPORTACION -> ReglaSinIgv.INSTANCIA;
        };
    }

    /** Toda la operación lleva IGV: el valor sin IGV se saca del precio. */
    final class ReglaGravada implements ReglaAfectacionIgv {

        static final ReglaGravada TASA_GENERAL = new ReglaGravada(Igv.TASA);

        private final BigDecimal divisor;

        ReglaGravada(BigDecimal tasa) {
            this.divisor = BigDecimal.ONE.add(tasa);
        }

        /**
         * importe = cantidad × precio (2 decimales), valor unitario = precio ÷ (1 + tasa) (10 decimales),
         * valor de venta = cantidad × valor unitario (2 decimales) e IGV = importe − valor de venta.
         * Así el cliente paga exactamente el precio mostrado; el IGV difiere de valor × tasa en céntimos,
         * dentro de la tolerancia de ±1 que admite SUNAT.
         */
        @Override
        public ImportesLinea calcular(BigDecimal cantidad, BigDecimal precio) {
            BigDecimal importe = Redondeo.importe(cantidad.multiply(precio));
            BigDecimal valorUnitario = Redondeo.unitario(precio.divide(divisor, Redondeo.DECIMALES_UNITARIO, Redondeo.MODO));
            BigDecimal valorVenta = Redondeo.importe(cantidad.multiply(valorUnitario));
            return new ImportesLinea(valorUnitario, valorVenta, importe.subtract(valorVenta), importe);
        }
    }

    /** Exonerada, inafecta o exportación: sin IGV, el valor es el precio. */
    final class ReglaSinIgv implements ReglaAfectacionIgv {

        static final ReglaSinIgv INSTANCIA = new ReglaSinIgv();

        private ReglaSinIgv() {}

        @Override
        public ImportesLinea calcular(BigDecimal cantidad, BigDecimal precio) {
            BigDecimal importe = Redondeo.importe(cantidad.multiply(precio));
            return new ImportesLinea(Redondeo.unitario(precio), importe, Redondeo.importe(BigDecimal.ZERO), importe);
        }
    }
}
