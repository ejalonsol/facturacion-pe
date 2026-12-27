package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.dominio.ImagenValidada;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;

/** Datos de una imagen de producto (sin su contenido, que vive en {@link ImagenContenido}). */
@Entity
@Table(name = "producto_imagen")
public class ProductoImagen extends EntidadDeEmpresa {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    /** 1 es la principal; null solo durante un reordenamiento. */
    @Column(columnDefinition = "tinyint")
    private Integer orden;

    @Column(name = "nombre_archivo", nullable = false, length = 200)
    private String nombreArchivo;

    @Column(name = "tipo_mime", nullable = false, length = 30)
    private String tipoMime;

    @Column(name = "tamano_bytes", nullable = false)
    private int tamanoBytes;

    @Column(nullable = false, columnDefinition = "char(64)")
    private String sha256;

    protected ProductoImagen() {}

    ProductoImagen(Producto producto, int orden, ImagenValidada imagen) {
        this.producto = producto;
        this.orden = orden;
        this.nombreArchivo = imagen.nombreArchivo();
        this.tipoMime = imagen.tipoMime();
        this.tamanoBytes = imagen.contenido().length;
        this.sha256 = imagen.sha256();
    }

    void quitarOrden() { orden = null; }
    void asignarOrden(int nuevo) { orden = nuevo; }

    public Producto getProducto() { return producto; }
    public Integer getOrden() { return orden; }
    public String getNombreArchivo() { return nombreArchivo; }
    public String getTipoMime() { return tipoMime; }
    public int getTamanoBytes() { return tamanoBytes; }
    public String getSha256() { return sha256; }
}
