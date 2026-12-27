package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.FormaPago;
import org.junit.jupiter.api.Test;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.dominio.Ventas.ASESORIA;
import static pe.facturacion.ventas.dominio.Ventas.EMPRESA;
import static pe.facturacion.ventas.dominio.Ventas.FLETE;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.LIBRO;
import static pe.facturacion.ventas.dominio.Ventas.PERSONA;
import static pe.facturacion.ventas.dominio.Ventas.cabecera;
import static pe.facturacion.ventas.dominio.Ventas.factura;
import static pe.facturacion.ventas.dominio.Ventas.linea;

class ComprobanteVentaTest {

    private static final String CUENTA = "00-123-456789";

    private static ComprobanteVenta emitir(CabeceraVenta c, List<CuotaNueva> cuotas, LineaNueva... lineas) {
        return ComprobanteVenta.emitir(c, List.of(lineas), cuotas, CUENTA);
    }

    // --- Factura y boleta ------------------------------------------------------------------

    @Test
    void facturaConTotalesYSalidaDeStock() {
        ComprobanteVenta f = factura();
        assertThat(f.referencia()).isEqualTo("F001-00000001");
        assertThat(f.getEstado()).isEqualTo(EstadoComprobante.EMITIDO);
        assertThat(f.getTotales().getOpGravadas()).isEqualByComparingTo("14.00");
        assertThat(f.getTotales().getOpExoneradas()).isEqualByComparingTo("30.00");
        assertThat(f.getTotales().getTotal()).isEqualByComparingTo("46.52");
        assertThat(f.getMontoNeto()).isEqualByComparingTo("46.52");
        assertThat(f.getDetraccion()).isNull();
        assertThat(f.esNota()).isFalse();
        assertThat(f.getLineas()).extracting(LineaVenta::getNumero).containsExactly(1, 2);
        assertThat(f.getObservacion()).isNull();
        ComprobanteEmitido e = f.eventoEmision();
        assertThat(e.comprobanteId()).isEqualTo(100L);
        assertThat(e.referencia()).isEqualTo("01 F001-00000001");
        assertThat(e.salidas()).extracting(ComprobanteEmitido.Producto::productoId).containsExactly(9L, 7L);
    }

    @Test
    void reglasDelCliente() {
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.FACTURA, PERSONA), List.of(), linea(GASEOSA, "1", "1")))
                .hasMessageContaining("cliente con RUC");
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.BOLETA, ClienteComprobante.varios(null)), List.of(),
                linea(GASEOSA, "1", "700.01"))).hasMessageContaining("S/ 700");
        ComprobanteVenta b = emitir(cabecera(TipoComprobante.BOLETA, ClienteComprobante.varios("  Juan  ")), List.of(),
                linea(GASEOSA, "1", "700"));
        assertThat(b.getCliente().getNombre()).isEqualTo("Juan");
        assertThat(b.getCliente().tieneDocumento()).isFalse();
        assertThat(emitir(cabecera(TipoComprobante.BOLETA, PERSONA), List.of(), linea(GASEOSA, "1", "5000"))
                .getCliente().getDocumento()).isEqualTo("45678912");
        // En dólares cuenta el equivalente en soles: 200 × 3,80 = 760
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.BOLETA, ClienteComprobante.varios(null), Moneda.DOLARES,
                new BigDecimal("3.80"), FormaPago.CONTADO), List.of(), linea(GASEOSA, "1", "200"))).hasMessageContaining("S/ 700");
        assertThat(ClienteComprobante.varios("x".repeat(250)).getNombre()).hasSize(200);
    }

    @Test
    void datosObligatorios() {
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.NOTA_CREDITO, EMPRESA), List.of(), linea(GASEOSA, "1", "1")))
                .hasMessageContaining("facturas y boletas");
        assertThatThrownBy(() -> ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), List.of(), null))
                .hasMessageContaining("al menos un producto");
        CabeceraVenta sinAlmacen = new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, HOY, EMPRESA, Moneda.SOLES,
                BigDecimal.ONE, null, null, null, null);
        assertThatThrownBy(() -> emitir(sinAlmacen, List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("almacén");
        assertThat(emitir(sinAlmacen, null, linea(ASESORIA, "1", "100")).getFormaPago()).isEqualTo(FormaPago.CONTADO);
        assertThatThrownBy(() -> emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, null, EMPRESA, Moneda.SOLES,
                BigDecimal.ONE, 2L, null, null, null), List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("fecha");
        assertThatThrownBy(() -> emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, HOY, null, Moneda.SOLES,
                BigDecimal.ONE, 2L, null, null, null), List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("cliente");
        assertThatThrownBy(() -> emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, HOY, EMPRESA, null,
                BigDecimal.ONE, 2L, null, null, null), List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("moneda");
        assertThatThrownBy(() -> emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, HOY, EMPRESA, Moneda.SOLES,
                BigDecimal.ZERO, 2L, null, null, null), List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("tipo de cambio");
        assertThatThrownBy(() -> emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 1, HOY, EMPRESA, Moneda.SOLES,
                BigDecimal.ONE, 2L, null, null, "x".repeat(301)), List.of(), linea(GASEOSA, "1", "1"))).hasMessageContaining("300");
        LineaNueva[] muchas = new LineaNueva[ComprobanteVenta.MAX_LINEAS + 1];
        java.util.Arrays.fill(muchas, linea(GASEOSA, "1", "1"));
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), muchas)).hasMessageContaining("200 líneas");
    }

    @Test
    void cuotasDeUnaVentaAlCredito() {
        CabeceraVenta credito = cabecera(TipoComprobante.FACTURA, EMPRESA, Moneda.SOLES, BigDecimal.ONE, FormaPago.CREDITO);
        ComprobanteVenta v = emitir(credito, List.of(new CuotaNueva(new BigDecimal("60"), HOY.plusDays(30)),
                new CuotaNueva(new BigDecimal("40"), HOY.plusDays(60))), linea(GASEOSA, "1", "100"));
        assertThat(v.getCuotas()).extracting(Cuota::getNumero).containsExactly(1, 2);
        assertThat(v.getCuotas().get(1).getMonto()).isEqualByComparingTo("40");
        assertThat(v.getCuotas().get(1).getFechaVencimiento()).isEqualTo(HOY.plusDays(60));
        assertThatThrownBy(() -> emitir(credito, List.of(), linea(GASEOSA, "1", "100"))).hasMessageContaining("al menos una cuota");
        assertThatThrownBy(() -> emitir(credito, List.of(new CuotaNueva(new BigDecimal("50"), HOY.plusDays(30))),
                linea(GASEOSA, "1", "100"))).hasMessageContaining("deben sumar 100.00");
        assertThatThrownBy(() -> emitir(credito, List.of(new CuotaNueva(BigDecimal.ZERO, HOY.plusDays(30))),
                linea(GASEOSA, "1", "100"))).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> emitir(credito, List.of(new CuotaNueva(new BigDecimal("100.001"), HOY.plusDays(30))),
                linea(GASEOSA, "1", "100"))).hasMessageContaining("2 decimales");
        assertThatThrownBy(() -> emitir(credito, List.of(new CuotaNueva(new BigDecimal("100"), HOY)),
                linea(GASEOSA, "1", "100"))).hasMessageContaining("vence después");
        assertThatThrownBy(() -> emitir(credito, List.of(new CuotaNueva(new BigDecimal("50"), HOY.plusDays(30)),
                new CuotaNueva(new BigDecimal("50"), HOY.plusDays(30))), linea(GASEOSA, "1", "100"))).hasMessageContaining("cuota anterior");
        List<CuotaNueva> muchas = java.util.stream.IntStream.rangeClosed(1, ComprobanteVenta.MAX_CUOTAS + 1)
                .mapToObj(i -> new CuotaNueva(BigDecimal.ONE, HOY.plusDays(i))).toList();
        assertThatThrownBy(() -> emitir(credito, muchas, linea(GASEOSA, "1", "37"))).hasMessageContaining("36 cuotas");
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.FACTURA, EMPRESA),
                List.of(new CuotaNueva(BigDecimal.TEN, HOY.plusDays(1))), linea(GASEOSA, "1", "10"))).hasMessageContaining("contado no lleva cuotas");
    }

    // --- Detracción --------------------------------------------------------------------

    @Test
    void detraccionSobreElUmbral() {
        ComprobanteVenta f = emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), linea(ASESORIA, "1", "1180"));
        Detraccion d = f.getDetraccion();
        assertThat(d.getCodigo()).isEqualTo(ASESORIA.detraccion());
        assertThat(d.getPorcentaje()).isEqualByComparingTo("12");
        assertThat(d.getMonto()).as("1180 × 12 % = 141,60 → sin céntimos").isEqualByComparingTo("142");
        assertThat(d.getCuenta()).isEqualTo(CUENTA);
        assertThat(f.getMontoNeto()).isEqualByComparingTo("1038.00");
        // En el umbral o en una boleta no aplica; el transporte de carga tiene umbral de S/ 400
        assertThat(emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), linea(ASESORIA, "1", "700")).getDetraccion()).isNull();
        assertThat(emitir(cabecera(TipoComprobante.BOLETA, PERSONA), List.of(), linea(ASESORIA, "1", "1180")).getDetraccion()).isNull();
        assertThat(emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), linea(FLETE, "1", "500")).getDetraccion().getMonto())
                .isEqualByComparingTo("20");
    }

    @Test
    void detraccionEnDolaresYSusRestricciones() {
        ComprobanteVenta usd = emitir(cabecera(TipoComprobante.FACTURA, EMPRESA, Moneda.DOLARES, new BigDecimal("3.750"),
                FormaPago.CONTADO), List.of(), linea(ASESORIA, "1", "1000"));
        assertThat(usd.getDetraccion().getMonto()).as("3750 × 12 % en soles").isEqualByComparingTo("450");
        assertThat(usd.getMontoNeto()).as("1000 − 450 / 3,75").isEqualByComparingTo("880.00");
        assertThatThrownBy(() -> emitir(cabecera(TipoComprobante.FACTURA, EMPRESA), List.of(), linea(ASESORIA, "1", "900"),
                linea(FLETE, "1", "900"))).hasMessageContaining("un solo tipo");
        assertThatThrownBy(() -> ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, EMPRESA),
                List.of(linea(ASESORIA, "1", "1000")), List.of(), " ")).hasMessageContaining("Banco de la Nación");
    }

    // --- Notas -------------------------------------------------------------------------

    @Test
    void notaDeCreditoTotalCopiaElComprobante() {
        ComprobanteVenta f = factura();
        ComprobanteVenta nc = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.ANULACION,
                " Error en la operación ", "FC01", 1, HOY, List.of());
        assertThat(nc.getTipo()).isEqualTo(TipoComprobante.NOTA_CREDITO);
        assertThat(nc.esNota()).isTrue();
        assertThat(nc.getReferenciaId()).isEqualTo(100L);
        assertThat(nc.getSustento()).isEqualTo("Error en la operación");
        assertThat(nc.getMotivoCredito()).isEqualTo(MotivoNotaCredito.ANULACION);
        assertThat(nc.getTotales().getTotal()).isEqualByComparingTo("46.52");
        assertThat(nc.getLineas()).extracting(LineaVenta::getLineaOrigen).containsExactly(1, 2);
        assertThat(nc.getCliente()).isSameAs(f.getCliente());
        assertThat(conId(nc, 101L).eventoDevolucion().devoluciones()).hasSize(2);
        assertThat(nc.eventoDevolucion().comprobanteId()).isEqualTo(100L);
        // Error en el RUC: también total, pero no devuelve mercadería
        ComprobanteVenta ruc = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.ERROR_RUC, "RUC errado",
                "FC01", 2, HOY, List.of());
        assertThat(ruc.eventoDevolucion().devoluciones()).isEmpty();
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, new SaldoNotas(Map.of(), BigDecimal.ONE),
                MotivoNotaCredito.DEVOLUCION_TOTAL, "Todo", "FC01", 3, HOY, List.of())).hasMessageContaining("Ya hay notas");
    }

    @Test
    void devolucionPorItemAlPrecioDelComprobanteYHastaLoVendido() {
        ComprobanteVenta f = factura();
        LineaNueva una = new LineaNueva(null, BigDecimal.ONE, new BigDecimal("999"), 1);
        ComprobanteVenta nc = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM,
                "Devuelve", "FC01", 1, HOY, List.of(una));
        assertThat(nc.getTotales().getTotal()).as("al precio de la factura").isEqualByComparingTo("8.26");
        SaldoNotas yaDevolvio = new SaldoNotas(Map.of(1, new BigDecimal("1.5")), new BigDecimal("12.39"));
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, yaDevolvio, MotivoNotaCredito.DEVOLUCION_ITEM, "x", "FC01", 2,
                HOY, List.of(una))).hasMessageContaining("quedan 0.5 por devolver");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM, "x",
                "FC01", 2, HOY, List.of(una, una))).hasMessageContaining("ya está en la nota");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM, "x",
                "FC01", 2, HOY, List.of(new LineaNueva(null, BigDecimal.ONE, null, 9)))).hasMessageContaining("no tiene la línea 9");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM, "x",
                "FC01", 2, HOY, List.of(new LineaNueva(null, BigDecimal.ONE, null, null)))).hasMessageContaining("elige la línea");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DEVOLUCION_ITEM, "x",
                "FC01", 2, HOY, List.of())).hasMessageContaining("al menos una línea");
    }

    @Test
    void notaDeCreditoPorImporteNoPasaDelSaldo() {
        ComprobanteVenta f = factura();
        LineaNueva descuento = new LineaNueva(Concepto.libre("Descuento", AfectacionIgv.GRAVADO), BigDecimal.ONE, new BigDecimal("5"), null);
        ComprobanteVenta nc = ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.DESCUENTO_GLOBAL,
                "Pronto pago", "FC01", 1, HOY, List.of(descuento,
                        new LineaNueva(null, BigDecimal.ONE, new BigDecimal("2"), 2)));
        assertThat(nc.getTotales().getTotal()).isEqualByComparingTo("7");
        assertThat(nc.getLineas().get(1).getDetalle().getDescripcion()).isEqualTo("Libro");
        assertThat(nc.eventoDevolucion().devoluciones()).as("un descuento no mueve stock").isEmpty();
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, new SaldoNotas(Map.of(), new BigDecimal("45")),
                MotivoNotaCredito.DESCUENTO_GLOBAL, "x", "FC01", 2, HOY, List.of(descuento))).hasMessageContaining("le quedan 1.52");
        LineaNueva inafecto = new LineaNueva(Concepto.libre("Otro", AfectacionIgv.INAFECTO), BigDecimal.ONE, BigDecimal.ONE, null);
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.OTROS, "x", "FC01", 2,
                HOY, List.of(inafecto))).hasMessageContaining("no tiene operaciones inafecto");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.OTROS, "x", "FC01", 2,
                HOY, List.of(new LineaNueva(null, BigDecimal.ONE, BigDecimal.ONE, null)))).hasMessageContaining("descripción");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, null, "x", "FC01", 2, HOY, List.of()))
                .hasMessageContaining("motivo");
    }

    @Test
    void reglasComunesDeLasNotas() {
        ComprobanteVenta f = factura();
        List<LineaNueva> una = List.of(new LineaNueva(null, BigDecimal.ONE, null, 1));
        MotivoNotaCredito dev = MotivoNotaCredito.DEVOLUCION_ITEM;
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x", "BC01", 1, HOY, una))
                .hasMessageContaining("empieza por F, como la factura");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x", null, 1, HOY, una))
                .hasMessageContaining("empieza por F");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x", "FC01", 1, HOY.minusDays(1), una))
                .hasMessageContaining("anterior al comprobante (15/12/2026)");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, " ", "FC01", 1, HOY, una))
                .hasMessageContaining("sustento");
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x".repeat(251), "FC01", 1, HOY, una))
                .hasMessageContaining("250");
        ComprobanteVenta nc = conId(ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x", "FC01", 1, HOY, una), 101L);
        assertThatThrownBy(() -> ComprobanteVenta.notaDebito(nc, MotivoNotaDebito.INTERESES, "x", "FD01", 1, HOY,
                List.of(new LineaNueva(Concepto.libre("Interés", AfectacionIgv.GRAVADO), BigDecimal.ONE, BigDecimal.ONE, null))))
                .hasMessageContaining("no otra nota");
        ComprobanteVenta b = emitir(cabecera(TipoComprobante.BOLETA, PERSONA), List.of(), linea(GASEOSA, "1", "10"));
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(b, SaldoNotas.NINGUNO, dev, "x", "FC01", 1, HOY, una))
                .hasMessageContaining("como la boleta");
        f.anular("Error", 5L, LocalDateTime.of(2026, 12, 15, 10, 0));
        assertThatThrownBy(() -> ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, dev, "x", "FC01", 1, HOY, una))
                .hasMessageContaining("está anulado");
    }

    @Test
    void notaDeDebitoSumaImportes() {
        ComprobanteVenta f = factura();
        ComprobanteVenta nd = ComprobanteVenta.notaDebito(f, MotivoNotaDebito.INTERESES, "Mora", "FD01", 1, HOY,
                List.of(new LineaNueva(Concepto.libre("Intereses", AfectacionIgv.GRAVADO), BigDecimal.ONE, new BigDecimal("100"), null)));
        assertThat(nd.getTipo()).isEqualTo(TipoComprobante.NOTA_DEBITO);
        assertThat(nd.getMotivoDebito()).isEqualTo(MotivoNotaDebito.INTERESES);
        assertThat(nd.getTotales().getTotal()).as("sin límite de saldo").isEqualByComparingTo("100");
        assertThat(nd.getMontoNeto()).isEqualByComparingTo("100");
        assertThatThrownBy(() -> ComprobanteVenta.notaDebito(f, null, "x", "FD01", 1, HOY, List.of())).hasMessageContaining("motivo");
    }

    @Test
    void anulacion() {
        ComprobanteVenta f = factura();
        assertThatThrownBy(() -> f.anular(" ", 5L, LocalDateTime.now())).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> f.anular("x".repeat(301), 5L, LocalDateTime.now())).hasMessageContaining("300");
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 11, 30);
        f.anular(" Emitida por error ", 5L, ahora);
        assertThat(f.getEstado()).isEqualTo(EstadoComprobante.ANULADO);
        assertThat(f.getMotivoAnulacion()).isEqualTo("Emitida por error");
        assertThat(f.getAnuladoEn()).isEqualTo(ahora);
        assertThat(f.getAnuladoPor()).isEqualTo(5L);
        assertThatThrownBy(() -> f.anular("Otra", 5L, ahora)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void getters() {
        ComprobanteVenta f = ComprobanteVenta.emitir(new CabeceraVenta(TipoComprobante.FACTURA, "F001", 7, HOY, EMPRESA,
                Moneda.DOLARES, new BigDecimal("3.8"), 2L, FormaPago.CONTADO, 44L, "Entrega en tienda"),
                List.of(linea(GASEOSA, "1", "10")), List.of(), CUENTA);
        assertThat(f.getSerie()).isEqualTo("F001");
        assertThat(f.getNumero()).isEqualTo(7);
        assertThat(f.getFechaEmision()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(f.getMoneda()).isEqualTo(Moneda.DOLARES);
        assertThat(f.getTipoCambio()).isEqualByComparingTo("3.8");
        assertThat(f.getAlmacenId()).isEqualTo(2L);
        assertThat(f.getCotizacionId()).isEqualTo(44L);
        assertThat(f.getObservacion()).isEqualTo("Entrega en tienda");
        assertThat(f.getMotivoCredito()).isNull();
        assertThat(f.getMotivoDebito()).isNull();
        assertThat(f.getSustento()).isNull();
        assertThat(f.getReferenciaId()).isNull();
        DetalleLinea d = f.getLineas().get(0).getDetalle();
        assertThat(d.getProductoId()).isEqualTo(9L);
        assertThat(d.getCodigo()).isEqualTo("GAS-500");
        assertThat(d.getAfectacion()).isEqualTo(AfectacionIgv.GRAVADO);
        assertThat(d.isControlaStock()).isTrue();
        assertThat(d.getDetraccion()).isNull();
        assertThat(d.getPrecioUnitario()).isEqualByComparingTo("10");
        assertThat(LIBRO.unidad()).isEqualTo("NIU");
        assertThat(MotivoNotaCredito.DEVOLUCION_ITEM.alcance()).isEqualTo(MotivoNotaCredito.Alcance.ITEM);
        assertThat(MotivoNotaCredito.DESCUENTO_ITEM.descripcion()).isEqualTo("Descuento por ítem");
        assertThat(MotivoNotaDebito.PENALIDADES.codigo()).isEqualTo("03");
        assertThat(new MotivoNotaCredito.Conversor().convertToDatabaseColumn(MotivoNotaCredito.OTROS)).isEqualTo("10");
        assertThat(new MotivoNotaDebito.Conversor().convertToEntityAttribute("02")).isEqualTo(MotivoNotaDebito.AUMENTO_VALOR);
    }
}
