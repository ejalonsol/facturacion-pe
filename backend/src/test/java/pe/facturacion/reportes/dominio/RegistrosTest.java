package pe.facturacion.reportes.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.compras.dominio.CabeceraCompra;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.LineaNueva;
import pe.facturacion.compras.dominio.TipoComprobanteCompra;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ClienteComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.CuotaNueva;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.SaldoNotas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.PERSONA;
import static pe.facturacion.ventas.dominio.Ventas.cabecera;
import static pe.facturacion.ventas.dominio.Ventas.factura;
import static pe.facturacion.ventas.dominio.Ventas.linea;

class RegistrosTest {

    static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);

    @Test
    void registroDeVentasEnSolesConNotasYAnulados() {
        ComprobanteVenta f = factura(); // 16,52 gravado (14,00 + 2,52) y 30,00 exonerado
        ComprobanteVenta nc = conId(ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.ANULACION,
                "Pedido cancelado", "F001", 2, HOY, List.of()), 101L);
        ComprobanteVenta boleta = conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.BOLETA, PERSONA),
                List.of(linea(GASEOSA, "1", "10")), List.of(), null), 102L);
        boleta.anular("Error", 5L, LocalDateTime.of(2026, 12, 15, 10, 0));
        ComprobanteVenta dolares = conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, f.getCliente(),
                        Moneda.DOLARES, new BigDecimal("3.800"), FormaPago.CREDITO), List.of(linea(GASEOSA, "1", "100")),
                List.of(new CuotaNueva(new BigDecimal("40"), HOY.plusDays(30)), new CuotaNueva(new BigDecimal("60"), HOY.plusDays(60))),
                null), 103L);

        var r = RegistroVentas.de(DICIEMBRE, List.of(f, nc, boleta, dolares), Map.of(100L, f));
        assertThat(r.filas()).extracting(RegistroVentas.Fila::correlativo).containsExactly(1, 2, 3, 4);
        var fila = r.filas().get(0);
        assertThat(fila.tipo()).isEqualTo("01");
        assertThat(fila.tipoDocumento()).isEqualTo("6");
        assertThat(fila.baseGravada()).isEqualByComparingTo("14.00");
        assertThat(fila.exonerada()).isEqualByComparingTo("30.00");
        assertThat(fila.igv()).isEqualByComparingTo("2.52");
        assertThat(fila.total()).isEqualByComparingTo("46.52");
        assertThat(fila.fechaVencimiento()).isNull();
        assertThat(fila.estado()).isEqualTo("EMITIDO");

        var nota = r.filas().get(1);
        assertThat(nota.total()).isEqualByComparingTo("-46.52");
        assertThat(nota.referenciaTipo()).isEqualTo("01");
        assertThat(nota.referenciaSerie()).isEqualTo("F001");
        assertThat(nota.referenciaNumero()).isEqualTo(1);
        assertThat(nota.referenciaFecha()).isEqualTo(HOY);

        var anulada = r.filas().get(2);
        assertThat(anulada.estado()).isEqualTo("ANULADO");
        assertThat(anulada.total()).isEqualByComparingTo("0");
        assertThat(anulada.documento()).isEqualTo(PERSONA.getDocumento());

        var usd = r.filas().get(3);
        assertThat(usd.total()).isEqualByComparingTo("380.00");
        assertThat(usd.baseGravada()).isEqualByComparingTo("322.05"); // 84,75 × 3,80
        assertThat(usd.igv()).isEqualByComparingTo("57.95");
        assertThat(usd.moneda()).isEqualTo("USD");
        assertThat(usd.fechaVencimiento()).isEqualTo(HOY.plusDays(60));

        assertThat(r.totales().total()).isEqualByComparingTo("380.00");
        assertThat(r.totales().exonerada()).isEqualByComparingTo("0");

        Hoja h = RegistroVentas.hoja(r, "20123456789", "Mi Empresa SAC");
        assertThat(h.titulo().get(0)).contains("14.1");
        assertThat(h.titulo()).contains("PERIODO: 2026-12", "RUC: 20123456789");
        assertThat(h.filas()).hasSize(4);
        assertThat(h.columnas()).hasSize(22);
        assertThat(h.totales().get(8)).isEqualTo("TOTALES");
    }

    @Test
    void clientesVariosSinDocumento() {
        ComprobanteVenta b = conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.BOLETA, ClienteComprobante.varios(null)),
                List.of(linea(GASEOSA, "1", "10")), List.of(), null), 1L);
        var f = RegistroVentas.de(DICIEMBRE, List.of(b), Map.of()).filas().get(0);
        assertThat(f.tipoDocumento()).isEqualTo("0");
        assertThat(f.documento()).isEqualTo("-");
    }

    @Test
    void registroDeComprasSeparaGravadasYNoGravadas() {
        LocalDate dia = LocalDate.of(2026, 12, 2);
        CabeceraCompra factura = new CabeceraCompra(1L, "20100070970", "Distribuidora SAC", TipoComprobanteCompra.FACTURA,
                "F001", 10, dia, 3L, Moneda.DOLARES, new BigDecimal("3.500"), null, TipoDocumento.RUC, FormaPago.CREDITO,
                dia.plusDays(30));
        ComprobanteCompra c = ComprobanteCompra.registrar(factura, List.of(
                new LineaNueva(9L, "G", "Gaseosa", AfectacionIgv.GRAVADO, true, new BigDecimal("1"), new BigDecimal("118"), null),
                new LineaNueva(7L, "L", "Libro", AfectacionIgv.EXONERADO, true, new BigDecimal("1"), new BigDecimal("20"), null)),
                BigDecimal.TEN);
        CabeceraCompra boleta = new CabeceraCompra(2L, "10456789123", "Bodega Rosa", TipoComprobanteCompra.BOLETA,
                "B001", 5, dia, 3L, Moneda.SOLES, null, null, TipoDocumento.RUC, null, null);
        ComprobanteCompra b = ComprobanteCompra.registrar(boleta, List.of(
                new LineaNueva(9L, "G", "Gaseosa", AfectacionIgv.GRAVADO, true, new BigDecimal("2"), new BigDecimal("5.90"), null)),
                BigDecimal.TEN);

        var r = RegistroCompras.de(DICIEMBRE, List.of(c, b));
        var f = r.filas().get(0);
        assertThat(f.baseGravada()).isEqualByComparingTo("350.00"); // 100 × 3,5
        assertThat(f.igv()).isEqualByComparingTo("63.00");
        assertThat(f.noGravada()).isEqualByComparingTo("70.00");
        assertThat(f.total()).isEqualByComparingTo("483.00");
        assertThat(f.fechaVencimiento()).isEqualTo(dia.plusDays(30));
        assertThat(f.tipoDocumento()).isEqualTo("6");
        var bo = r.filas().get(1);
        assertThat(bo.baseGravada()).isEqualByComparingTo("0");
        assertThat(bo.igv()).isEqualByComparingTo("0");
        assertThat(bo.noGravada()).isEqualByComparingTo("11.80");
        assertThat(bo.fechaVencimiento()).isEqualTo(dia);
        assertThat(r.totales().total()).isEqualByComparingTo("494.80");
        Hoja h = RegistroCompras.hoja(r, "20123456789", "Mi Empresa SAC");
        assertThat(h.titulo().get(0)).contains("8.1");
        assertThat(h.filas()).hasSize(2);
    }

    @Test
    void laHojaValidaSusFilas() {
        var cols = List.of(new Hoja.Columna("A", Hoja.Tipo.TEXTO, 5));
        assertThatThrownBy(() -> new Hoja("x", List.of(), cols, List.of(List.of("a", "b")), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Hoja("x", List.of(), cols, List.of(), List.of("a", "b")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Soles.de(null, Moneda.SOLES, BigDecimal.ONE)).isEqualByComparingTo("0");
    }
}
