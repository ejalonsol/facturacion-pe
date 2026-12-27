package pe.facturacion.catalogo.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.error.NoEncontradoException;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * API pública del catálogo para compras, inventario y ventas. No aplica permisos: quien la usa ya
 * comprobó los suyos (por ejemplo, Contabilidad registra compras y así fija precios sin editar el catálogo).
 */
@Service
public class CatalogoCompartido {

    /** Lo que otros módulos necesitan saber de un producto. */
    public record ProductoResumen(Long id, String codigo, String descripcion, String unidad,
                                  AfectacionIgv afectacion, boolean controlaStock, BigDecimal stockMinimo,
                                  BigDecimal precioVenta, boolean activo, CodigoDetraccion detraccion,
                                  Long categoriaId, String categoria) {}

    private final ProductoRepository productos;

    public CatalogoCompartido(ProductoRepository productos) {
        this.productos = productos;
    }

    /** De la empresa activa. Los que no existen no aparecen en el mapa. */
    @Transactional(readOnly = true)
    public Map<Long, ProductoResumen> resumenes(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return productos.conCategoria(ids).stream()
                .map(CatalogoCompartido::resumen)
                .collect(Collectors.toMap(ProductoResumen::id, Function.identity()));
    }

    /** Lo usa la compra: el precio propuesto con el margen, o el que escribió quien compra. */
    @Transactional
    public void fijarPrecioVenta(Long productoId, BigDecimal precioConIgv) {
        productos.findById(productoId).orElseThrow(() -> new NoEncontradoException("Producto"))
                .fijarPrecioVenta(precioConIgv);
    }

    private static ProductoResumen resumen(Producto p) {
        return new ProductoResumen(p.getId(), p.getCodigo(), p.getDescripcion(), p.getUnidad().codigo(),
                p.getAfectacion(), p.isControlaStock(), p.getStockMinimo(), p.getPrecioVenta(), p.isActivo(),
                p.getDetraccion(), p.getCategoria() == null ? null : p.getCategoria().getId(),
                p.getCategoria() == null ? null : p.getCategoria().getNombre());
    }
}
