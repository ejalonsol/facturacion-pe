package pe.facturacion.tesoreria.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.tesoreria.dominio.Cuentas.CLIENTE;
import static pe.facturacion.tesoreria.dominio.Cuentas.DIA;
import static pe.facturacion.tesoreria.dominio.Cuentas.EFECTIVO;
import static pe.facturacion.tesoreria.dominio.Cuentas.OTRO;
import static pe.facturacion.tesoreria.dominio.Cuentas.contado;
import static pe.facturacion.tesoreria.dominio.Cuentas.credito;
import static pe.facturacion.tesoreria.dominio.Cuentas.d;

class OperacionTesoreriaTest {

    @Test
    void unCobroParcialAVariosComprobantesDelMismoCliente() {
        Cuenta a = credito(1);
        Cuenta b = contado(2, TipoCuenta.COBRAR, CLIENTE, Moneda.SOLES, "50");
        var aplicar = List.of(new OperacionTesoreria.Aplicar(a, d("120")), new OperacionTesoreria.Aplicar(b, d("50")));
        OperacionTesoreria o = OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA.plusDays(1),
                new PagoInmediato(MedioPago.TRANSFERENCIA, " 00123 "), "  abono  ", aplicar, false);
        assertThat(o.getTotal()).isEqualByComparingTo("170");
        assertThat(o.getMedio()).isEqualTo(MedioPago.TRANSFERENCIA);
        assertThat(o.getNumeroOperacion()).isEqualTo("00123");
        assertThat(o.getObservacion()).isEqualTo("abono");
        assertThat(o.getTerceroDocumento()).isEqualTo(CLIENTE.documento());
        assertThat(o.getTerceroNombre()).isEqualTo(CLIENTE.nombre());
        assertThat(o.getMoneda()).isEqualTo(Moneda.SOLES);
        assertThat(o.getFecha()).isEqualTo(DIA.plusDays(1));
        assertThat(o.isInmediata()).isFalse();
        assertThat(o.getEstado()).isEqualTo(EstadoOperacion.VIGENTE);
        assertThat(o.getAplicaciones()).extracting(AplicacionOperacion::getReferencia)
                .containsExactly(a.getReferencia(), b.getReferencia());
        assertThat(o.getAplicaciones()).extracting(AplicacionOperacion::getNumero).containsExactly(1, 2);
        assertThat(o.getAplicaciones().get(0).getCuentaId()).isEqualTo(1L);
        assertThat(o.getAplicaciones().get(0).getMonto()).isEqualByComparingTo("120");

        assertThatThrownBy(() -> o.aplicar(aplicar)).hasMessageContaining("Guarda");
        conId(o, 77L).aplicar(aplicar);
        assertThat(a.saldo()).isEqualByComparingTo("180");
        assertThat(b.pendiente()).isFalse();

        o.anular(" error de digitación ");
        assertThat(o.getEstado()).isEqualTo(EstadoOperacion.ANULADA);
        assertThat(o.getMotivoAnulacion()).isEqualTo("error de digitación");
        assertThatThrownBy(() -> o.anular("otra vez")).hasMessageContaining("ya está anulado");
    }

    @Test
    void validaLoQueSeAplica() {
        Cuenta a = credito(1);
        var una = List.of(new OperacionTesoreria.Aplicar(a, d("1")));
        assertThatThrownBy(() -> OperacionTesoreria.registrar(null, DIA, EFECTIVO, null, una, false)).hasMessageContaining("cobro o un pago");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, null, EFECTIVO, null, una, false)).hasMessageContaining("fecha");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, null, null, una, false)).hasMessageContaining("medio");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null, List.of(), false)).hasMessageContaining("al menos");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                Collections.nCopies(51, una.get(0)), false)).hasMessageContaining("50");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                List.of(una.get(0), una.get(0)), false)).hasMessageContaining("repetido");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                List.of(una.get(0), new OperacionTesoreria.Aplicar(contado(2, TipoCuenta.COBRAR, CLIENTE, Moneda.DOLARES, "5"), d("1"))), false))
                .hasMessageContaining("misma moneda");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                List.of(una.get(0), new OperacionTesoreria.Aplicar(contado(2, TipoCuenta.COBRAR, OTRO, Moneda.SOLES, "5"), d("1"))), false))
                .hasMessageContaining("mismo cliente");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.PAGO, DIA, EFECTIVO, null,
                List.of(una.get(0), new OperacionTesoreria.Aplicar(contado(2, TipoCuenta.PAGAR, OTRO, Moneda.SOLES, "5"), d("1"))), false))
                .hasMessageContaining("mismo proveedor");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null,
                List.of(new OperacionTesoreria.Aplicar(a, d("0"))), false)).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, "x".repeat(301), una, false))
                .hasMessageContaining("300");
        OperacionTesoreria o = OperacionTesoreria.registrar(TipoOperacion.COBRO, DIA, EFECTIVO, null, una, true);
        assertThat(o.isInmediata()).isTrue();
        assertThatThrownBy(() -> o.anular(" ")).hasMessageContaining("motivo");
        assertThatThrownBy(() -> o.anular("x".repeat(301))).hasMessageContaining("300");
        assertThat(TipoOperacion.COBRO.nombre()).isEqualTo("cobro");
        assertThat(new PagoInmediato(MedioPago.EFECTIVO, " ").numeroOperacion()).isNull();
        assertThatThrownBy(() -> new PagoInmediato(null, null)).hasMessageContaining("medio");
        assertThatThrownBy(() -> new PagoInmediato(MedioPago.EFECTIVO, "9".repeat(41))).hasMessageContaining("40");
        assertThat(new MedioPago.Conversor().convertToEntityAttribute("999")).isEqualTo(MedioPago.BILLETERA);
    }
}
