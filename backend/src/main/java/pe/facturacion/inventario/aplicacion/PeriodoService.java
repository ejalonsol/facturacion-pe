package pe.facturacion.inventario.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.inventario.dominio.PeriodoInventario;
import pe.facturacion.inventario.infra.PeriodoRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Cierre mensual del inventario. Los meses se cierran en orden (el primero, cualquiera hasta el actual) y
 * solo se reabre el último cerrado, así «cerrado hasta» es siempre un único mes.
 */
@Service
public class PeriodoService {

    public record Estado(Optional<YearMonth> cerradoHasta, YearMonth siguienteACerrar, List<PeriodoInventario> historial) {}

    private final PeriodoRepository periodos;
    private final CalendarioInventario calendario;
    private final ContextoUsuario contexto;
    private final PoliticaInventario politica;
    private final Clock clock;

    public PeriodoService(PeriodoRepository periodos, CalendarioInventario calendario, ContextoUsuario contexto,
                          PoliticaInventario politica, Clock clock) {
        this.periodos = periodos;
        this.calendario = calendario;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Estado estado() {
        contexto.empresaId();
        politica.comprobarConsultaValorizada(contexto.usuario());
        Optional<YearMonth> hasta = calendario.cerradoHasta();
        YearMonth siguiente = hasta.map(m -> m.plusMonths(1)).orElse(YearMonth.now(clock).minusMonths(1));
        return new Estado(hasta, siguiente, periodos.findAllByOrderByAnioDescMesDesc());
    }

    @Transactional
    public PeriodoInventario cerrar(YearMonth mes) {
        UsuarioActual u = usuario();
        politica.comprobarCierre(u);
        if (mes == null) throw new ReglaNegocioException("Indica el mes");
        if (mes.isAfter(YearMonth.now(clock))) throw new ReglaNegocioException("No se puede cerrar un mes futuro");
        calendario.cerradoHasta().ifPresent(hasta -> {
            if (!mes.equals(hasta.plusMonths(1))) {
                throw new ConflictoException("Los meses se cierran en orden: el siguiente es "
                        + hasta.plusMonths(1).format(CalendarioInventario.MES));
            }
        });
        PeriodoInventario p = periodos.findByAnioAndMes(mes.getYear(), mes.getMonthValue())
                .orElseGet(() -> periodos.save(PeriodoInventario.de(mes)));
        p.cerrar(u.id(), LocalDateTime.now(clock));
        return p;
    }

    @Transactional
    public PeriodoInventario reabrir(YearMonth mes) {
        UsuarioActual u = usuario();
        politica.comprobarReapertura(u);
        YearMonth ultimo = calendario.cerradoHasta().orElseThrow(() -> new ConflictoException("No hay meses cerrados"));
        if (!ultimo.equals(mes)) {
            throw new ConflictoException("Solo se reabre el último mes cerrado: " + ultimo.format(CalendarioInventario.MES));
        }
        PeriodoInventario p = periodos.findByAnioAndMes(mes.getYear(), mes.getMonthValue()).orElseThrow();
        p.reabrir(u.id(), LocalDateTime.now(clock));
        return p;
    }

    private UsuarioActual usuario() {
        contexto.empresaId();
        return contexto.usuario();
    }
}
