package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static pe.facturacion.Fixtures.conId;

/** Datos de prueba de ventas. */
public final class Ventas {

    public static final LocalDate HOY = LocalDate.of(2026, 12, 15);

    public static final Concepto GASEOSA = new Concepto(9L, "GAS-500", "Gaseosa 500 ml", "NIU", AfectacionIgv.GRAVADO, true, null);
    public static final Concepto LIBRO = new Concepto(7L, "LIB-1", "Libro", "NIU", AfectacionIgv.EXONERADO, true, null);
    public static final Concepto ASESORIA = new Concepto(5L, "ASE", "Asesoría", "ZZ", AfectacionIgv.GRAVADO, false,
            CodigoDetraccion.OTROS_SERVICIOS_EMPRESARIALES);
    public static final Concepto FLETE = new Concepto(6L, "FLE", "Flete", "ZZ", AfectacionIgv.GRAVADO, false,
            CodigoDetraccion.TRANSPORTE_CARGA);

    public static final ClienteComprobante EMPRESA =
            ClienteComprobante.de(3L, TipoDocumento.RUC, "20100070970", "Cliente SAC", "Av. Lima 1", "c@test.pe");
    public static final ClienteComprobante PERSONA =
            ClienteComprobante.de(4L, TipoDocumento.DNI, "45678912", "Rosa Quispe", null, null);

    private Ventas() {}

    public static CabeceraVenta cabecera(TipoComprobante tipo, ClienteComprobante cliente) {
        return cabecera(tipo, cliente, Moneda.SOLES, BigDecimal.ONE, FormaPago.CONTADO);
    }

    public static CabeceraVenta cabecera(TipoComprobante tipo, ClienteComprobante cliente, Moneda moneda,
                                         BigDecimal tc, FormaPago forma) {
        return new CabeceraVenta(tipo, tipo == TipoComprobante.FACTURA ? "F001" : "B001", 1, HOY, cliente, moneda, tc,
                2L, forma, null, " ");
    }

    public static LineaNueva linea(Concepto c, String cantidad, String precio) {
        return LineaNueva.de(c, new BigDecimal(cantidad), new BigDecimal(precio));
    }

    /** Factura F001-1 emitida con id 100: 2 gaseosas a 8,26 y 1 libro a 30. */
    public static ComprobanteVenta factura() {
        return conId(ComprobanteVenta.emitir(cabecera(TipoComprobante.FACTURA, EMPRESA),
                List.of(linea(GASEOSA, "2", "8.26"), linea(LIBRO, "1", "30")), List.of(), null), 100L);
    }
}
