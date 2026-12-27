package pe.facturacion.tesoreria.dominio;

import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static pe.facturacion.Fixtures.conId;

/** Datos de prueba de tesorería. */
public final class Cuentas {

    public static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    public static final TerceroCuenta CLIENTE = new TerceroCuenta(3L, TipoDocumento.RUC, "20100070970", "Cliente SAC");
    public static final TerceroCuenta OTRO = new TerceroCuenta(4L, TipoDocumento.DNI, "45678912", "Rosa Quispe");
    public static final PagoInmediato EFECTIVO = new PagoInmediato(MedioPago.EFECTIVO, null);

    private Cuentas() {}

    /** Factura al crédito por 300 en 3 cuotas de 100: el 1, el 31 de diciembre y el 30 de enero. */
    public static Cuenta credito(long id) {
        return conId(Cuenta.abrir(TipoCuenta.COBRAR, id * 10, "01", "F001-0000000" + id, CLIENTE, Moneda.SOLES, DIA,
                new BigDecimal("300.00"), List.of(
                        new Cuenta.Parte(DIA.plusDays(60), new BigDecimal("100.00")),
                        new Cuenta.Parte(DIA, new BigDecimal("100.00")),
                        new Cuenta.Parte(DIA.plusDays(30), new BigDecimal("100.00")))), id);
    }

    public static Cuenta contado(long id, TipoCuenta tipo, TerceroCuenta tercero, Moneda moneda, String importe) {
        BigDecimal i = new BigDecimal(importe);
        return conId(Cuenta.abrir(tipo, id * 10, "01", "F001-0000000" + id, tercero, moneda, DIA, i,
                List.of(new Cuenta.Parte(DIA, i))), id);
    }

    public static BigDecimal d(String s) {
        return new BigDecimal(s);
    }
}
