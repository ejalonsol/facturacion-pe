package pe.facturacion.reportes.dominio;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cuota;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.Totales;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Formato 14.1, Registro de Ventas e Ingresos, de un mes:
 * <ul>
 *   <li>todos los comprobantes con fecha de emisión en el mes, emitidos o anulados, en orden de fecha, tipo,
 *       serie y número;</li>
 *   <li>importes en soles (por el tipo de cambio del comprobante); las notas de crédito, en negativo;</li>
 *   <li>un anulado conserva su número con importes en cero, para que la numeración no tenga huecos;</li>
 *   <li>las notas llevan la fecha, el tipo, la serie y el número del comprobante que modifican.</li>
 * </ul>
 */
public final class RegistroVentas {

    public record Fila(int correlativo, LocalDate fechaEmision, LocalDate fechaVencimiento, String tipo, String serie,
                       int numero, String tipoDocumento, String documento, String cliente, BigDecimal exportacion,
                       BigDecimal baseGravada, BigDecimal exonerada, BigDecimal inafecta, BigDecimal igv,
                       BigDecimal total, String moneda, BigDecimal tipoCambio, LocalDate referenciaFecha,
                       String referenciaTipo, String referenciaSerie, Integer referenciaNumero, String estado) {}

    public record Totales14(BigDecimal exportacion, BigDecimal baseGravada, BigDecimal exonerada, BigDecimal inafecta,
                            BigDecimal igv, BigDecimal total) {}

    public record Resultado(YearMonth periodo, List<Fila> filas, Totales14 totales) {}

    private RegistroVentas() {}

    /** @param referencias los comprobantes que modifican las notas, por id */
    public static Resultado de(YearMonth periodo, List<ComprobanteVenta> comprobantes,
                               Map<Long, ComprobanteVenta> referencias) {
        List<Fila> filas = new ArrayList<>();
        BigDecimal[] t = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        int n = 0;
        for (ComprobanteVenta c : comprobantes) {
            boolean anulado = c.getEstado() == EstadoComprobante.ANULADO;
            int signo = c.getTipo() == TipoComprobante.NOTA_CREDITO ? -1 : 1;
            Totales x = c.getTotales();
            BigDecimal[] v = {
                    importe(x.getOpExportacion(), c, anulado, signo), importe(x.getOpGravadas(), c, anulado, signo),
                    importe(x.getOpExoneradas(), c, anulado, signo), importe(x.getOpInafectas(), c, anulado, signo),
                    importe(x.getIgv(), c, anulado, signo), importe(x.getTotal(), c, anulado, signo)};
            for (int i = 0; i < v.length; i++) t[i] = t[i].add(v[i]);
            ComprobanteVenta ref = c.getReferenciaId() == null ? null : referencias.get(c.getReferenciaId());
            var cli = c.getCliente();
            filas.add(new Fila(++n, c.getFechaEmision(), vencimiento(c), c.getTipo().codigo(), c.getSerie(), c.getNumero(),
                    cli.getTipoDocumento() == null ? "0" : cli.getTipoDocumento().codigo(),
                    cli.getDocumento() == null ? "-" : cli.getDocumento(), cli.getNombre(),
                    v[0], v[1], v[2], v[3], v[4], v[5], c.getMoneda().codigo(), c.getTipoCambio(),
                    ref == null ? null : ref.getFechaEmision(), ref == null ? null : ref.getTipo().codigo(),
                    ref == null ? null : ref.getSerie(), ref == null ? null : ref.getNumero(),
                    anulado ? "ANULADO" : "EMITIDO"));
        }
        return new Resultado(periodo, filas, new Totales14(t[0], t[1], t[2], t[3], t[4], t[5]));
    }

    private static BigDecimal importe(BigDecimal valor, ComprobanteVenta c, boolean anulado, int signo) {
        if (anulado) return BigDecimal.ZERO.setScale(2);
        BigDecimal s = Soles.de(valor, c.getMoneda(), c.getTipoCambio());
        return signo < 0 ? s.negate() : s;
    }

    /** Al crédito, la fecha de la última cuota; al contado no tiene. */
    private static LocalDate vencimiento(ComprobanteVenta c) {
        if (c.getFormaPago() != FormaPago.CREDITO) return null;
        return c.getCuotas().stream().map(Cuota::getFechaVencimiento).max(LocalDate::compareTo).orElse(null);
    }

    /** La hoja del Excel, con la cabecera que pide SUNAT. */
    public static Hoja hoja(Resultado r, String ruc, String razonSocial) {
        List<Hoja.Columna> cols = List.of(
                col("Correlativo", Hoja.Tipo.TEXTO, 11), col("Fecha de emisión", Hoja.Tipo.FECHA, 12),
                col("Fecha de vencimiento", Hoja.Tipo.FECHA, 12), col("Tipo", Hoja.Tipo.TEXTO, 6),
                col("Serie", Hoja.Tipo.TEXTO, 7), col("Número", Hoja.Tipo.TEXTO, 10),
                col("Tipo doc.", Hoja.Tipo.TEXTO, 7), col("N.º documento", Hoja.Tipo.TEXTO, 14),
                col("Cliente", Hoja.Tipo.TEXTO, 36), col("Valor de exportación", Hoja.Tipo.IMPORTE, 14),
                col("Base imponible gravada", Hoja.Tipo.IMPORTE, 14), col("Exonerada", Hoja.Tipo.IMPORTE, 13),
                col("Inafecta", Hoja.Tipo.IMPORTE, 13), col("IGV", Hoja.Tipo.IMPORTE, 13),
                col("Importe total", Hoja.Tipo.IMPORTE, 14), col("Moneda", Hoja.Tipo.TEXTO, 7),
                col("Tipo de cambio", Hoja.Tipo.TIPO_CAMBIO, 9), col("Ref. fecha", Hoja.Tipo.FECHA, 12),
                col("Ref. tipo", Hoja.Tipo.TEXTO, 7), col("Ref. serie", Hoja.Tipo.TEXTO, 7),
                col("Ref. número", Hoja.Tipo.TEXTO, 10), col("Estado", Hoja.Tipo.TEXTO, 10));
        List<List<Object>> filas = new ArrayList<>();
        for (Fila f : r.filas()) {
            filas.add(Arrays.asList(f.correlativo(), f.fechaEmision(), f.fechaVencimiento(), f.tipo(), f.serie(),
                    f.numero(), f.tipoDocumento(), f.documento(), f.cliente(), f.exportacion(), f.baseGravada(),
                    f.exonerada(), f.inafecta(), f.igv(), f.total(), f.moneda(), f.tipoCambio(), f.referenciaFecha(),
                    f.referenciaTipo(), f.referenciaSerie(), f.referenciaNumero(), f.estado()));
        }
        Totales14 t = r.totales();
        List<Object> totales = Arrays.asList(null, null, null, null, null, null, null, null, "TOTALES",
                t.exportacion(), t.baseGravada(), t.exonerada(), t.inafecta(), t.igv(), t.total(), null, null, null,
                null, null, null, null);
        return new Hoja("Registro de Ventas", List.of("FORMATO 14.1: REGISTRO DE VENTAS E INGRESOS",
                "PERIODO: " + r.periodo(), "RUC: " + ruc,
                "APELLIDOS Y NOMBRES, DENOMINACIÓN O RAZÓN SOCIAL: " + razonSocial,
                "Importes en soles"), cols, filas, totales);
    }

    static Hoja.Columna col(String nombre, Hoja.Tipo tipo, int ancho) {
        return new Hoja.Columna(nombre, tipo, ancho);
    }
}
