package pe.facturacion.compras.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.infra.ComprobanteCompraRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Lecturas de compras para los informes. El módulo que la usa comprueba sus propios permisos (Contabilidad,
 * para el Registro de Compras): aquí solo se exige una empresa activa.
 */
@Service
public class ConsultaCompras {

    private final ComprobanteCompraRepository compras;
    private final ContextoUsuario contexto;

    public ConsultaCompras(ComprobanteCompraRepository compras, ContextoUsuario contexto) {
        this.compras = compras;
        this.contexto = contexto;
    }

    /** Las compras registradas (no anuladas) con fecha de emisión en el rango, con sus líneas. */
    @Transactional(readOnly = true)
    public List<ComprobanteCompra> delPeriodo(LocalDate desde, LocalDate hasta) {
        contexto.empresaId();
        return compras.delPeriodo(desde, hasta);
    }
}
