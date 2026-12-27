package pe.facturacion.tesoreria.dominio;

import pe.facturacion.common.dominio.Moneda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Antigüedad de saldos a una fecha de corte: lo pendiente de cada vencimiento, en tramos por los días que
 * lleva vencido (por vencer, 1 a 30, 31 a 60, 61 a 90 y más de 90), agrupado por tercero y moneda.
 * Clase pura: recibe las cuentas y no consulta nada.
 */
public final class AntiguedadSaldos {

    /** Tramos de un saldo; vencido es la suma de los cuatro últimos. */
    public record Tramos(BigDecimal porVencer, BigDecimal d1a30, BigDecimal d31a60, BigDecimal d61a90,
                         BigDecimal mas90) {

        static final Tramos CERO = new Tramos(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO);

        static Tramos de(long diasVencido, BigDecimal monto) {
            if (diasVencido <= 0) return new Tramos(monto, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
            if (diasVencido <= 30) return new Tramos(BigDecimal.ZERO, monto, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
            if (diasVencido <= 60) return new Tramos(BigDecimal.ZERO, BigDecimal.ZERO, monto, BigDecimal.ZERO, BigDecimal.ZERO);
            if (diasVencido <= 90) return new Tramos(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, monto, BigDecimal.ZERO);
            return new Tramos(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, monto);
        }

        Tramos mas(Tramos o) {
            return new Tramos(porVencer.add(o.porVencer), d1a30.add(o.d1a30), d31a60.add(o.d31a60),
                    d61a90.add(o.d61a90), mas90.add(o.mas90));
        }

        public BigDecimal vencido() {
            return d1a30.add(d31a60).add(d61a90).add(mas90);
        }

        public BigDecimal total() {
            return porVencer.add(vencido());
        }
    }

    /** Lo que debe (o se le debe a) un tercero en una moneda. */
    public record Fila(String documento, String nombre, Moneda moneda, int comprobantes, Tramos tramos,
                       long diasMaximoVencido) {}

    public record Resultado(LocalDate corte, List<Fila> filas, Map<Moneda, Tramos> totales) {}

    private AntiguedadSaldos() {}

    /** Solo cuentas vigentes con saldo pendiente; las pagadas o con saldo a favor no aparecen. */
    public static Resultado calcular(List<Cuenta> cuentas, LocalDate corte) {
        Map<String, Fila> porTercero = new LinkedHashMap<>();
        Map<Moneda, Tramos> totales = new LinkedHashMap<>();
        for (Cuenta c : cuentas) {
            if (!c.pendiente()) continue;
            Tramos t = Tramos.CERO;
            long maximo = 0;
            for (Cuenta.Pendiente p : c.pendientes()) {
                if (p.pendiente().signum() <= 0) continue;
                long dias = ChronoUnit.DAYS.between(p.fecha(), corte);
                t = t.mas(Tramos.de(dias, p.pendiente()));
                maximo = Math.max(maximo, dias);
            }
            String clave = (c.getTerceroDocumento() == null ? "#" + c.getTerceroNombre() : c.getTerceroDocumento())
                    + "|" + c.getMoneda().codigo();
            Tramos delaCuenta = t;
            long max = maximo;
            porTercero.merge(clave, new Fila(c.getTerceroDocumento(), c.getTerceroNombre(), c.getMoneda(), 1, t, maximo),
                    (a, b) -> new Fila(a.documento(), a.nombre(), a.moneda(), a.comprobantes() + 1,
                            a.tramos().mas(delaCuenta), Math.max(a.diasMaximoVencido(), max)));
            totales.merge(c.getMoneda(), t, Tramos::mas);
        }
        List<Fila> filas = new ArrayList<>(porTercero.values());
        filas.sort(Comparator.comparing((Fila f) -> f.moneda().ordinal())
                .thenComparing(f -> f.tramos().vencido(), Comparator.reverseOrder())
                .thenComparing(f -> f.tramos().total(), Comparator.reverseOrder())
                .thenComparing(Fila::nombre));
        return new Resultado(corte, filas, totales);
    }
}
