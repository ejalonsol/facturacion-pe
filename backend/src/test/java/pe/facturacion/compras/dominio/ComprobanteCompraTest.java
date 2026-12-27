package pe.facturacion.compras.dominio;

import pe.facturacion.common.dominio.TipoDocumento;
import org.junit.jupiter.api.Test;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.ConflictoException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;

class ComprobanteCompraTest {

    static final BigDecimal MARGEN = new BigDecimal("40");
    static final LocalDate DIA = LocalDate.of(2026, 12, 2);

    static CabeceraCompra cabecera(TipoComprobanteCompra tipo, Moneda moneda, String tc) {
        return new CabeceraCompra(1L, "20100070970", "Distribuidora SAC", tipo, " f001 ", 123, DIA, 3L, moneda,
                tc == null ? null : new BigDecimal(tc), null, TipoDocumento.RUC, null, null);
    }

    static LineaNueva linea(AfectacionIgv af, boolean stock, String cant, String precio, String venta) {
        return new LineaNueva(9L, "GAS-500", "Gaseosa", af, stock, new BigDecimal(cant), new BigDecimal(precio),
                venta == null ? null : new BigDecimal(venta));
    }

    @Test
    void facturaGravadaSeparaElIgvPeroElCostoLoIncluye() {
        ComprobanteCompra c = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null),
                List.of(linea(AfectacionIgv.GRAVADO, true, "10", "5.90", null)), MARGEN);
        assertThat(c.getSerie()).isEqualTo("F001");
        assertThat(c.getMoneda()).isEqualTo(Moneda.SOLES);
        assertThat(c.getTipoCambio()).isEqualByComparingTo("1");
        assertThat(c.getTotal()).isEqualByComparingTo("59.00");
        assertThat(c.getTotalBase()).isEqualByComparingTo("50.00");
        assertThat(c.getTotalIgv()).isEqualByComparingTo("9.00");
        LineaCompra l = c.getLineas().get(0);
        assertThat(l.getCostoUnitario()).as("el precio con IGV, sin recalcular").isEqualByComparingTo("5.90");
        assertThat(l.getPrecioVenta()).as("5,90 × 1,40").isEqualByComparingTo("8.26");
        assertThat(l.getImporte()).isEqualByComparingTo("59");
        assertThat(l.getBase()).isEqualByComparingTo("50");
        assertThat(l.getIgv()).isEqualByComparingTo("9");
        assertThat(l.getNumero()).isEqualTo(1);
        assertThat(l.getProductoCodigo()).isEqualTo("GAS-500");
        assertThat(l.getProductoDescripcion()).isEqualTo("Gaseosa");
        assertThat(l.getPrecioUnitario()).isEqualByComparingTo("5.90");
        assertThat(l.getCantidad()).isEqualByComparingTo("10");
        assertThat(c.getEstado()).isEqualTo(EstadoCompra.REGISTRADA);
        assertThat(c.referencia()).isEqualTo("F001-00000123");
    }

    @Test
    void boletaYExoneradoLlevanTodoAlCosto() {
        ComprobanteCompra boleta = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.BOLETA, Moneda.SOLES, null),
                List.of(linea(AfectacionIgv.GRAVADO, true, "2", "1.18", null)), MARGEN);
        assertThat(boleta.getTotalIgv()).isZero();
        assertThat(boleta.getLineas().get(0).getCostoUnitario()).isEqualByComparingTo("1.18");
        ComprobanteCompra exonerado = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null),
                List.of(linea(AfectacionIgv.EXONERADO, true, "1", "10", null)), MARGEN);
        assertThat(exonerado.getTotalIgv()).isZero();
        assertThat(exonerado.getLineas().get(0).getCostoUnitario()).isEqualByComparingTo("10");
    }

    @Test
    void enDolaresElCostoYElPrecioVanEnSoles() {
        ComprobanteCompra c = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, Moneda.DOLARES, "3.8"),
                List.of(linea(AfectacionIgv.GRAVADO, true, "1", "1.18", null)), MARGEN);
        assertThat(c.getTotal()).as("el total queda en dólares").isEqualByComparingTo("1.18");
        assertThat(c.getLineas().get(0).getCostoUnitario()).as("1,18 × 3,8").isEqualByComparingTo("4.484");
        assertThat(c.getLineas().get(0).getPrecioVenta()).isEqualByComparingTo("6.28");
        assertThatThrownBy(() -> cabecera(TipoComprobanteCompra.FACTURA, Moneda.DOLARES, null)).hasMessageContaining("tipo de cambio");
    }

    @Test
    void elCostoNoSeDesviaPorElRedondeoDeLaBase() {
        // 27 × 0,71 = 19,17 → base 16,25; antes el costo salía 16,25 ÷ 27 = 0,601852
        ComprobanteCompra c = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null),
                List.of(linea(AfectacionIgv.GRAVADO, true, "27", "0.71", null)), MARGEN);
        assertThat(c.getTotalBase()).isEqualByComparingTo("16.25");
        assertThat(c.getLineas().get(0).getCostoUnitario()).isEqualByComparingTo("0.71");
    }

    @Test
    void elPrecioDeVentaEscritoReemplazaAlPropuesto() {
        ComprobanteCompra c = ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null),
                List.of(linea(AfectacionIgv.GRAVADO, true, "1", "118", "150")), MARGEN);
        assertThat(c.getLineas().get(0).getPrecioVenta()).isEqualByComparingTo("150");
    }

    @Test
    void elEventoSoloLlevaLoQueControlaStock() {
        ComprobanteCompra c = conId(ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null),
                List.of(linea(AfectacionIgv.GRAVADO, true, "10", "5.90", null),
                        linea(AfectacionIgv.GRAVADO, false, "1", "23.60", null)), MARGEN), 44L);
        CompraRegistrada e = c.evento();
        assertThat(e.compraId()).isEqualTo(44L);
        assertThat(e.almacenId()).isEqualTo(3L);
        assertThat(e.fecha()).isEqualTo(DIA);
        assertThat(e.referencia()).isEqualTo("01 F001-00000123");
        assertThat(e.entradas()).singleElement().satisfies(en -> {
            assertThat(en.productoId()).isEqualTo(9L);
            assertThat(en.costoUnitario()).isEqualByComparingTo("5.90");
        });
        assertThat(c.getLineas()).hasSize(2);
        assertThat(c.getLineas().get(1).isControlaStock()).isFalse();
    }

    @Test
    void validaLasLineas() {
        assertThatThrownBy(() -> registrar(List.of())).hasMessageContaining("al menos");
        assertThatThrownBy(() -> registrar(Collections.nCopies(201, linea(AfectacionIgv.GRAVADO, true, "1", "1", null))))
                .hasMessageContaining("200");
        assertThatThrownBy(() -> registrar(List.of(new LineaNueva(null, null, null, null, false, BigDecimal.ONE, BigDecimal.ONE, null))))
                .hasMessageContaining("Línea 1: elige el producto");
        assertThatThrownBy(() -> registrar(List.of(linea(AfectacionIgv.GRAVADO, true, "0", "1", null)))).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> registrar(List.of(linea(AfectacionIgv.GRAVADO, true, "1.00001", "1", null)))).hasMessageContaining("4 decimales");
        assertThatThrownBy(() -> registrar(List.of(linea(AfectacionIgv.GRAVADO, true, "1", "-1", null)))).hasMessageContaining("precio de compra");
        assertThatThrownBy(() -> registrar(List.of(linea(AfectacionIgv.GRAVADO, true, "1", "1", "-1")))).hasMessageContaining("precio de venta");
    }

    private static ComprobanteCompra registrar(List<LineaNueva> lineas) {
        return ComprobanteCompra.registrar(cabecera(TipoComprobanteCompra.FACTURA, null, null), lineas, MARGEN);
    }

    @Test
    void validaLaCabecera() {
        TipoComprobanteCompra f = TipoComprobanteCompra.FACTURA;
        assertThatThrownBy(() -> new CabeceraCompra(null, "", "", f, "F001", 1, DIA, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("proveedor");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", null, "F001", 1, DIA, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("tipo");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F-1", 1, DIA, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("4 letras");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F001", 0, DIA, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("número");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F001", null, DIA, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("número");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F001", 1, null, 1L, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("fecha");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F001", 1, DIA, null, null, null, null, TipoDocumento.RUC, null, null)).hasMessageContaining("almacén");
        assertThatThrownBy(() -> new CabeceraCompra(1L, "", "", f, "F001", 1, DIA, 1L, null, null, "x".repeat(301), TipoDocumento.RUC, null, null)).hasMessageContaining("300");
        assertThat(new CabeceraCompra(1L, "", "", f, "F001", 1, DIA, 1L, null, null, "  nota ", TipoDocumento.RUC, null, null).observacion()).isEqualTo("nota");
        assertThat(TipoComprobanteCompra.FACTURA.daCreditoFiscal()).isTrue();
        assertThat(TipoComprobanteCompra.BOLETA.daCreditoFiscal()).isFalse();
        assertThat(new TipoComprobanteCompra.Conversor().convertToEntityAttribute("03")).isEqualTo(TipoComprobanteCompra.BOLETA);
    }

    @Test
    void seAnulaUnaVez() {
        ComprobanteCompra c = registrar(List.of(linea(AfectacionIgv.GRAVADO, true, "1", "1", null)));
        assertThatThrownBy(() -> c.anular("")).hasMessageContaining("motivo");
        assertThatThrownBy(() -> c.anular("x".repeat(301))).hasMessageContaining("300");
        c.anular("Duplicada");
        assertThat(c.getEstado()).isEqualTo(EstadoCompra.ANULADA);
        assertThat(c.getMotivoAnulacion()).isEqualTo("Duplicada");
        assertThatThrownBy(() -> c.anular("otra")).isInstanceOf(ConflictoException.class);
        assertThat(c.getProveedorId()).isEqualTo(1L);
        assertThat(c.getProveedorDocumento()).isEqualTo("20100070970");
        assertThat(c.getProveedorNombre()).isEqualTo("Distribuidora SAC");
        assertThat(c.getTipo()).isEqualTo(TipoComprobanteCompra.FACTURA);
        assertThat(c.getNumero()).isEqualTo(123);
        assertThat(c.getFechaEmision()).isEqualTo(DIA);
        assertThat(c.getAlmacenId()).isEqualTo(3L);
        assertThat(c.getObservacion()).isNull();
    }
}
