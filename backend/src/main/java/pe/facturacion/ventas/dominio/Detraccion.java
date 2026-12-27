package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Detracción del SPOT: el cliente deposita este monto en la cuenta del Banco de la Nación de la empresa
 * y le paga el resto. Aplica a una factura con un bien o servicio sujeto (catálogo 54) cuyo importe total
 * en soles supera el umbral; el monto va en soles y sin céntimos.
 */
@Embeddable
public class Detraccion {

    private static final BigDecimal CIEN = new BigDecimal("100");

    @Column(name = "detraccion_codigo", columnDefinition = "char(3)")
    private CodigoDetraccion codigo;

    @Column(name = "detraccion_porcentaje", precision = 5, scale = 2)
    private BigDecimal porcentaje;

    @Column(name = "detraccion_monto", precision = 14, scale = 2)
    private BigDecimal monto;

    @Column(name = "detraccion_cuenta", length = 20)
    private String cuenta;

    protected Detraccion() {}

    /** @return null si la operación no está sujeta */
    public static Detraccion calcular(TipoComprobante tipo, Collection<DetalleLinea> lineas, BigDecimal totalSoles,
                                      String cuenta) {
        if (tipo != TipoComprobante.FACTURA) return null;
        List<CodigoDetraccion> codigos = lineas.stream().map(DetalleLinea::getDetraccion)
                .filter(Objects::nonNull).distinct().toList();
        if (codigos.isEmpty()) return null;
        if (codigos.size() > 1) {
            throw new ReglaNegocioException("Una factura con detracción lleva un solo tipo de bien o servicio sujeto: emite una por cada tipo");
        }
        CodigoDetraccion c = codigos.get(0);
        if (totalSoles.compareTo(c.umbral()) <= 0) return null;
        if (cuenta == null || cuenta.isBlank()) {
            throw new ReglaNegocioException("La operación tiene detracción: registra la cuenta del Banco de la Nación en Mi empresa");
        }
        Detraccion d = new Detraccion();
        d.codigo = c;
        d.porcentaje = c.porcentaje().setScale(2, RoundingMode.HALF_UP);
        d.monto = totalSoles.multiply(c.porcentaje()).divide(CIEN, 0, RoundingMode.HALF_UP).setScale(2, RoundingMode.UNNECESSARY);
        d.cuenta = cuenta;
        return d;
    }

    public CodigoDetraccion getCodigo() { return codigo; }
    public BigDecimal getPorcentaje() { return porcentaje; }
    public BigDecimal getMonto() { return monto; }
    public String getCuenta() { return cuenta; }
}
