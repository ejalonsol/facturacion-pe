package pe.facturacion.ventas.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.catalogo.dominio.AfectacionIgv;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;

class ReglaAfectacionIgvTest {

    @Test
    void gravadaSacaElValorDelPrecioYElClientePagaElPrecioMostrado() {
        ImportesLinea i = ReglaAfectacionIgv.para(AfectacionIgv.GRAVADO).calcular(new BigDecimal("2"), new BigDecimal("8.26"));
        assertThat(i.valorUnitario()).isEqualByComparingTo("7").hasScaleOf(10);
        assertThat(i.valorVenta()).isEqualByComparingTo("14.00");
        assertThat(i.igv()).isEqualByComparingTo("2.52");
        assertThat(i.importe()).isEqualByComparingTo("16.52");
    }

    @Test
    void sinIgvElValorEsElPrecio() {
        for (AfectacionIgv a : List.of(AfectacionIgv.EXONERADO, AfectacionIgv.INAFECTO, AfectacionIgv.EXPORTACION)) {
            ImportesLinea i = ReglaAfectacionIgv.para(a).calcular(new BigDecimal("3"), new BigDecimal("1.255"));
            assertThat(i.valorVenta()).isEqualByComparingTo("3.77");
            assertThat(i.igv()).isZero();
            assertThat(i.importe()).isEqualByComparingTo(i.valorVenta());
        }
    }

    /** Caso del plan: 3 líneas de S/ 0,10 con IGV; los totales son la suma de las líneas ya redondeadas. */
    @Test
    void tresLineasDeDiezCentimosCuadranConLaSumaDeLasLineas() {
        List<DetalleLinea> lineas = List.of(1, 2, 3).stream()
                .map(n -> DetalleLinea.de(n, GASEOSA, BigDecimal.ONE, new BigDecimal("0.10"))).toList();
        DetalleLinea l = lineas.get(0);
        assertThat(l.getValorVenta()).isEqualByComparingTo("0.08");
        assertThat(l.getIgv()).isEqualByComparingTo("0.02");
        assertThat(l.getImporte()).isEqualByComparingTo("0.10");
        Totales t = Totales.de(lineas);
        assertThat(t.getOpGravadas()).isEqualByComparingTo("0.24");
        assertThat(t.getIgv()).isEqualByComparingTo("0.06");
        assertThat(t.getTotal()).isEqualByComparingTo("0.30");
        assertThat(t.getOpGravadas().add(t.getIgv())).isEqualByComparingTo(t.getTotal());
        // dentro de la tolerancia de SUNAT: |IGV − valor × 18 %| ≤ 1
        assertThat(t.getIgv().subtract(t.getOpGravadas().multiply(new BigDecimal("0.18"))).abs()).isLessThan(BigDecimal.ONE);
    }

    @Test
    void totalesSeparanLasOperacionesPorAfectacion() {
        Totales t = Totales.de(List.of(
                DetalleLinea.de(1, GASEOSA, BigDecimal.ONE, new BigDecimal("11.80")),
                DetalleLinea.de(2, Concepto.libre("Exonerado", AfectacionIgv.EXONERADO), BigDecimal.ONE, BigDecimal.TEN),
                DetalleLinea.de(3, Concepto.libre("Inafecto", AfectacionIgv.INAFECTO), BigDecimal.ONE, BigDecimal.ONE),
                DetalleLinea.de(4, Concepto.libre("Exportación", AfectacionIgv.EXPORTACION), BigDecimal.ONE, new BigDecimal("2"))));
        assertThat(t.operaciones(AfectacionIgv.GRAVADO)).isEqualByComparingTo("10.00");
        assertThat(t.operaciones(AfectacionIgv.EXONERADO)).isEqualByComparingTo("10.00");
        assertThat(t.operaciones(AfectacionIgv.INAFECTO)).isEqualByComparingTo("1.00");
        assertThat(t.operaciones(AfectacionIgv.EXPORTACION)).isEqualByComparingTo("2.00");
        assertThat(t.getOpExoneradas()).isEqualByComparingTo("10");
        assertThat(t.getOpInafectas()).isEqualByComparingTo("1");
        assertThat(t.getOpExportacion()).isEqualByComparingTo("2");
        assertThat(t.getIgv()).isEqualByComparingTo("1.80");
        assertThat(t.getTotal()).isEqualByComparingTo("24.80");
    }

    @Test
    void lineaInvalida() {
        assertThatThrownBy(() -> DetalleLinea.de(1, GASEOSA, BigDecimal.ZERO, BigDecimal.ONE)).hasMessageContaining("Línea 1: la cantidad");
        assertThatThrownBy(() -> DetalleLinea.de(1, GASEOSA, new BigDecimal("1.00001"), BigDecimal.ONE)).hasMessageContaining("4 decimales");
        assertThatThrownBy(() -> DetalleLinea.de(1, GASEOSA, BigDecimal.ONE, BigDecimal.ZERO)).hasMessageContaining("gratuitas");
        assertThatThrownBy(() -> DetalleLinea.de(1, GASEOSA, BigDecimal.ONE, new BigDecimal("1.00000000001"))).hasMessageContaining("10 decimales");
        assertThatThrownBy(() -> DetalleLinea.de(2, Concepto.libre(" ", AfectacionIgv.GRAVADO), BigDecimal.ONE, BigDecimal.ONE)).hasMessageContaining("descripción");
        assertThatThrownBy(() -> DetalleLinea.de(2, Concepto.libre("x".repeat(251), AfectacionIgv.GRAVADO), BigDecimal.ONE, BigDecimal.ONE)).hasMessageContaining("250");
        assertThatThrownBy(() -> DetalleLinea.de(2, Concepto.libre("Desc", null), BigDecimal.ONE, BigDecimal.ONE)).hasMessageContaining("afectación");
        DetalleLinea sinUnidad = DetalleLinea.de(1, new Concepto(null, null, "Otro", null, AfectacionIgv.GRAVADO, false, null), BigDecimal.ONE, BigDecimal.ONE);
        assertThat(sinUnidad.getUnidad()).isEqualTo("ZZ");
        assertThat(sinUnidad.concepto().descripcion()).isEqualTo("Otro");
    }
}
