package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.CuotaNueva;
import pe.facturacion.ventas.dominio.DocumentoImprimible;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.ventas.dominio.GeneradorPdf;
import pe.facturacion.ventas.dominio.LineaNueva;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.MotivoNotaDebito;
import pe.facturacion.ventas.dominio.SaldoNotas;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.CotizacionRepository;
import pe.facturacion.ventas.infra.PdfOpenPdf;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.aplicacion.VentaServiceTest.EMISOR;
import static pe.facturacion.ventas.dominio.Ventas.ASESORIA;
import static pe.facturacion.ventas.dominio.Ventas.EMPRESA;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.cabecera;
import static pe.facturacion.ventas.dominio.Ventas.factura;
import static pe.facturacion.ventas.dominio.Ventas.linea;

/** Arma el documento y lo dibuja con el adaptador real de OpenPDF. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImpresionVentasTest {

    /** PNG de 1×1 para el logo. */
    static final byte[] LOGO = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    static class Capturador implements GeneradorPdf {
        DocumentoImprimible ultimo;
        final PdfOpenPdf real = new PdfOpenPdf();

        @Override
        public byte[] generar(DocumentoImprimible d) {
            ultimo = d;
            return real.generar(d);
        }
    }

    @Mock ComprobanteVentaRepository comprobantes;
    @Mock CotizacionRepository cotizaciones;
    @Mock ConsultaEmpresas empresas;
    @Mock ContextoUsuario contexto;

    Capturador pdf = new Capturador();
    ImpresionVentas impresion;

    @BeforeEach
    void preparar() {
        impresion = new ImpresionVentas(comprobantes, cotizaciones, empresas, pdf, contexto, new PoliticaVentas());
        when(contexto.empresaId()).thenReturn(10L);
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        when(empresas.emisor(10L)).thenReturn(EMISOR);
        when(empresas.logo(10L)).thenReturn(Optional.of(LOGO));
    }

    private static String texto(byte[] b) {
        return new String(b, 0, 4, StandardCharsets.ISO_8859_1);
    }

    @Test
    void facturaConDetraccionYCuotas() {
        ComprobanteVenta f = conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, EMPRESA, Moneda.SOLES,
                BigDecimal.ONE, FormaPago.CREDITO), List.of(linea(ASESORIA, "1", "1180"), linea(GASEOSA, "1.5", "8.2612")),
                List.of(new CuotaNueva(new BigDecimal("1049.39"), HOY.plusDays(30))), "00-123"), 100L);
        org.springframework.test.util.ReflectionTestUtils.setField(f, "empresaId", 10L);
        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        ImpresionVentas.Pdf r = impresion.comprobante(100L);
        assertThat(r.nombreArchivo()).isEqualTo("F001-1.pdf");
        assertThat(texto(r.contenido())).isEqualTo("%PDF");
        DocumentoImprimible d = pdf.ultimo;
        assertThat(d.titulo()).isEqualTo("FACTURA");
        assertThat(d.numero()).isEqualTo("F001-00000001");
        assertThat(d.logo()).isNotNull();
        assertThat(d.datos()).extracting(DocumentoImprimible.Dato::valor).contains("15/12/2026", "Cliente SAC", "20100070970", "Crédito");
        assertThat(d.filas().get(1).precioUnitario()).isEqualTo("8.2612");
        assertThat(d.filas().get(1).cantidad()).isEqualTo("1.5");
        assertThat(d.totales()).extracting(DocumentoImprimible.Dato::etiqueta).contains("IGV 18 %", "Detracción", "Neto a pagar");
        assertThat(d.leyendas().get(0)).contains("SPOT").contains("022").contains("12 %").contains("S/ 143.00");
        assertThat(d.cuotas()).hasSize(1);
        assertThat(d.importeEnLetras()).startsWith("MIL CIENTO NOVENTA Y DOS");
    }

    @Test
    void notaAnuladaEnDolares() {
        ComprobanteVenta f = conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, EMPRESA, Moneda.DOLARES,
                new BigDecimal("3.8"), FormaPago.CONTADO), List.of(linea(GASEOSA, "1", "10"),
                LineaNueva.de(pe.facturacion.ventas.dominio.Concepto.libre("Exonerado", pe.facturacion.catalogo.dominio.AfectacionIgv.EXONERADO),
                        BigDecimal.ONE, BigDecimal.ONE)), List.of(), null), 100L);
        ComprobanteVenta nc = conId(ComprobanteVenta.notaCredito(f, SaldoNotas.NINGUNO, MotivoNotaCredito.ANULACION,
                "Pedido cancelado", "FC01", 3, HOY, List.of()), 101L);
        nc.anular("Duplicada", 5L, LocalDateTime.now());
        org.springframework.test.util.ReflectionTestUtils.setField(nc, "empresaId", 10L);
        when(comprobantes.findById(101L)).thenReturn(Optional.of(nc));
        when(comprobantes.findById(100L)).thenReturn(Optional.of(f));
        when(empresas.logo(10L)).thenReturn(Optional.of(new byte[]{1, 2, 3})); // dañado: el PDF sale igual
        assertThat(texto(impresion.comprobante(101L).contenido())).isEqualTo("%PDF");
        DocumentoImprimible d = pdf.ultimo;
        assertThat(d.titulo()).isEqualTo("NOTA DE CRÉDITO");
        assertThat(d.anulado()).isTrue();
        assertThat(d.leyendas().get(0)).contains("Factura F001-00000001 del 15/12/2026").contains("01 Anulación de la operación");
        assertThat(d.leyendas()).anyMatch(l -> l.startsWith("ANULADO: Duplicada"));
        assertThat(d.datos()).extracting(DocumentoImprimible.Dato::etiqueta).contains("Tipo de cambio").doesNotContain("Forma de pago");
        assertThat(d.totales()).extracting(DocumentoImprimible.Dato::valor).contains("US$ 11.00");
        assertThat(d.totales()).extracting(DocumentoImprimible.Dato::etiqueta).contains("Op. exoneradas");

        ComprobanteVenta nd = conId(ComprobanteVenta.notaDebito(f, MotivoNotaDebito.PENALIDADES, "Penalidad", "FD01", 1, HOY,
                List.of(new LineaNueva(null, BigDecimal.ONE, BigDecimal.ONE, 1))), 102L);
        org.springframework.test.util.ReflectionTestUtils.setField(nd, "empresaId", 10L);
        when(comprobantes.findById(102L)).thenReturn(Optional.of(nd));
        impresion.comprobante(102L);
        assertThat(pdf.ultimo.titulo()).isEqualTo("NOTA DE DÉBITO");
        assertThat(pdf.ultimo.leyendas().get(0)).contains("03 Penalidades");
        assertThat(ImpresionVentas.titulo(TipoComprobante.BOLETA)).isEqualTo("BOLETA DE VENTA");
    }

    @Test
    void cotizacionYPermisos() {
        Cotizacion c = conId(Cotizacion.crear(HOY, HOY.plusDays(15), EMPRESA, Moneda.SOLES, "Precio por volumen",
                List.of(linea(GASEOSA, "12", "8")) ), 7L);
        when(cotizaciones.findById(7L)).thenReturn(Optional.of(c));
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        ImpresionVentas.Pdf r = impresion.cotizacion(7L);
        assertThat(r.nombreArchivo()).isEqualTo("COT-000007.pdf");
        assertThat(pdf.ultimo.titulo()).isEqualTo("COTIZACIÓN");
        assertThat(pdf.ultimo.leyendas()).anyMatch(l -> l.contains("no es un comprobante de pago"));
        assertThat(pdf.ultimo.importeEnLetras()).isEqualTo("NOVENTA Y SEIS CON 00/100 SOLES");
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> impresion.comprobante(1L)).isInstanceOf(PermisoDenegadoException.class);
        assertThat(factura()).isNotNull();
    }
}
