package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.dominio.ImagenValidada;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.OptimisticLock;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Producto o servicio que se vende. Tiene hasta {@value #MAX_IMAGENES} imágenes opcionales;
 * la de orden 1 es la principal.
 */
@Entity
@Table(name = "producto")
public class Producto extends EntidadDeEmpresa {

    public static final int MAX_IMAGENES = 3;

    @Column(nullable = false, length = 30)
    private String codigo;

    @Column(nullable = false, length = 250)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(name = "unidad_medida", nullable = false, length = 3)
    private UnidadMedida unidad;

    @Column(name = "afectacion_igv", nullable = false, columnDefinition = "char(2)")
    private AfectacionIgv afectacion;

    /** Con IGV incluido. Null hasta la primera compra, que lo calcula (ver {@link PrecioVenta}). */
    @Column(name = "precio_venta", precision = 20, scale = 10)
    private BigDecimal precioVenta;

    @Column(name = "controla_stock", nullable = false)
    private boolean controlaStock;

    @Column(name = "stock_minimo", precision = 14, scale = 4)
    private BigDecimal stockMinimo;

    @Column(name = "codigo_detraccion", columnDefinition = "char(3)")
    private CodigoDetraccion detraccion;

    @Column(nullable = false)
    private boolean activo = true;

    /** Solo los datos de cada imagen; el contenido está en {@link ImagenContenido}. */
    // Subir o reordenar imágenes no cambia la versión del producto: no invalida un formulario abierto.
    @OptimisticLock(excluded = true)
    @OneToMany(mappedBy = "producto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<ProductoImagen> imagenes = new ArrayList<>();

    protected Producto() {}

    public static Producto crear(DatosProducto datos, Categoria categoria) {
        Producto p = new Producto();
        p.actualizar(datos, categoria);
        return p;
    }

    public void actualizar(DatosProducto datos, Categoria categoria) {
        this.codigo = datos.codigo();
        this.descripcion = datos.descripcion();
        this.unidad = datos.unidad();
        this.afectacion = datos.afectacion();
        this.controlaStock = datos.controlaStock();
        this.stockMinimo = datos.stockMinimo();
        this.detraccion = datos.detraccion();
        this.categoria = categoria;
    }

    /**
     * Fija el precio de venta (con IGV). Lo usa la compra, con el precio calculado por {@link PrecioVenta}
     * o con el que la persona escriba en ese momento.
     */
    public void fijarPrecioVenta(BigDecimal precio) {
        if (precio == null || precio.signum() < 0) {
            throw new ReglaNegocioException("El precio de venta no puede ser negativo");
        }
        this.precioVenta = precio;
    }

    public boolean tienePrecioVenta() { return precioVenta != null; }

    public void activar() { activo = true; }
    public void desactivar() { activo = false; }

    /** Añade una imagen al final. Rechaza la cuarta. */
    public ProductoImagen agregarImagen(ImagenValidada imagen) {
        if (imagenes.size() >= MAX_IMAGENES) {
            throw new ConflictoException("Un producto tiene como máximo " + MAX_IMAGENES + " imágenes");
        }
        ProductoImagen nueva = new ProductoImagen(this, siguienteOrden(), imagen);
        imagenes.add(nueva);
        return nueva;
    }

    public ProductoImagen imagen(Long imagenId) {
        return imagenes.stream().filter(i -> i.getId().equals(imagenId)).findFirst()
                .orElseThrow(() -> new NoEncontradoException("Imagen"));
    }

    /**
     * Quita una imagen y deja las demás sin orden. Tras guardar este cambio se llama a
     * {@link #ordenarImagenes}: así nunca hay dos imágenes con el mismo orden en la base.
     */
    public void quitarImagen(Long imagenId) {
        imagenes.remove(imagen(imagenId));
        liberarOrden();
    }

    /** Primer paso de un reordenamiento: todas las imágenes quedan sin orden. */
    public void liberarOrden() {
        imagenes.forEach(ProductoImagen::quitarOrden);
    }

    /** Segundo paso: asigna 1, 2, 3 según la lista, que debe tener todas las imágenes una vez. */
    public void ordenarImagenes(List<Long> idsEnOrden) {
        Set<Long> actuales = new HashSet<>(imagenes.stream().map(ProductoImagen::getId).toList());
        if (idsEnOrden.size() != actuales.size() || !actuales.equals(new HashSet<>(idsEnOrden))) {
            throw new ReglaNegocioException("El nuevo orden debe incluir cada imagen del producto una sola vez");
        }
        for (int i = 0; i < idsEnOrden.size(); i++) imagen(idsEnOrden.get(i)).asignarOrden(i + 1);
        imagenes.sort(Comparator.comparing(ProductoImagen::getOrden));
    }

    /** Ids de las imágenes en su orden actual (las que no tienen orden, al final). */
    public List<Long> idsDeImagenes() {
        return imagenes.stream()
                .sorted(Comparator.comparing(ProductoImagen::getOrden, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(ProductoImagen::getId).toList();
    }

    private int siguienteOrden() {
        return imagenes.stream().map(ProductoImagen::getOrden).filter(o -> o != null)
                .max(Integer::compare).orElse(0) + 1;
    }

    public String getCodigo() { return codigo; }
    public String getDescripcion() { return descripcion; }
    public Categoria getCategoria() { return categoria; }
    public UnidadMedida getUnidad() { return unidad; }
    public AfectacionIgv getAfectacion() { return afectacion; }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public boolean isControlaStock() { return controlaStock; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public CodigoDetraccion getDetraccion() { return detraccion; }
    public boolean isActivo() { return activo; }
    public List<ProductoImagen> getImagenes() { return List.copyOf(imagenes); }
}
