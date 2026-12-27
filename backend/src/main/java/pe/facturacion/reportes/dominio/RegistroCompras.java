package pe.facturacion.reportes.dominio;

import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.LineaCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Formato 8.1, Registro de Compras, de un mes: las compras registradas (no anuladas) con fecha de emisión en
 * el mes, en soles. En una factura, la base y el IGV de los productos gravados van como adquisiciones
 * gravadas (crédito fiscal); el resto, y todo el importe de una boleta, como adquisiciones no gravadas.
 */
public final class RegistroCompras {

    public record Fila(int correlativo, LocalDate fechaEmision, LocalDate fechaVencimiento, String tipo, String serie,
                       int numero, String tipoDocumento, String documento, String proveedor, BigDecimal baseGravada,
                       BigDecimal igv, BigDecimal noGravada, BigDecimal total, String moneda, BigDecimal tipoCambio) {}

    public record Totales8(BigDecimal baseGravada, BigDecimal igv, BigDecimal noGravada, BigDecimal total) {}

    public record Resultado(YearMonth periodo, List<Fila> filas, Totales8 totales) {}

    private RegistroCompras() {}

    public static Resultado de(YearMonth periodo, List<ComprobanteCompra> compras) {
        List<Fila> filas = new ArrayList<>();
        BigDecimal tb = BigDecimal.ZERO, ti = BigDecimal.ZERO, tn = BigDecimal.ZERO, tt = BigDecimal.ZERO;
        int n = 0;
        for (ComprobanteCompra c : compras) {
            BigDecimal base = BigDecimal.ZERO;
            if (c.getTipo().daCreditoFiscal()) {
                for (LineaCompra l : c.getLineas()) if (l.getIgv().signum() > 0) base = base.add(l.getBase());
            }
            BigDecimal igv = c.getTipo().daCreditoFiscal() ? c.getTotalIgv() : BigDecimal.ZERO;
            BigDecimal sBase = Soles.de(base, c.getMoneda(), c.getTipoCambio());
            BigDecimal sIgv = Soles.de(igv, c.getMoneda(), c.getTipoCambio());
            BigDecimal sTotal = Soles.de(c.getTotal(), c.getMoneda(), c.getTipoCambio());
            BigDecimal sNoGravada = sTotal.subtract(sBase).subtract(sIgv); // cuadra con el total ya convertido
            tb = tb.add(sBase);
            ti = ti.add(sIgv);
            tn = tn.add(sNoGravada);
            tt = tt.add(sTotal);
            filas.add(new Fila(++n, c.getFechaEmision(), c.getFechaVencimiento(), c.getTipo().codigo(), c.getSerie(),
                    c.getNumero(), c.getProveedorTipoDocumento().codigo(), c.getProveedorDocumento(),
                    c.getProveedorNombre(), sBase, sIgv, sNoGravada, sTotal, c.getMoneda().codigo(), c.getTipoCambio()));
        }
        return new Resultado(periodo, filas, new Totales8(tb, ti, tn, tt));
    }

    public static Hoja hoja(Resultado r, String ruc, String razonSocial) {
        List<Hoja.Columna> cols = List.of(
                RegistroVentas.col("Correlativo", Hoja.Tipo.TEXTO, 11), RegistroVentas.col("Fecha de emisión", Hoja.Tipo.FECHA, 12),
                RegistroVentas.col("Fecha de vencimiento", Hoja.Tipo.FECHA, 12), RegistroVentas.col("Tipo", Hoja.Tipo.TEXTO, 6),
                RegistroVentas.col("Serie", Hoja.Tipo.TEXTO, 7), RegistroVentas.col("Número", Hoja.Tipo.TEXTO, 10),
                RegistroVentas.col("Tipo doc.", Hoja.Tipo.TEXTO, 7), RegistroVentas.col("N.º documento", Hoja.Tipo.TEXTO, 14),
                RegistroVentas.col("Proveedor", Hoja.Tipo.TEXTO, 36),
                RegistroVentas.col("Base imponible (adquisiciones gravadas)", Hoja.Tipo.IMPORTE, 16),
                RegistroVentas.col("IGV", Hoja.Tipo.IMPORTE, 13),
                RegistroVentas.col("Adquisiciones no gravadas", Hoja.Tipo.IMPORTE, 14),
                RegistroVentas.col("Importe total", Hoja.Tipo.IMPORTE, 14), RegistroVentas.col("Moneda", Hoja.Tipo.TEXTO, 7),
                RegistroVentas.col("Tipo de cambio", Hoja.Tipo.TIPO_CAMBIO, 9));
        List<List<Object>> filas = new ArrayList<>();
        for (Fila f : r.filas()) {
            filas.add(Arrays.asList(f.correlativo(), f.fechaEmision(), f.fechaVencimiento(), f.tipo(), f.serie(), f.numero(),
                    f.tipoDocumento(), f.documento(), f.proveedor(), f.baseGravada(), f.igv(), f.noGravada(), f.total(),
                    f.moneda(), f.tipoCambio()));
        }
        Totales8 t = r.totales();
        List<Object> totales = Arrays.asList(null, null, null, null, null, null, null, null, "TOTALES",
                t.baseGravada(), t.igv(), t.noGravada(), t.total(), null, null);
        return new Hoja("Registro de Compras", List.of("FORMATO 8.1: REGISTRO DE COMPRAS", "PERIODO: " + r.periodo(),
                "RUC: " + ruc, "APELLIDOS Y NOMBRES, DENOMINACIÓN O RAZÓN SOCIAL: " + razonSocial, "Importes en soles"),
                cols, filas, totales);
    }
}
