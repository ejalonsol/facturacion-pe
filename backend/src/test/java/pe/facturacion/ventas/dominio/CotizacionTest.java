package pe.facturacion.ventas.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.ConflictoException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.dominio.Ventas.EMPRESA;
import static pe.facturacion.ventas.dominio.Ventas.GASEOSA;
import static pe.facturacion.ventas.dominio.Ventas.HOY;
import static pe.facturacion.ventas.dominio.Ventas.linea;

class CotizacionTest {

    @Test
    void seFacturaUnaVezMientrasEsteVigente() {
        Cotizacion c = conId(Cotizacion.crear(HOY, HOY.plusDays(15), EMPRESA, Moneda.SOLES, " Entrega en 3 días ",
                List.of(linea(GASEOSA, "3", "8.26"))), 12L);
        assertThat(c.referencia()).isEqualTo("COT-000012");
        assertThat(c.getTotales().getTotal()).isEqualByComparingTo("24.78");
        assertThat(c.getObservacion()).isEqualTo("Entrega en 3 días");
        assertThat(c.getLineas()).hasSize(1);
        assertThat(c.getFecha()).isEqualTo(HOY);
        assertThat(c.getValidaHasta()).isEqualTo(HOY.plusDays(15));
        assertThat(c.getMoneda()).isEqualTo(Moneda.SOLES);
        assertThat(c.getCliente()).isSameAs(EMPRESA);
        assertThat(c.vencida(HOY.plusDays(15))).isFalse();
        assertThat(c.vencida(HOY.plusDays(16))).isTrue();
        assertThatThrownBy(() -> c.facturar(50L, HOY.plusDays(16))).hasMessageContaining("venció");
        c.facturar(50L, HOY);
        assertThat(c.getEstado()).isEqualTo(EstadoCotizacion.FACTURADA);
        assertThat(c.getComprobanteId()).isEqualTo(50L);
        assertThatThrownBy(() -> c.facturar(51L, HOY)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(c::anular).hasMessageContaining("anula el comprobante");
    }

    @Test
    void anularYValidaciones() {
        Cotizacion c = Cotizacion.crear(HOY, HOY, null, null, null, List.of(linea(GASEOSA, "1", "1")));
        assertThat(c.getCliente().getNombre()).isEqualTo(ClienteComprobante.VARIOS);
        assertThat(c.getMoneda()).isEqualTo(Moneda.SOLES);
        c.anular();
        assertThat(c.getEstado()).isEqualTo(EstadoCotizacion.ANULADA);
        assertThat(c.vencida(HOY.plusDays(1))).as("una anulada no se muestra vencida").isFalse();
        assertThatThrownBy(c::anular).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> c.facturar(1L, HOY)).hasMessageContaining("anulada");
        var l = List.of(linea(GASEOSA, "1", "1"));
        assertThatThrownBy(() -> Cotizacion.crear(null, HOY, null, null, null, l)).hasMessageContaining("fecha");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY.minusDays(1), null, null, null, l)).hasMessageContaining("anterior");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY.plusDays(91), null, null, null, l)).hasMessageContaining("90 días");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY, null, null, null, List.of())).hasMessageContaining("al menos");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY, null, null, "x".repeat(301), l)).hasMessageContaining("300");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY, null, null, null, java.util.Collections.nCopies(201, l.get(0))))
                .hasMessageContaining("200 líneas");
        assertThatThrownBy(() -> Cotizacion.crear(HOY, HOY, null, null, null,
                List.of(LineaNueva.de(Concepto.libre("Servicio", GASEOSA.afectacion()), java.math.BigDecimal.ONE, java.math.BigDecimal.ONE))))
                .hasMessageContaining("elige el producto");
    }

    @Test
    void envioDeCorreo() {
        EnvioCorreo e = EnvioCorreo.programar(100L, " rosa@test.pe ");
        assertThat(e.getDestinatario()).isEqualTo("rosa@test.pe");
        assertThat(e.getComprobanteId()).isEqualTo(100L);
        assertThat(e.getEstado()).isEqualTo(EnvioCorreo.Estado.PENDIENTE);
        e.fallo("x".repeat(600));
        assertThat(e.getUltimoError()).hasSize(500);
        e.fallo(null);
        assertThat(e.getUltimoError()).isEqualTo("Error desconocido");
        assertThat(e.getIntentos()).isEqualTo(2);
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 10, 0);
        e.enviado(ahora);
        assertThat(e.getEstado()).isEqualTo(EnvioCorreo.Estado.ENVIADO);
        assertThat(e.getEnviadoEn()).isEqualTo(ahora);
        assertThat(e.getUltimoError()).isNull();
        assertThat(e.getIntentos()).isEqualTo(3);
        assertThatThrownBy(() -> EnvioCorreo.programar(1L, "no-es-correo")).hasMessageContaining("no es válido");
        assertThatThrownBy(() -> EnvioCorreo.programar(1L, " ")).hasMessageContaining("Indica el correo");
    }
}
