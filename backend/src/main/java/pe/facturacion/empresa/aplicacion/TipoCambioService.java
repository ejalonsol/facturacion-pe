package pe.facturacion.empresa.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.empresa.infra.TipoCambioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/** Tipo de cambio diario de la empresa activa, ingresado a mano. */
@Service
public class TipoCambioService {

    private final TipoCambioRepository tipos;
    private final ContextoUsuario contexto;
    private final PoliticaEmpresa politica;
    private final Clock clock;

    public TipoCambioService(TipoCambioRepository tipos, ContextoUsuario contexto, PoliticaEmpresa politica,
                             Clock clock) {
        this.tipos = tipos;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<TipoCambio> listar(Pageable pageable) {
        contexto.empresaId();
        return tipos.findAllByOrderByFechaDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Optional<TipoCambio> delDia(LocalDate fecha) {
        contexto.empresaId();
        return tipos.findByFecha(fecha);
    }

    @Transactional
    public TipoCambio registrar(LocalDate fecha, BigDecimal compra, BigDecimal venta) {
        editar();
        if (fecha != null && tipos.existsByFecha(fecha)) {
            throw new ConflictoException("Ya hay un tipo de cambio para ese día: edítalo");
        }
        return tipos.save(TipoCambio.registrar(fecha, compra, venta, LocalDate.now(clock)));
    }

    @Transactional
    public TipoCambio actualizar(Long id, Long version, BigDecimal compra, BigDecimal venta) {
        editar();
        TipoCambio t = tipos.findById(id).orElseThrow(() -> new NoEncontradoException("Tipo de cambio"));
        t.comprobarVersion(version);
        t.cambiar(compra, venta);
        return t;
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarTipoCambio(contexto.usuario());
    }
}
