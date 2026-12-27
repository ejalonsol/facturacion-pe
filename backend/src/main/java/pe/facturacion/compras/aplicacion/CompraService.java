package pe.facturacion.compras.aplicacion;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.common.dominio.PagoInmediato;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.common.dominio.Igv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.dominio.CabeceraCompra;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.EstadoCompra;
import pe.facturacion.compras.dominio.LineaCompra;
import pe.facturacion.compras.dominio.LineaNueva;
import pe.facturacion.compras.dominio.TipoComprobanteCompra;
import pe.facturacion.compras.infra.ComprobanteCompraRepository;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.TipoCambioService;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.terceros.aplicacion.ProveedorService;
import pe.facturacion.terceros.dominio.Proveedor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Comprobantes de compra de la empresa activa. Registrar una compra fija el precio de venta de cada
 * producto y publica {@code CompraRegistrada}, que inventario procesa en la misma transacción.
 */
@Service
public class CompraService {

    /** Línea pedida: precioVenta null = el propuesto con el margen de la empresa. */
    public record LineaPedida(Long productoId, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal precioVenta) {}

    /**
     * @param formaPago null = al contado
     * @param pago si se pagó al registrarla (solo al contado); null si queda pendiente
     */
    public record NuevaCompra(Long proveedorId, TipoComprobanteCompra tipo, String serie, Integer numero,
                              LocalDate fechaEmision, Long almacenId, Moneda moneda, String observacion,
                              List<LineaPedida> lineas, FormaPago formaPago, LocalDate fechaVencimiento,
                              PagoInmediato pago) {}

    /** Lo que el formulario necesita para proponer el precio de venta igual que el servidor. */
    public record Parametros(BigDecimal margenVenta, BigDecimal tasaIgv) {}

    private final ComprobanteCompraRepository compras;
    private final ProveedorService proveedores;
    private final CatalogoCompartido catalogo;
    private final ConsultaEmpresas empresas;
    private final TipoCambioService tiposCambio;
    private final ContextoUsuario contexto;
    private final PoliticaCompras politica;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    public CompraService(ComprobanteCompraRepository compras, ProveedorService proveedores, CatalogoCompartido catalogo,
                         ConsultaEmpresas empresas, TipoCambioService tiposCambio, ContextoUsuario contexto,
                         PoliticaCompras politica, ApplicationEventPublisher eventos, Clock clock) {
        this.compras = compras;
        this.proveedores = proveedores;
        this.catalogo = catalogo;
        this.empresas = empresas;
        this.tiposCambio = tiposCambio;
        this.contexto = contexto;
        this.politica = politica;
        this.eventos = eventos;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Parametros parametros() {
        return new Parametros(empresas.margenVenta(permitir()), Igv.TASA);
    }

    @Transactional(readOnly = true)
    public Page<ComprobanteCompra> listar(String q, LocalDate desde, LocalDate hasta, EstadoCompra estado, Pageable pageable) {
        permitir();
        return compras.buscar(Textos.patronBusqueda(q), desde, hasta, estado, pageable);
    }

    @Transactional(readOnly = true)
    public ComprobanteCompra obtener(Long id) {
        permitir();
        ComprobanteCompra c = buscar(id);
        c.getLineas(); // dentro de la transacción
        return c;
    }

    @Transactional
    public ComprobanteCompra registrar(NuevaCompra n) {
        Long empresaId = permitir();
        if (n.fechaEmision() != null && n.fechaEmision().isAfter(LocalDate.now(clock))) {
            throw new ReglaNegocioException("La fecha de emisión no puede ser futura");
        }
        if (n.proveedorId() == null) throw new ReglaNegocioException("Indica el proveedor");
        Proveedor p = proveedores.obtener(n.proveedorId());
        if (!p.isActivo()) throw new ReglaNegocioException("El proveedor está inactivo");
        Moneda moneda = n.moneda() == null ? Moneda.SOLES : n.moneda();
        CabeceraCompra cabecera = new CabeceraCompra(p.getId(), p.getDocumento().numero(), p.getNombre(), n.tipo(),
                n.serie(), n.numero(), n.fechaEmision(), n.almacenId(), moneda, tipoCambio(moneda, n.fechaEmision()),
                n.observacion(), p.getDocumento().tipo(), n.formaPago(), n.fechaVencimiento());
        if (compras.existsByProveedorIdAndTipoAndSerieAndNumero(p.getId(), cabecera.tipo(), cabecera.serie(), cabecera.numero())) {
            throw new ConflictoException("Ese comprobante del proveedor ya está registrado");
        }
        ComprobanteCompra c = compras.save(ComprobanteCompra.registrar(cabecera, lineas(n.lineas()), empresas.margenVenta(empresaId)));
        for (LineaCompra l : c.getLineas()) catalogo.fijarPrecioVenta(l.getProductoId(), l.getPrecioVenta());
        eventos.publishEvent(c.evento());
        eventos.publishEvent(c.eventoPorPagar(n.pago()));
        return c;
    }

    @Transactional
    public ComprobanteCompra anular(Long id, Long version, String motivo) {
        permitir();
        ComprobanteCompra c = buscar(id);
        c.comprobarVersion(version);
        c.anular(motivo);
        eventos.publishEvent(new CompraAnulada(c.getId()));
        c.getLineas();
        return c;
    }

    private BigDecimal tipoCambio(Moneda moneda, LocalDate fecha) {
        if (moneda == Moneda.SOLES || fecha == null) return BigDecimal.ONE;
        return tiposCambio.delDia(fecha).map(TipoCambio::getVenta).orElseThrow(() -> new ReglaNegocioException(
                "Registra el tipo de cambio del " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        + " para comprar en dólares"));
    }

    private List<LineaNueva> lineas(List<LineaPedida> pedidas) {
        if (pedidas == null || pedidas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        Map<Long, ProductoResumen> productos = catalogo.resumenes(pedidas.stream()
                .map(LineaPedida::productoId).filter(Objects::nonNull).distinct().toList());
        return pedidas.stream().map(l -> {
            ProductoResumen pr = l.productoId() == null ? null : productos.get(l.productoId());
            if (l.productoId() != null && pr == null) throw new NoEncontradoException("Producto");
            if (pr != null && !pr.activo()) throw new ReglaNegocioException("«" + pr.codigo() + "» está inactivo");
            return pr == null
                    ? new LineaNueva(null, null, null, null, false, l.cantidad(), l.precioUnitario(), l.precioVenta())
                    : new LineaNueva(pr.id(), pr.codigo(), pr.descripcion(), pr.afectacion(), pr.controlaStock(),
                        l.cantidad(), l.precioUnitario(), l.precioVenta());
        }).toList();
    }

    private ComprobanteCompra buscar(Long id) {
        return compras.findById(id).orElseThrow(() -> new NoEncontradoException("Compra"));
    }

    private Long permitir() {
        Long empresaId = contexto.empresaId();
        politica.comprobar(contexto.usuario());
        return empresaId;
    }
}
