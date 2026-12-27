package pe.facturacion.ventas.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.aplicacion.TipoCambioService;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.terceros.aplicacion.ClienteService;
import pe.facturacion.terceros.dominio.Cliente;
import pe.facturacion.ventas.dominio.ClienteComprobante;
import pe.facturacion.ventas.dominio.Concepto;
import pe.facturacion.ventas.dominio.LineaNueva;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Lo que ventas y cotizaciones toman de otros módulos: el cliente, el tipo de cambio y los productos con su precio. */
@Component
public class DatosDeVenta {

    /** precioUnitario null: el precio de venta del producto (en dólares, convertido con el tipo de cambio). */
    public record LineaPedida(Long productoId, BigDecimal cantidad, BigDecimal precioUnitario) {}

    private final ClienteService clientes;
    private final CatalogoCompartido catalogo;
    private final TipoCambioService tiposCambio;

    public DatosDeVenta(ClienteService clientes, CatalogoCompartido catalogo, TipoCambioService tiposCambio) {
        this.clientes = clientes;
        this.catalogo = catalogo;
        this.tiposCambio = tiposCambio;
    }

    /** Sin clienteId: clientes varios, con el nombre que se haya escrito. */
    public ClienteComprobante cliente(Long clienteId, String nombreVarios) {
        if (clienteId == null) return ClienteComprobante.varios(nombreVarios);
        Cliente c = clientes.obtener(clienteId);
        if (!c.isActivo()) throw new ReglaNegocioException("El cliente está inactivo");
        return ClienteComprobante.de(c.getId(), c.getDocumento().tipo(), c.getDocumento().numero(), c.getNombre(),
                c.getDireccion(), c.getEmail());
    }

    /** Venta del día: soles 1; dólares, el tipo de cambio venta registrado para esa fecha. */
    public BigDecimal tipoCambio(Moneda moneda, LocalDate fecha) {
        if (moneda == null || moneda == Moneda.SOLES || fecha == null) return BigDecimal.ONE;
        return tiposCambio.delDia(fecha).map(TipoCambio::getVenta).orElseThrow(() -> new ReglaNegocioException(
                "Registra el tipo de cambio del " + fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        + " para vender en dólares"));
    }

    /** Solo se venden productos activos y con precio, es decir, con al menos una compra. */
    public List<LineaNueva> lineas(List<LineaPedida> pedidas, BigDecimal tipoCambio) {
        if (pedidas == null || pedidas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        Map<Long, ProductoResumen> productos = catalogo.resumenes(pedidas.stream()
                .map(LineaPedida::productoId).filter(Objects::nonNull).distinct().toList());
        int n = 0;
        List<LineaNueva> lineas = new java.util.ArrayList<>();
        for (LineaPedida l : pedidas) {
            n++;
            if (l.productoId() == null) throw new ReglaNegocioException("Línea " + n + ": elige el producto");
            ProductoResumen p = productos.get(l.productoId());
            if (p == null) throw new NoEncontradoException("Producto");
            if (!p.activo()) throw new ReglaNegocioException("Línea " + n + ": «" + p.codigo() + "» está inactivo");
            if (p.precioVenta() == null) {
                throw new ReglaNegocioException("Línea " + n + ": «" + p.codigo() + "» aún no tiene precio de venta; lo fija su primera compra");
            }
            BigDecimal precio = l.precioUnitario() != null ? l.precioUnitario()
                    : p.precioVenta().divide(tipoCambio, 2, RoundingMode.HALF_UP);
            lineas.add(LineaNueva.de(new Concepto(p.id(), p.codigo(), p.descripcion(), p.unidad(), p.afectacion(),
                    p.controlaStock(), p.detraccion()), l.cantidad(), precio));
        }
        return lineas;
    }
}
