package pe.facturacion.tesoreria.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.tesoreria.dominio.AntiguedadSaldos;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.EstadoCuenta;
import pe.facturacion.tesoreria.dominio.OperacionTesoreria;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.infra.CuentaRepository;
import pe.facturacion.tesoreria.infra.OperacionRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Cuentas por cobrar y por pagar de la empresa activa, y su antigüedad de saldos. */
@Service
public class CarteraService {

    /** La cuenta con los cobros o pagos vigentes que se le aplicaron. */
    public record Detalle(Cuenta cuenta, List<OperacionTesoreria> operaciones) {}

    private final CuentaRepository cuentas;
    private final OperacionRepository operaciones;
    private final ContextoUsuario contexto;
    private final PoliticaTesoreria politica;
    private final Clock clock;

    public CarteraService(CuentaRepository cuentas, OperacionRepository operaciones, ContextoUsuario contexto,
                         PoliticaTesoreria politica, Clock clock) {
        this.cuentas = cuentas;
        this.operaciones = operaciones;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    /**
     * @param documento solo las del cliente o proveedor con ese documento
     * @param pendientes true: solo las que tienen saldo
     */
    @Transactional(readOnly = true)
    public Page<Cuenta> listar(TipoCuenta tipo, String q, String documento, Moneda moneda, boolean pendientes,
                               Pageable pageable) {
        permitir(tipo);
        Page<Cuenta> p = cuentas.buscar(tipo, Textos.patronBusqueda(q), Textos.limpio(documento), moneda,
                pendientes ? Boolean.TRUE : null, pageable);
        p.forEach(Cuenta::getVencimientos); // dentro de la transacción (en lotes), para el próximo vencimiento
        return p;
    }

    @Transactional(readOnly = true)
    public Detalle obtener(Long id) {
        Cuenta c = cuentas.findById(id).orElseThrow(() -> new NoEncontradoException("Cuenta"));
        permitir(c.getTipo());
        c.getVencimientos().size();
        c.getAbonos().size();
        List<OperacionTesoreria> ops = operaciones.vigentesDeCuenta(c.getId());
        ops.forEach(o -> o.getAplicaciones().size());
        return new Detalle(c, ops);
    }

    /** @param corte null: hoy */
    @Transactional(readOnly = true)
    public AntiguedadSaldos.Resultado antiguedad(TipoCuenta tipo, LocalDate corte) {
        permitir(tipo);
        return AntiguedadSaldos.calcular(cuentas.pendientes(tipo, EstadoCuenta.VIGENTE),
                corte == null ? LocalDate.now(clock) : corte);
    }

    private void permitir(TipoCuenta tipo) {
        contexto.empresaId();
        politica.comprobar(contexto.usuario(), tipo);
    }
}
