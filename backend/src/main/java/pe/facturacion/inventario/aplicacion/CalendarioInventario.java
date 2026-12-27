package pe.facturacion.inventario.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.inventario.dominio.PeriodoInventario;
import pe.facturacion.inventario.infra.PeriodoRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Qué fechas admiten movimientos: no futuras y posteriores al último mes cerrado. Los meses se cierran en
 * orden, así que el último cerrado marca hasta dónde está cerrado el inventario.
 */
@Component
public class CalendarioInventario {

    static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

    private final PeriodoRepository periodos;
    private final Clock clock;

    public CalendarioInventario(PeriodoRepository periodos, Clock clock) {
        this.periodos = periodos;
        this.clock = clock;
    }

    public Optional<YearMonth> cerradoHasta() {
        return periodos.findFirstByCerradoTrueOrderByAnioDescMesDesc().map(PeriodoInventario::mes);
    }

    public LocalDate hoy() {
        return LocalDate.now(clock);
    }

    public void comprobarFecha(LocalDate fecha) {
        if (fecha.isAfter(hoy())) throw new ReglaNegocioException("La fecha no puede ser futura");
        cerradoHasta().ifPresent(mes -> {
            if (!fecha.isAfter(mes.atEndOfMonth())) {
                throw new ReglaNegocioException("El inventario está cerrado hasta " + mes.format(MES)
                        + ": no se aceptan movimientos con fecha " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            }
        });
    }
}
