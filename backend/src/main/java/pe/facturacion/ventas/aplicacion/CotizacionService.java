package pe.facturacion.ventas.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.EstadoCotizacion;
import pe.facturacion.ventas.infra.CotizacionRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Cotizaciones de la empresa activa: con los precios de venta de hoy y sin mover stock. Para facturarla,
 * la nueva venta parte de sus líneas e indica la cotización.
 */
@Service
public class CotizacionService {

    /** validaHasta null: 15 días desde la fecha. */
    public record NuevaCotizacion(LocalDate fecha, LocalDate validaHasta, Long clienteId, String clienteNombre,
                                  Moneda moneda, String observacion, List<LineaPedida> lineas) {}

    public static final int DIAS_VALIDEZ_POR_DEFECTO = 15;

    private final CotizacionRepository cotizaciones;
    private final DatosDeVenta datos;
    private final CalendarioVentas calendario;
    private final ContextoUsuario contexto;
    private final PoliticaVentas politica;

    public CotizacionService(CotizacionRepository cotizaciones, DatosDeVenta datos, CalendarioVentas calendario,
                             ContextoUsuario contexto, PoliticaVentas politica) {
        this.cotizaciones = cotizaciones;
        this.datos = datos;
        this.calendario = calendario;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<Cotizacion> listar(String q, EstadoCotizacion estado, LocalDate desde, LocalDate hasta, Pageable pageable) {
        permitir();
        return cotizaciones.buscar(Textos.patronBusqueda(q), estado, desde, hasta, pageable);
    }

    @Transactional(readOnly = true)
    public Cotizacion obtener(Long id) {
        permitir();
        Cotizacion c = buscar(id);
        c.getLineas();
        return c;
    }

    @Transactional
    public Cotizacion crear(NuevaCotizacion n) {
        permitir();
        LocalDate fecha = n.fecha() == null ? calendario.hoy() : n.fecha();
        LocalDate validaHasta = n.validaHasta() == null ? fecha.plusDays(DIAS_VALIDEZ_POR_DEFECTO) : n.validaHasta();
        Moneda moneda = n.moneda() == null ? Moneda.SOLES : n.moneda();
        var lineas = datos.lineas(n.lineas(), datos.tipoCambio(moneda, fecha));
        return cotizaciones.save(Cotizacion.crear(fecha, validaHasta, datos.cliente(n.clienteId(), n.clienteNombre()),
                moneda, n.observacion(), lineas));
    }

    @Transactional
    public Cotizacion anular(Long id, Long version) {
        permitir();
        Cotizacion c = buscar(id);
        c.comprobarVersion(version);
        c.anular();
        c.getLineas();
        return c;
    }

    public LocalDate hoy() {
        return calendario.hoy();
    }

    private Cotizacion buscar(Long id) {
        return cotizaciones.findById(id).orElseThrow(() -> new NoEncontradoException("Cotización"));
    }

    private void permitir() {
        contexto.empresaId();
        politica.comprobarCotizaciones(contexto.usuario());
    }
}
