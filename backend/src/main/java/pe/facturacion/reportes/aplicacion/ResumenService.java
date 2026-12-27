package pe.facturacion.reportes.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.tesoreria.aplicacion.CarteraService;
import pe.facturacion.tesoreria.aplicacion.OperacionService;
import pe.facturacion.tesoreria.dominio.AntiguedadSaldos;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.dominio.TipoOperacion;
import pe.facturacion.ventas.aplicacion.ConsultaVentas;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Resumen del día para el inicio: ventas de hoy y del mes, cobros y pagos de hoy, y lo pendiente por cobrar y
 * por pagar (con lo vencido). Cada sección es null si el rol no la puede ver.
 */
@Service
public class ResumenService {

    public record Resumen(LocalDate hoy, List<ConsultaVentas.Total> ventasHoy, List<ConsultaVentas.Total> ventasMes,
                          List<OperacionService.Total> cobrosHoy, AntiguedadSaldos.Resultado porCobrar,
                          List<OperacionService.Total> pagosHoy, AntiguedadSaldos.Resultado porPagar) {}

    private final ConsultaVentas ventas;
    private final CarteraService cuentas;
    private final OperacionService operaciones;
    private final ContextoUsuario contexto;
    private final PoliticaReportes politica;
    private final Clock clock;

    public ResumenService(ConsultaVentas ventas, CarteraService cuentas, OperacionService operaciones,
                          ContextoUsuario contexto, PoliticaReportes politica, Clock clock) {
        this.ventas = ventas;
        this.cuentas = cuentas;
        this.operaciones = operaciones;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Resumen resumen() {
        contexto.empresaId();
        UsuarioActual u = contexto.usuario();
        LocalDate hoy = LocalDate.now(clock);
        boolean v = politica.veVentas(u);
        boolean p = politica.vePagos(u);
        return new Resumen(hoy,
                v ? ventas.totales(hoy, hoy) : null,
                v ? ventas.totales(hoy.withDayOfMonth(1), hoy) : null,
                v ? operaciones.totales(TipoOperacion.COBRO, hoy, hoy) : null,
                v ? cuentas.antiguedad(TipoCuenta.COBRAR, hoy) : null,
                p ? operaciones.totales(TipoOperacion.PAGO, hoy, hoy) : null,
                p ? cuentas.antiguedad(TipoCuenta.PAGAR, hoy) : null);
    }
}
