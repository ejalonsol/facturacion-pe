package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Bytes de una imagen, en su propia tabla: solo se leen al servir la imagen,
 * nunca al listar productos ni sus imágenes.
 */
@Entity
@Table(name = "producto_imagen_contenido")
public class ImagenContenido {

    @Id
    @Column(name = "imagen_id")
    private Long imagenId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imagen_id")
    private ProductoImagen imagen;

    @Column(nullable = false, columnDefinition = "mediumblob")
    private byte[] contenido;

    protected ImagenContenido() {}

    public ImagenContenido(ProductoImagen imagen, byte[] contenido) {
        this.imagen = imagen;
        this.contenido = contenido.clone();
    }

    public Long getImagenId() { return imagenId; }
    public byte[] getContenido() { return contenido.clone(); }
}
