package pe.facturacion.catalogo.aplicacion;

import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.dominio.ProductoImagen;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Lo que la API devuelve del catálogo. Se arma dentro de la transacción, así los controladores
 * no tocan relaciones perezosas de las entidades.
 */
public final class Vistas {

    private Vistas() {}

    public record Codigo(String codigo, String descripcion) {}

    public record CategoriaRef(Long id, String nombre) {}

    public record ImagenVista(Long id, int orden, String nombreArchivo, String tipoMime, int tamanoBytes,
                              String sha256) {
        static ImagenVista de(ProductoImagen i) {
            return new ImagenVista(i.getId(), i.getOrden(), i.getNombreArchivo(), i.getTipoMime(),
                    i.getTamanoBytes(), i.getSha256());
        }
    }

    /** Fila del listado: sin imágenes, solo el id de la principal para mostrar su miniatura. */
    /** precioVenta: con IGV; null mientras el producto no tenga compras. detraccion: catálogo 54, si está sujeto. */
    public record ProductoFila(Long id, String codigo, String descripcion, CategoriaRef categoria, Codigo unidad,
                               Codigo afectacion, BigDecimal precioVenta, boolean controlaStock, boolean activo,
                               Long imagenPrincipalId, Codigo detraccion) {
        static ProductoFila de(Producto p, Long imagenPrincipalId) {
            return new ProductoFila(p.getId(), p.getCodigo(), p.getDescripcion(), refCategoria(p),
                    new Codigo(p.getUnidad().codigo(), p.getUnidad().descripcion()),
                    new Codigo(p.getAfectacion().codigo(), p.getAfectacion().descripcion()),
                    p.getPrecioVenta(), p.isControlaStock(), p.isActivo(), imagenPrincipalId,
                    p.getDetraccion() == null ? null : new Codigo(p.getDetraccion().codigo(), p.getDetraccion().descripcion()));
        }
    }

    public record ProductoDetalle(Long id, String codigo, String descripcion, CategoriaRef categoria,
                                  String unidad, String afectacion, BigDecimal precioVenta, boolean controlaStock,
                                  BigDecimal stockMinimo, String detraccion, boolean activo,
                                  List<ImagenVista> imagenes, LocalDateTime creadoEn, long version) {
        static ProductoDetalle de(Producto p) {
            return new ProductoDetalle(p.getId(), p.getCodigo(), p.getDescripcion(), refCategoria(p),
                    p.getUnidad().codigo(), p.getAfectacion().codigo(), p.getPrecioVenta(), p.isControlaStock(),
                    p.getStockMinimo(), p.getDetraccion() == null ? null : p.getDetraccion().codigo(), p.isActivo(),
                    p.getImagenes().stream().map(ImagenVista::de).toList(), p.getCreadoEn(), p.getVersion());
        }
    }

    /** Contenido de una imagen listo para enviarse. */
    public record ImagenArchivo(String tipoMime, String sha256, byte[] contenido) {}

    private static CategoriaRef refCategoria(Producto p) {
        return p.getCategoria() == null ? null : new CategoriaRef(p.getCategoria().getId(), p.getCategoria().getNombre());
    }
}
