package pe.facturacion.tesoreria.aplicacion;

import pe.facturacion.common.dominio.Moneda;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.tesoreria.dominio.AplicacionOperacion;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.EstadoOperacion;
import pe.facturacion.tesoreria.dominio.OperacionTesoreria;
import pe.facturacion.tesoreria.dominio.TipoOperacion;
import pe.facturacion.tesoreria.infra.CuentaRepository;
import pe.facturacion.tesoreria.infra.OperacionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cobros y pagos de la empresa activa. Bloquea las cuentas (en orden de id) antes de leer su saldo, así dos
 * cobros a la vez no pasan del saldo; anular devuelve el monto a cada cuenta.
 */
@Service
public class OperacionService {

    public record Aplicacion(Long cuentaId, BigDecimal monto) {}

    /** Lo cobrado o pagado en una moneda. */
    public record Total(Moneda moneda, BigDecimal monto, long operaciones) {}

    public record NuevaOperacion(TipoOperacion tipo, LocalDate fecha, PagoInmediato medio, String observacion,
                                 List<Aplicacion> aplicaciones) {}

    private final OperacionRepository operaciones;
    private final CuentaRepository cuentas;
    private final ContextoUsuario contexto;
    private final PoliticaTesoreria politica;
    private final Clock clock;

    public OperacionService(OperacionRepository operaciones, CuentaRepository cuentas, ContextoUsuario contexto,
                            PoliticaTesoreria politica, Clock clock) {
        this.operaciones = operaciones;
        this.cuentas = cuentas;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<OperacionTesoreria> listar(TipoOperacion tipo, String q, EstadoOperacion estado, LocalDate desde,
                                           LocalDate hasta, Pageable pageable) {
        permitir(tipo);
        Page<OperacionTesoreria> p = operaciones.buscar(tipo, Textos.patronBusqueda(q), estado, desde, hasta, pageable);
        p.forEach(OperacionTesoreria::getAplicaciones); // dentro de la transacción, en lotes
        return p;
    }

    /** Cobros o pagos vigentes con fecha en el rango, por moneda. */
    @Transactional(readOnly = true)
    public List<Total> totales(TipoOperacion tipo, LocalDate desde, LocalDate hasta) {
        permitir(tipo);
        return operaciones.totalesPorMoneda(tipo, desde, hasta).stream()
                .map(r -> new Total((Moneda) r[0], (BigDecimal) r[1], (Long) r[2])).toList();
    }

    @Transactional(readOnly = true)
    public OperacionTesoreria obtener(Long id) {
        OperacionTesoreria o = buscar(id);
        permitir(o.getTipo());
        o.getAplicaciones();
        return o;
    }

    @Transactional
    public OperacionTesoreria registrar(NuevaOperacion n) {
        if (n.tipo() == null) throw new ReglaNegocioException("Indica si es un cobro o un pago");
        permitir(n.tipo());
        if (n.fecha() != null && n.fecha().isAfter(LocalDate.now(clock))) {
            throw new ReglaNegocioException("La fecha del " + n.tipo().nombre() + " no puede ser futura");
        }
        if (n.aplicaciones() == null || n.aplicaciones().isEmpty()) throw new ReglaNegocioException("Elige al menos un comprobante");
        if (n.aplicaciones().stream().anyMatch(a -> a.cuentaId() == null)) throw new ReglaNegocioException("Elige el comprobante");
        Map<Long, Cuenta> bloqueadas = cuentas.paraActualizar(n.aplicaciones().stream().map(Aplicacion::cuentaId).toList())
                .stream().collect(Collectors.toMap(Cuenta::getId, Function.identity()));
        List<OperacionTesoreria.Aplicar> aplicar = n.aplicaciones().stream()
                .map(a -> {
                    Cuenta c = bloqueadas.get(a.cuentaId());
                    if (c == null) throw new NoEncontradoException("Comprobante");
                    return new OperacionTesoreria.Aplicar(c, a.monto());
                })
                .toList();
        OperacionTesoreria o = operaciones.save(OperacionTesoreria.registrar(n.tipo(), n.fecha(), n.medio(), n.observacion(),
                aplicar, false));
        o.aplicar(aplicar);
        return o;
    }

    /** El cobro o el pago de un comprobante al contado, por todo su saldo y en su fecha. */
    @Transactional(propagation = Propagation.MANDATORY)
    public OperacionTesoreria registrarInmediata(Cuenta cuenta, PagoInmediato medio) {
        TipoOperacion tipo = cuenta.getTipo().operacion();
        permitir(tipo);
        List<OperacionTesoreria.Aplicar> aplicar = List.of(new OperacionTesoreria.Aplicar(cuenta, cuenta.saldo()));
        OperacionTesoreria o = operaciones.save(OperacionTesoreria.registrar(tipo, cuenta.getFechaEmision(), medio, null,
                aplicar, true));
        o.aplicar(aplicar);
        return o;
    }

    @Transactional
    public OperacionTesoreria anular(Long id, Long version, String motivo) {
        OperacionTesoreria o = buscar(id);
        permitir(o.getTipo());
        o.comprobarVersion(version);
        o.anular(motivo);
        retirar(o);
        return o;
    }

    /**
     * Al anular un comprobante, también se anulan los cobros o pagos registrados con él al contado. Los demás
     * siguen vigentes, y la cuenta rechaza la anulación.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void anularInmediatas(Cuenta cuenta) {
        for (OperacionTesoreria o : operaciones.vigentesDeCuenta(cuenta.getId())) {
            if (!o.isInmediata() || o.getAplicaciones().size() != 1) continue;
            o.anular("Anulación de " + cuenta.getReferencia());
            cuenta.retirar(o.getTipo().abono(), o.getId());
        }
    }

    private void retirar(OperacionTesoreria o) {
        List<Long> ids = o.getAplicaciones().stream().map(AplicacionOperacion::getCuentaId).toList();
        for (Cuenta c : cuentas.paraActualizar(ids)) c.retirar(o.getTipo().abono(), o.getId());
    }

    private void permitir(TipoOperacion tipo) {
        contexto.empresaId();
        politica.comprobar(contexto.usuario(), tipo);
    }

    private OperacionTesoreria buscar(Long id) {
        return operaciones.findById(id).orElseThrow(() -> new NoEncontradoException("Cobro o pago"));
    }
}
