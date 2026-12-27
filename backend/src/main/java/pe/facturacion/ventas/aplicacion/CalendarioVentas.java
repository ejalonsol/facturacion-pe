package pe.facturacion.ventas.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.ReglaNegocioException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * La fecha de emisión no puede ser futura ni más antigua que el plazo de la empresa
 * (días de emisión atrasada; el plazo vigente de SUNAT se fija en la fase 7).
 */
@Component
public class CalendarioVentas {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Clock clock;

    public CalendarioVentas(Clock clock) {
        this.clock = clock;
    }

    public LocalDate hoy() {
        return LocalDate.now(clock);
    }

    public void comprobarEmision(LocalDate fecha, int diasAtrasada) {
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha de emisión");
        LocalDate hoy = hoy();
        if (fecha.isAfter(hoy)) throw new ReglaNegocioException("La fecha de emisión no puede ser futura");
        LocalDate minima = hoy.minusDays(diasAtrasada);
        if (fecha.isBefore(minima)) {
            throw new ReglaNegocioException(diasAtrasada == 0 ? "La fecha de emisión es la de hoy"
                    : "La fecha de emisión no puede ser anterior al " + minima.format(DIA)
                    + " (" + diasAtrasada + " días; se cambia en Mi empresa)");
        }
    }
}
