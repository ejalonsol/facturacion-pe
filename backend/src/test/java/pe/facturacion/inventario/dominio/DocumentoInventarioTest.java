package pe.facturacion.inventario.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ConflictoException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;

class DocumentoInventarioTest {

    static final LocalDate DIA = LocalDate.of(2026, 12, 2);
    static final List<DocumentoInventario.Linea> UNA = List.of(new DocumentoInventario.Linea(1L, new BigDecimal("2"), new BigDecimal("3")));

    @Test
    void ajusteDeEntradaConCosto() {
        DocumentoInventario d = conId(DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.SALDO_INICIAL, Sentido.ENTRADA,
                "  Inventario inicial ", UNA), 12L);
        assertThat(d.referencia()).isEqualTo("AJ-000012");
        assertThat(d.origen()).isEqualTo(OrigenMovimiento.AJUSTE);
        assertThat(d.getTipo()).isEqualTo(TipoDocumentoInventario.AJUSTE);
        assertThat(d.getObservacion()).isEqualTo("Inventario inicial");
        assertThat(d.getLineas()).singleElement().satisfies(l -> {
            assertThat(l.getNumero()).isEqualTo(1);
            assertThat(l.getProductoId()).isEqualTo(1L);
            assertThat(l.getCantidad()).isEqualByComparingTo("2");
            assertThat(l.getCostoUnitario()).isEqualByComparingTo("3");
        });
        assertThat(d.getFecha()).isEqualTo(DIA);
        assertThat(d.getAlmacenId()).isEqualTo(1L);
        assertThat(d.getOperacion()).isEqualTo(OperacionInventario.SALDO_INICIAL);
        assertThat(d.getSentido()).isEqualTo(Sentido.ENTRADA);
    }

    @Test
    void lasSalidasNoLlevanCosto() {
        DocumentoInventario d = DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.MERMAS, Sentido.SALIDA, null, UNA);
        assertThat(d.getLineas().get(0).getCostoUnitario()).isNull();
    }

    @Test
    void validaElAjuste() {
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.COMPRA, Sentido.ENTRADA, null, UNA))
                .hasMessageContaining("motivo");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.MERMAS, null, null, UNA))
                .hasMessageContaining("entrada o una salida");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.MERMAS, Sentido.ENTRADA, null, UNA))
                .hasMessageContaining("no admite una entrada");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.SALDO_INICIAL, Sentido.SALIDA, null, UNA))
                .hasMessageContaining("no admite una salida");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(null, 1L, OperacionInventario.MERMAS, Sentido.SALIDA, null, UNA))
                .hasMessageContaining("fecha");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, null, OperacionInventario.MERMAS, Sentido.SALIDA, null, UNA))
                .hasMessageContaining("almacén");
        assertThatThrownBy(() -> DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.MERMAS, Sentido.SALIDA, "x".repeat(301), UNA))
                .hasMessageContaining("300");
    }

    @Test
    void validaLasLineas() {
        assertThatThrownBy(() -> ajuste(List.of())).hasMessageContaining("al menos");
        assertThatThrownBy(() -> ajuste(Collections.nCopies(201, UNA.get(0)))).hasMessageContaining("200");
        assertThatThrownBy(() -> ajuste(List.of(new DocumentoInventario.Linea(null, BigDecimal.ONE, null)))).hasMessageContaining("Línea 1: elige");
        assertThatThrownBy(() -> ajuste(List.of(new DocumentoInventario.Linea(1L, BigDecimal.ZERO, null)))).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> ajuste(List.of(new DocumentoInventario.Linea(1L, new BigDecimal("1.00001"), null)))).hasMessageContaining("4 decimales");
        assertThatThrownBy(() -> ajuste(List.of(new DocumentoInventario.Linea(1L, BigDecimal.ONE, new BigDecimal("-1"))))).hasMessageContaining("negativo");
    }

    private static DocumentoInventario ajuste(List<DocumentoInventario.Linea> lineas) {
        return DocumentoInventario.ajuste(DIA, 1L, OperacionInventario.SALDO_INICIAL, Sentido.ENTRADA, null, lineas);
    }

    @Test
    void transferenciaEntreAlmacenesDistintos() {
        DocumentoInventario t = conId(DocumentoInventario.transferencia(DIA, 1L, 2L, null, UNA), 7L);
        assertThat(t.referencia()).isEqualTo("TR-000007");
        assertThat(t.origen()).isEqualTo(OrigenMovimiento.TRANSFERENCIA);
        assertThat(t.getAlmacenDestinoId()).isEqualTo(2L);
        assertThat(t.getLineas().get(0).getCostoUnitario()).as("sale al costo promedio").isNull();
        assertThatThrownBy(() -> DocumentoInventario.transferencia(DIA, 1L, 1L, null, UNA)).hasMessageContaining("otro");
        assertThatThrownBy(() -> DocumentoInventario.transferencia(DIA, 1L, null, null, UNA)).hasMessageContaining("destino");
    }

    @Test
    void seAnulaUnaVezConMotivo() {
        DocumentoInventario d = DocumentoInventario.transferencia(DIA, 1L, 2L, null, UNA);
        assertThatThrownBy(() -> d.anular(" ")).hasMessageContaining("motivo");
        assertThatThrownBy(() -> d.anular("x".repeat(301))).hasMessageContaining("300");
        d.anular(" Error de almacén ");
        assertThat(d.isAnulado()).isTrue();
        assertThat(d.getMotivoAnulacion()).isEqualTo("Error de almacén");
        assertThatThrownBy(() -> d.anular("otra")).isInstanceOf(ConflictoException.class);
    }

    @Test
    void periodoSeCierraYReabre() {
        PeriodoInventario p = PeriodoInventario.de(YearMonth.of(2026, 11));
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 9, 0);
        assertThatThrownBy(() -> p.reabrir(1L, ahora)).isInstanceOf(ConflictoException.class);
        p.cerrar(5L, ahora);
        assertThat(p.isCerrado()).isTrue();
        assertThat(p.getCerradoPor()).isEqualTo(5L);
        assertThat(p.getCerradoEn()).isEqualTo(ahora);
        assertThatThrownBy(() -> p.cerrar(5L, ahora)).isInstanceOf(ConflictoException.class).hasMessageContaining("2026-11");
        p.reabrir(2L, ahora.plusHours(1));
        assertThat(p.isCerrado()).isFalse();
        assertThat(p.getReabiertoPor()).isEqualTo(2L);
        assertThat(p.getReabiertoEn()).isEqualTo(ahora.plusHours(1));
        assertThat(p.mes()).isEqualTo(YearMonth.of(2026, 11));
    }
}
